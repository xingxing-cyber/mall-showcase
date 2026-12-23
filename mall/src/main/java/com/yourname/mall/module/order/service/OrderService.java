package com.yourname.mall.module.order.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.service.StoreSettings;
import com.yourname.mall.module.benefit.service.BenefitService;
import com.yourname.mall.module.flash.service.FlashQuota;
import com.yourname.mall.module.cart.entity.Cart;
import com.yourname.mall.module.cart.mapper.CartMapper;
import com.yourname.mall.module.order.dto.OrderCreateDTO;
import com.yourname.mall.module.order.entity.Order;
import com.yourname.mall.module.order.entity.OrderItem;
import com.yourname.mall.module.order.entity.StockRecord;
import com.yourname.mall.module.order.enums.OrderStatus;
import com.yourname.mall.module.order.mapper.OrderItemMapper;
import com.yourname.mall.module.order.mapper.OrderMapper;
import com.yourname.mall.module.order.mapper.StockRecordMapper;
import com.yourname.mall.module.product.entity.ProductSku;
import com.yourname.mall.module.product.entity.ProductSpu;
import com.yourname.mall.module.product.mapper.ProductSkuMapper;
import com.yourname.mall.module.product.mapper.ProductSpuMapper;
import com.yourname.mall.module.user.entity.UserAddress;
import com.yourname.mall.module.user.mapper.UserAddressMapper;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import com.yourname.mall.module.order.vo.SelectionItem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {
    private final FlashQuota flashQuota;
    private final BenefitService benefits;

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final StockRecordMapper stockRecordMapper;
    private final ProductSkuMapper skuMapper;
    private final ProductSpuMapper spuMapper;
    private final CartMapper cartMapper;
    private final UserAddressMapper addressMapper;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    /** 订单超时队列的 Redis ZSet key */
    public static final String ORDER_TIMEOUT_ZSET = "mall:order:timeout";

    private final StoreSettings store;

    /**
     * 创建订单 —— 整个项目最核心的一段。
     *
     * 事务边界：订单 + 明细 + 库存扣减 + 库存流水 必须在同一个本地事务里，
     * 任何一步失败全部回滚，不会出现"扣了库存没订单"的脏数据。
     */
    @Transactional(rollbackFor = Exception.class)
    public Order create(Long userId, OrderCreateDTO dto) {
        // ---------- 1. 幂等：同一 token 只能成功一次 ----------
        String idemKey = "mall:order:idem:" + userId + ":" + dto.getIdempotentToken();
        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(idemKey, "1", Duration.ofMinutes(10));
        if (!Boolean.TRUE.equals(acquired)) {
            throw BusinessException.of(ResultCode.REPEAT_SUBMIT, "请勿重复提交");
        }

        String receiver = receiverSnapshot(userId,dto.getAddressId());
        return persist(userId,receiver,basket(userId,dto,true),dto,null);
    }

    /** 受理时冻结本人地址，排队期间编辑地址簿不会改变订单。 */
    public String receiverSnapshot(Long userId, Long addressId) {
        if (addressId == null) {
            throw BusinessException.of(ResultCode.PARAM_ERROR, "请选择收货地址");
        }
        UserAddress address = addressMapper.selectById(addressId);
        if (address == null) {
            throw BusinessException.of(ResultCode.ADDRESS_NOT_FOUND, "收货地址不存在");
        }
        if (!address.getUserId().equals(userId)) {
            throw BusinessException.of(ResultCode.FORBIDDEN, "无权使用该地址");
        }

        return buildReceiverJson(address);
    }

    /** 只能由持有请求行锁的后台任务调用。活动价不作为普通下单 DTO 的字段。 */
    @Transactional(propagation=Propagation.MANDATORY)
    public Order createFlash(long userId,String receiver,long saleId,long skuId,BigDecimal listPrice,BigDecimal price) {
        var source = basket(List.of(new Line(skuId,1)),true,true);
        if (source.total.compareTo(listPrice)!=0)
            throw BusinessException.of(ResultCode.PARAM_ERROR,"规格价格已变更");
        var item = source.items.get(0);
        item.setPrice(price);
        item.setTotalPrice(price);
        var dto = new OrderCreateDTO();
        dto.setRemark("限时秒杀 #"+saleId+" · 包邮");
        return persist(userId,receiver,new Basket(source.items,price,source.skus),dto,listPrice);
    }

    private Order persist(long userId,String receiver,Basket basket,OrderCreateDTO dto,BigDecimal flashListPrice) {
        List<OrderItem> items = basket.items;
        BigDecimal totalAmount = basket.total;
        String no = IdUtil.getSnowflakeNextIdStr();
        // 取消、退款也先处理库存，再锁权益账户，避免交叉持锁。
        // ---------- 3. ★ 扣库存 + 写占用流水 ----------
        for (OrderItem item : items.stream().sorted(java.util.Comparator.comparing(OrderItem::getSkuId)).toList()) {
            int affected = skuMapper.deductStock(item.getSkuId(), item.getQuantity(),
                    flashListPrice==null ? item.getPrice() : flashListPrice);
            if (affected == 0) {
                // ★ 抛异常 → 整个事务回滚，之前扣的库存也一起撤销
                throw BusinessException.of(ResultCode.STOCK_NOT_ENOUGH,
                        "商品「" + item.getProductName() + "」库存不足或价格已变化，请刷新");
            }

            StockRecord record = new StockRecord();
            record.setSkuId(item.getSkuId());
            record.setOrderNo(no);
            record.setQuantity(item.getQuantity());
            record.setStatus(StockRecord.STATUS_OCCUPIED);
            stockRecordMapper.insert(record);
        }

        var settings = store.current();
        BigDecimal freight = flashListPrice==null ? settings.freight() : BigDecimal.ZERO;
        BigDecimal payAmount = flashListPrice==null ? benefits.reserve(userId,no,totalAmount,dto,freight)
                : benefits.flashSnapshot(userId,no,totalAmount);

        // ---------- 4. 建订单 ----------
        Order order = new Order();
        order.setOrderNo(no);
        order.setUserId(userId);
        order.setTotalAmount(totalAmount);
        order.setFreight(freight);
        order.setPayAmount(payAmount);
        order.setStatus(OrderStatus.PENDING_PAY.getCode());
        order.setReceiverInfo(receiver);
        order.setRemark(dto.getRemark());
        order.setCreateTime(LocalDateTime.now().withNano(0));
        order.setExpireTime(order.getCreateTime().plusSeconds(settings.timeoutSeconds()));
        orderMapper.insert(order);

        // ---------- 5. 明细落库 ----------
        for (OrderItem item : items) {
            item.setOrderId(order.getId());
            item.setOrderNo(order.getOrderNo());
            orderItemMapper.insert(item);
        }

        // ---------- 6. 清购物车 ----------
        if (StringUtils.hasText(dto.getCartIds())) {
            List<Long> cartIds = Arrays.stream(dto.getCartIds().split(","))
                    .map(String::trim).filter(StringUtils::hasText).map(Long::valueOf).toList();
            if (!cartIds.isEmpty()) {
                cartMapper.deleteBatchIds(cartIds);
            }
        }

        // ---------- 7. 投递超时队列 ----------
        // 放在事务最后：即使这里失败也不该让用户的下单失败，
        // 定时任务还有兜底扫描，最差只是晚一点取消。
        try {
            long deadline = order.getExpireTime().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
            redisTemplate.opsForZSet().add(ORDER_TIMEOUT_ZSET, order.getOrderNo(), deadline);
        } catch (Exception e) {
            log.warn("订单 {} 投递超时队列失败，将由兜底扫描处理: {}", order.getOrderNo(), e.getMessage());
        }

        return order;
    }

    private record Basket(List<OrderItem> items, BigDecimal total, Map<Long, ProductSku> skus) {}

    @Transactional(readOnly=true)
    public BenefitService.Quote quote(Long userId, OrderCreateDTO dto) {
        return benefits.preview(userId,basket(userId,dto,false).total,dto,store.current().freight());
    }

    public record SelectionQuote(List<SelectionItem> items, BenefitService.Quote price) {}

    /** 只读选品试算。与下单共用商品快照和权益算法，但不写购物车、不锁库存、不占用券。 */
    @Transactional(readOnly=true)
    public SelectionQuote quoteSelection(long userId, List<Line> lines, Long couponId, Long points) {
        if (lines.isEmpty() || lines.size()>10 || lines.stream().anyMatch(l -> l.skuId==null || l.skuId<1
                || l.quantity==null || l.quantity<1 || l.quantity>99)
                || lines.stream().map(Line::skuId).distinct().count()!=lines.size())
            throw BusinessException.of(ResultCode.PARAM_ERROR,"请选择 1 至 10 个不同规格，每种 1 至 99 件");
        var basket = basket(lines,false,true);
        var dto = new OrderCreateDTO();
        dto.setCouponId(couponId);
        dto.setPoints(points);
        var price = benefits.preview(userId,basket.total,dto,store.current().freight());
        return new SelectionQuote(basket.items.stream().map(i -> new SelectionItem(i.getSkuId(),i.getProductName(),
                i.getSkuName(),i.getQuantity(),i.getPrice(),i.getTotalPrice(),i.getSpuId(),
                basket.skus.get(i.getSkuId()).getStock(),basket.skus.get(i.getSkuId()).getAttrs())).toList(),price);
    }

    private Basket basket(Long userId, OrderCreateDTO dto, boolean lock) {
        return basket(resolveLines(userId,dto,lock),lock,false);
    }

    private Basket basket(List<Line> lines, boolean lock, boolean selection) {
        if (lines.isEmpty()) {
            throw BusinessException.of(ResultCode.CART_EMPTY, "没有可结算的商品");
        }

        // 批量查商品信息，避免循环查库
        List<Long> skuIds = lines.stream().map(l -> l.skuId).distinct().toList();
        Map<Long, ProductSku> skuMap = skuMapper.selectBatchIds(skuIds).stream()
                .collect(Collectors.toMap(ProductSku::getId, Function.identity()));

        if (skuMap.size() != skuIds.size()) {
            throw BusinessException.of(ResultCode.SKU_NOT_FOUND, "商品规格已下架");
        }
        List<Long> spuIds = skuMap.values().stream().map(ProductSku::getSpuId).distinct().toList();
        Map<Long, ProductSpu> spuMap = spuMapper.selectList(Wrappers.<ProductSpu>lambdaQuery()
                .in(ProductSpu::getId,spuIds)
                .inSql(selection,ProductSpu::getCategoryId,"SELECT id FROM category WHERE deleted=0")
                .orderByAsc(ProductSpu::getId).last(lock,"FOR SHARE")).stream()
                .collect(Collectors.toMap(ProductSpu::getId, Function.identity()));

        // 商品原价与快照。折扣只在订单层计算，不改写规格单价。
        BigDecimal totalAmount = BigDecimal.ZERO;
        List<OrderItem> items = new ArrayList<>(lines.size());

        for (Line line : lines) {
            ProductSku sku = skuMap.get(line.skuId);
            if (sku == null) {
                throw BusinessException.of(ResultCode.SKU_NOT_FOUND, "商品规格不存在");
            }
            ProductSpu spu = spuMap.get(sku.getSpuId());
            if (spu == null || spu.getStatus() == null || spu.getStatus() != 1) {
                throw BusinessException.of(ResultCode.PRODUCT_OFF_SHELF,
                        "商品「" + (spu == null ? "未知" : spu.getName()) + "」已下架");
            }

            if (selection && sku.getStock()<line.quantity)
                throw BusinessException.of(ResultCode.STOCK_NOT_ENOUGH,"规格 #"+line.skuId+" 库存不足，请减少数量或更换规格");

            OrderItem item = new OrderItem();
            item.setSpuId(spu.getId());
            item.setSkuId(sku.getId());
            // ★ 快照：以下四个字段都是复制，不是引用
            item.setProductName(spu.getName());
            item.setProductImage(sku.displayImage(spu));
            item.setSkuName(sku.getSkuName());
            item.setPrice(sku.getPrice());
            item.setQuantity(line.quantity);
            item.setTotalPrice(sku.getPrice().multiply(BigDecimal.valueOf(line.quantity)));

            totalAmount = totalAmount.add(item.getTotalPrice());
            items.add(item);
        }

        return new Basket(items,totalAmount,skuMap);
    }

    /** 解析结算行：购物车模式或立即购买模式 */
    private List<Line> resolveLines(Long userId, OrderCreateDTO dto, boolean lock) {
        List<Line> lines = new ArrayList<>();

        if (StringUtils.hasText(dto.getCartIds())) {
            List<Long> cartIds = Arrays.stream(dto.getCartIds().split(","))
                    .map(String::trim).filter(StringUtils::hasText).map(Long::valueOf).toList();
            if (cartIds.isEmpty()) {
                return lines;
            }
            List<Cart> carts = cartMapper.selectList(Wrappers.<Cart>lambdaQuery()
                    .in(Cart::getId,cartIds).orderByAsc(Cart::getId).last(lock,"FOR UPDATE"));
            if (carts.size() != cartIds.size()) {
                throw BusinessException.of(ResultCode.CART_ITEM_NOT_FOUND, "购物车已变化，请刷新后重试");
            }
            for (Cart c : carts) {
                // ★ 越权校验：只能结算自己的购物车
                if (!c.getUserId().equals(userId)) {
                    throw BusinessException.of(ResultCode.FORBIDDEN, "购物车数据异常");
                }
                lines.add(new Line(c.getSkuId(), c.getQuantity()));
            }
            return lines;
        }

        if (dto.getSkuId() != null) {
            int qty = dto.getQuantity() == null ? 1 : dto.getQuantity();
            if (qty < 1) {
                throw BusinessException.of(ResultCode.PARAM_ERROR, "数量至少为 1");
            }
            lines.add(new Line(dto.getSkuId(), qty));
            return lines;
        }

        return lines;
    }

    private String buildReceiverJson(UserAddress a) {
        // 快照成 JSON 存进订单，之后用户改地址/删地址都不影响历史订单
        Map<String, Object> snapshot = Map.of(
                "receiver", a.getReceiver(),
                "phone", a.getPhone(),
                "province", a.getProvince(),
                "city", a.getCity(),
                "district", a.getDistrict(),
                "detail", a.getDetail()
        );
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            throw BusinessException.of(ResultCode.SYSTEM_ERROR, "收货信息序列化失败");
        }
    }

    /** 结算行（SKU + 数量） */
    public record Line(Long skuId, Integer quantity) {
    }

    // ============================================================
    // 查询 / 取消 / 收货
    // ============================================================

    public Order getByOrderNo(Long userId, String orderNo) {
        Order order = orderMapper.selectOne(Wrappers.<Order>lambdaQuery()
                .eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw BusinessException.of(ResultCode.ORDER_NOT_FOUND, "订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw BusinessException.of(ResultCode.FORBIDDEN, "无权查看该订单");
        }
        return order;
    }

    public List<OrderItem> itemsOf(Long orderId) {
        return orderItemMapper.withReviews(List.of(orderId));
    }

    public Map<Long,List<OrderItem>> itemsByOrder(List<Order> orders) {
        if (orders.isEmpty()) return Map.of();
        return orderItemMapper.withReviews(orders.stream().map(Order::getId).toList()).stream()
                .collect(Collectors.groupingBy(OrderItem::getOrderId));
    }

    public List<Order> listByUser(Long userId, Integer status) {
        return orderMapper.selectList(Wrappers.<Order>lambdaQuery()
                .eq(Order::getUserId, userId)
                .eq(status != null, Order::getStatus, status)
                .orderByDesc(Order::getId));
    }

    /**
     * 取消订单。
     *
     * 要点：
     * 1. 状态机校验：只有「待支付」能取消
     * 2. 乐观流转：transitStatus 用 WHERE status=? 保证并发下只有一个成功
     * 3. 释放库存：靠流水状态保证幂等，重复取消不会重复加库存
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long userId, String orderNo) {
        Order order = getByOrderNo(userId, orderNo);
        OrderStatus current = OrderStatus.of(order.getStatus());

        if (current != OrderStatus.PENDING_PAY) {
            throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL,
                    "当前状态【" + (current == null ? "未知" : current.getDesc()) + "】不可取消");
        }
        if (!current.canTransitTo(OrderStatus.CANCELLED)) {
            throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL, "状态流转非法");
        }

        int affected = orderMapper.transitStatus(order.getId(),
                OrderStatus.PENDING_PAY.getCode(), OrderStatus.CANCELLED.getCode());
        if (affected == 0) {
            // 并发：别的线程已经取消或支付了
            throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL, "订单状态已变化，请刷新后重试");
        }

        orderMapper.update(null, Wrappers.<Order>lambdaUpdate()
                .eq(Order::getId, order.getId())
                .set(Order::getCloseTime, LocalDateTime.now()));

        releaseStock(orderNo);
        flashQuota.releaseOrder(orderNo);
        benefits.reverse(order);

        try {
            redisTemplate.opsForZSet().remove(ORDER_TIMEOUT_ZSET, orderNo);
        } catch (Exception e) {
            log.warn("清理超时队列失败: {}", e.getMessage());
        }
    }

    /**
     * ★ 释放库存 —— 幂等的关键。
     *
     * 只处理 status=占用中 的流水，把状态改成已释放。
     * 同一笔流水只会被释放一次，所以库存不会被重复加回。
     */
    @Transactional(rollbackFor = Exception.class)
    public void releaseStock(String orderNo) {
        List<StockRecord> records = stockRecordMapper.selectList(
                Wrappers.<StockRecord>lambdaQuery()
                        .eq(StockRecord::getOrderNo, orderNo)
                        .eq(StockRecord::getStatus, StockRecord.STATUS_OCCUPIED));

        for (StockRecord r : records) {
            // 先改状态（带条件），改成功才加库存 —— 顺序反了会导致重复加
            int updated = stockRecordMapper.update(null, Wrappers.<StockRecord>lambdaUpdate()
                    .eq(StockRecord::getId, r.getId())
                    .eq(StockRecord::getStatus, StockRecord.STATUS_OCCUPIED)
                    .set(StockRecord::getStatus, StockRecord.STATUS_RELEASED));
            if (updated > 0) {
                skuMapper.restoreStock(r.getSkuId(), r.getQuantity());
                log.info("订单 {} 释放库存 skuId={} qty={}", orderNo, r.getSkuId(), r.getQuantity());
            }
        }
    }

    /** 确认收货：待收货 → 已完成 */
    @Transactional(rollbackFor = Exception.class)
    public void receive(Long userId, String orderNo) {
        Order order = getByOrderNo(userId, orderNo);
        OrderStatus current = OrderStatus.of(order.getStatus());

        if (current != OrderStatus.PENDING_RECEIVE) {
            throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL,
                    "当前状态【" + (current == null ? "未知" : current.getDesc()) + "】不可确认收货");
        }

        int affected = orderMapper.transitStatus(order.getId(),
                OrderStatus.PENDING_RECEIVE.getCode(), OrderStatus.COMPLETED.getCode());
        if (affected == 0) {
            throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL, "订单状态已变化，请刷新后重试");
        }

        orderMapper.update(null, Wrappers.<Order>lambdaUpdate()
                .eq(Order::getId, order.getId())
                .set(Order::getReceiveTime, LocalDateTime.now()));
        benefits.earn(order);
    }
}
