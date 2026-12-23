SET NAMES utf8mb4;

-- 第二阶段 B：只增表，不追溯旧订单，也不向现有用户自动发券。
CREATE TABLE IF NOT EXISTS coupon_campaign (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, title VARCHAR(60) NOT NULL,
  kind VARCHAR(10) NOT NULL, threshold_amount DECIMAL(10,2) NOT NULL,
  discount DECIMAL(10,2) NOT NULL COMMENT 'fixed 减免元数 / percent 支付百分比',
  quota INT NOT NULL, claimed INT NOT NULL DEFAULT 0, enabled TINYINT NOT NULL DEFAULT 1,
  starts DATETIME NOT NULL, ends DATETIME NOT NULL, KEY available (enabled,ends)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS user_coupon (
  user_id BIGINT NOT NULL, campaign_id BIGINT NOT NULL, order_no VARCHAR(32),
  claimed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY(user_id,campaign_id), UNIQUE KEY used_by(order_no), KEY campaign_usage(campaign_id,order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS reward_account (
  user_id BIGINT PRIMARY KEY, points BIGINT NOT NULL DEFAULT 0, growth BIGINT NOT NULL DEFAULT 0,
  checkin_day DATE NULL
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS reward_ledger (
  id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, reason VARCHAR(24) NOT NULL,
  order_no VARCHAR(32), points_delta BIGINT NOT NULL, growth_delta BIGINT NOT NULL,
  balance BIGINT NOT NULL, created DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY history(user_id,id), UNIQUE KEY order_event(order_no,reason)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS order_benefit (
  order_no VARCHAR(32) PRIMARY KEY, user_id BIGINT NOT NULL, tier VARCHAR(16) NOT NULL,
  member_discount DECIMAL(10,2) NOT NULL, coupon_id BIGINT NULL, coupon_title VARCHAR(60),
  coupon_discount DECIMAL(10,2) NOT NULL, points_used BIGINT NOT NULL,
  earned BIGINT NOT NULL DEFAULT 0, reversed TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
