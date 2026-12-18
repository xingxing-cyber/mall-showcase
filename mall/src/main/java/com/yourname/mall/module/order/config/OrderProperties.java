package com.yourname.mall.module.order.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 订单超时配置。
 *
 * dev = 2 分钟（方便演示），prod = 30 分钟（真实场景）。
 * 通过 application-{profile}.yml 覆盖。
 */
@Data
@Component
@ConfigurationProperties(prefix = "mall.order")
public class OrderProperties {

    /** 未支付订单超时时长（秒） */
    private long timeoutSeconds = 1800;

    /** 定时扫描间隔（毫秒） */
    private long scanIntervalMs = 60000;

    /** 每轮最多处理多少条，防止一次处理太多拖垮数据库 */
    private int batchSize = 100;

    /** 分布式锁的持有时长（秒） */
    private long lockSeconds = 60;
}
