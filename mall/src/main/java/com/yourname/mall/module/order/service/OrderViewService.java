package com.yourname.mall.module.order.service;

import com.yourname.mall.module.order.config.OrderProperties;
import com.yourname.mall.module.order.dto.OrderCreateDTO;
import com.yourname.mall.module.order.entity.Order;
import com.yourname.mall.module.order.entity.OrderItem;
import com.yourname.mall.module.order.enums.OrderStatus;
import com.yourname.mall.module.order.vo.OrderVO;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/** 组装买家订单详情、支付倒计时与售后资格。下单仍由 OrderService 独立提交事务。 */
@Service
@RequiredArgsConstructor
public class OrderViewService {
    private final OrderService orderService;
    private final AfterSaleService afterSale;
    private final OrderProperties orderProperties;

    public OrderVO create(long userId, OrderCreateDTO dto) {
        Order order = orderService.create(userId, dto);
        return toVO(order, orderService.itemsOf(order.getId()));
    }

    public List<OrderVO> list(long userId, Integer status) {
        List<Order> orders = orderService.listByUser(userId, status);
        var items = orderService.itemsByOrder(orders);
        return orders.stream()
                .map(o -> toVO(o, items.getOrDefault(o.getId(), List.of())))
                .collect(Collectors.toList());
    }

    public OrderVO detail(long userId, String orderNo) {
        Order order = orderService.getByOrderNo(userId, orderNo);
        OrderVO vo = toVO(order,orderService.itemsOf(order.getId()));
        vo.setFulfillment(afterSale.details(orderNo));
        vo.setRefundable(afterSale.eligible(order));
        return vo;
    }

    private OrderVO toVO(Order o, List<OrderItem> items) {
        OrderVO vo = new OrderVO();
        vo.setId(o.getId());
        vo.setOrderNo(o.getOrderNo());
        vo.setTotalAmount(o.getTotalAmount());
        vo.setFreight(o.getFreight());
        vo.setPayAmount(o.getPayAmount());
        vo.setStatus(o.getStatus());
        OrderStatus st = OrderStatus.of(o.getStatus());
        vo.setStatusDesc(st == null ? "未知" : st.getDesc());
        vo.setReceiverInfo(o.getReceiverInfo());
        vo.setRemark(o.getRemark());
        vo.setPayTime(o.getPayTime());
        vo.setShipTime(o.getShipTime());
        vo.setReceiveTime(o.getReceiveTime());
        vo.setCreateTime(o.getCreateTime());

        // ★ 待支付订单计算支付截止时间，供前端倒计时
        if (o.getStatus() != null && o.getStatus() == 0 && o.getCreateTime() != null) {
            LocalDateTime expire = o.getExpireTime()!=null ? o.getExpireTime()
                    : o.getCreateTime().plusSeconds(orderProperties.getTimeoutSeconds());
            vo.setExpireTime(expire);
            long remain = Duration.between(LocalDateTime.now(), expire).getSeconds();
            vo.setRemainSeconds(Math.max(0, remain));
        }

        vo.setItems(items.stream().map(i -> {
            OrderVO.OrderItemVO iv = new OrderVO.OrderItemVO();
            iv.setId(i.getId());
            iv.setReviewed(i.isReviewed());
            iv.setSpuId(i.getSpuId());
            iv.setSkuId(i.getSkuId());
            iv.setProductName(i.getProductName());
            iv.setProductImage(i.getProductImage());
            iv.setSkuName(i.getSkuName());
            iv.setPrice(i.getPrice());
            iv.setQuantity(i.getQuantity());
            iv.setTotalPrice(i.getTotalPrice());
            return iv;
        }).collect(Collectors.toList()));
        return vo;
    }
}
