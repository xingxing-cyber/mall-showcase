SET NAMES utf8mb4;

-- 第一阶段增量脚本：在当前商城库执行，保留旧表和数据，可重复运行。
CREATE TABLE IF NOT EXISTS account_version (
    user_id BIGINT PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS product_mark (
    user_id BIGINT NOT NULL, spu_id BIGINT NOT NULL, kind VARCHAR(12) NOT NULL,
    touched DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id,kind,spu_id), KEY recent (user_id,kind,touched)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS shop_image (
    id CHAR(36) PRIMARY KEY, user_id BIGINT NOT NULL, mime VARCHAR(20) NOT NULL,
    content MEDIUMBLOB NOT NULL, created DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY owner_created (user_id,created)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS shipment (
    order_no VARCHAR(32) PRIMARY KEY, carrier VARCHAR(50) NOT NULL, tracking VARCHAR(64) NOT NULL,
    shipped DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS refund_request (
    id BIGINT PRIMARY KEY AUTO_INCREMENT, order_no VARCHAR(32) NOT NULL, prior_status TINYINT NOT NULL,
    amount DECIMAL(12,2) NOT NULL, reason VARCHAR(300) NOT NULL,
    decision TINYINT NOT NULL DEFAULT 0 COMMENT '0待审核 1同意 2拒绝',
    reply VARCHAR(300), reviewer BIGINT, created DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed DATETIME, KEY order_history (order_no,id), KEY queue (decision,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
