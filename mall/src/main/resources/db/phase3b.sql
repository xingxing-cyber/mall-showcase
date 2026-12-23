SET NAMES utf8mb4;

-- 第三阶段 B：不改已有用户身份；超级管理员仍为保留账号 admin。
CREATE TABLE IF NOT EXISTS staff_role (
    user_id BIGINT PRIMARY KEY, role_code VARCHAR(24) NOT NULL
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS login_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, username VARCHAR(50) NOT NULL,
    success TINYINT NOT NULL, device VARCHAR(64) NOT NULL, created DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY account_events(username,id), KEY result_events(success,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS shop_settings (
    id TINYINT PRIMARY KEY, name VARCHAR(24) NOT NULL, logo VARCHAR(255) NOT NULL,
    freight DECIMAL(8,2) NOT NULL, timeout_seconds INT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS ai_settings (
    id TINYINT PRIMARY KEY, enabled TINYINT NOT NULL, endpoint VARCHAR(512) NOT NULL,
    model VARCHAR(128) NOT NULL, encrypted_key TEXT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
-- 支付截止时间按订单保存。历史订单为空，继续使用原部署的超时时长。
SET @deadline_ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
    AND table_name='orders' AND column_name='expire_time'), 'SELECT 1', 'ALTER TABLE orders ADD COLUMN expire_time DATETIME NULL');
PREPARE deadline_stmt FROM @deadline_ddl;
EXECUTE deadline_stmt;
DEALLOCATE PREPARE deadline_stmt;
