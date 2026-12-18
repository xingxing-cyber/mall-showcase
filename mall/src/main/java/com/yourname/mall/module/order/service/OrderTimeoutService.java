package com.yourname.mall.module.order.service;

import com.yourname.mall.module.order.config.OrderProperties;
import com.yourname.mall.module.order.entity.Order;
import com.yourname.mall.module.order.enums.OrderStatus;
import com.yourname.mall.module.order.mapper.OrderMapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 订单超时自动取消。
 *
 * 方案 §7.2 定版方案：Redis ZSet + 定时轮询。
 *
 * 设计要点：
 * 1. ★ 分布式锁：多实例部署时只有一个实例在扫，避免重复处理
 * 2. ★ 幂等：状态流转带 WHERE status=待支付，重复扫到也不会出错
 * 3. ★ 兜底：ZSet 数据丢了（Redis 重启没持久化），还有按时间扫库的兜底
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderTimeoutService {

    private final OrderService orderService;
    private final OrderMapper orderMapper;
    private final StringRedisTemplate redisTemplate;
    private final OrderProperties props;

    /** 超时队列 key，与 OrderService 中投递时使用的必须一致 */
    private static final String TIMEOUT_ZSET = OrderService.ORDER_TIMEOUT_ZSET;

    /** 分布式锁 key */
    private static final String LOCK_KEY = "mall:order:timeout:lock";

    public void scanAndCancel() {
        // ---------- 分布式锁：多实例只有一个能进来 ----------
        Boolean locked = redisTemplate.opsForValue()
                .setIfAbsent(LOCK_KEY, "1", Duration.ofSeconds(props.getLockSeconds()));
        if (!Boolean.TRUE.equals(locked)) {
            log.debug("已有实例在处理超时订单，跳过本轮");
            return;
        }

        try {
            int zsetHandled = cancelFromZSet();
            int fallbackHandled = cancelByDatabase();
            if (zsetHandled > 0 || fallbackHandled > 0) {
                log.info("超时取消完成：ZSet 处理 {} 单，兜底处理 {} 单", zsetHandled, fallbackHandled);
            }
        } catch (Exception e) {
            log.error("超时订单扫描异常", e);
        } finally {
            // ★ 必须释放锁，放在 finally 里
            try {
                redisTemplate.delete(LOCK_KEY);
            } catch (Exception e) {
                log.warn("释放超时任务锁失败（会自动过期）: {}", e.getMessage());
            }
        }
    }

    /**
     * 从 Redis ZSet 取到期订单。
     *
     * 以 score = 到期时间戳，ZRANGEBYSCORE 0 ~ now 即是所有已到期的。
     */
    private int cancelFromZSet() {
        Set<String> expired;
        try {
            expired = redisTemplate.opsForZSet()
                    .rangeByScore(TIMEOUT_ZSET, 0, System.currentTimeMillis(),
                            0, props.getBatchSize());
        } catch (Exception e) {
            log.warn("读取超时队列失败，转由数据库兜底: {}", e.getMessage());
            return 0;
        }
        if (expired == null || expired.isEmpty()) {
            return 0;
        }

        int count = 0;
        for (String orderNo : expired) {
            boolean cancelled = tryCancel(orderNo, "超时未支付");
            // 无论成功与否都要从队列移除：
            // 成功 → 处理完了；
            // 失败 → 说明订单已支付/已取消，也没必要再扫
            try {
                redisTemplate.opsForZSet().remove(TIMEOUT_ZSET, orderNo);
            } catch (Exception e) {
                log.warn("移除超时队列元素失败 orderNo={}: {}", orderNo, e.getMessage());
            }
            if (cancelled) {
                count++;
            }
        }
        return count;
    }

    /**
     * 兜底：直接按创建时间扫库。
     *
     * 为什么需要：如果 Redis 没开 AOF 又重启了，ZSet 会丢，
     * 那些订单就永远不会被取消。这条兜底保证业务完整性。
     */
    private int cancelByDatabase() {
        LocalDateTime deadline = LocalDateTime.now().minusSeconds(props.getTimeoutSeconds());

        List<Order> candidates = orderMapper.selectList(
                Wrappers.<Order>lambdaQuery()
                        .eq(Order::getStatus, OrderStatus.PENDING_PAY.getCode())
                        .and(q -> q.le(Order::getExpireTime,LocalDateTime.now())
                                .or(w -> w.isNull(Order::getExpireTime).lt(Order::getCreateTime,deadline)))
                        .last("LIMIT " + props.getBatchSize()));

        if (candidates.isEmpty()) {
            return 0;
        }

        int count = 0;
        for (Order o : candidates) {
            if (tryCancel(o.getOrderNo(), "超时未支付（兜底扫描）")) {
                count++;
            }
        }
        return count;
    }

    /**
     * 尝试取消单个订单。
     *
     * ★ 幂等的核心：transitStatus 带 WHERE status=待支付。
     * 如果订单已经被用户取消、或者刚好支付成功，affected=0，这里直接跳过。
     */
    private boolean tryCancel(String orderNo, String reason) {
        try {
            Order order = orderMapper.selectOne(Wrappers.<Order>lambdaQuery()
                    .eq(Order::getOrderNo, orderNo));
            if (order == null) {
                return false;
            }

            // 只有待支付才需要处理
            if (order.getStatus() != OrderStatus.PENDING_PAY.getCode()) {
                return false;
            }

            // 通过 Spring 代理复用用户取消事务，保证关单与库存释放一起提交。
            orderService.cancel(order.getUserId(),orderNo);
            log.info("订单 {} 已超时取消（{}）", orderNo, reason);
            return true;
        } catch (Exception e) {
            log.error("取消超时订单失败 orderNo={}", orderNo, e);
            return false;
        }
    }
}
