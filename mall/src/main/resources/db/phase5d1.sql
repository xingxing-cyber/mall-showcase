SET NAMES utf8mb4;

-- 仅记录演示模式创建的临时身份，正常商城不写入。过期失效与物理清理分离。
CREATE TABLE IF NOT EXISTS demo_guest (
  user_id BIGINT PRIMARY KEY,
  campaign_id BIGINT NOT NULL UNIQUE,
  expires_at DATETIME NOT NULL,
  KEY expiry (expires_at,user_id),
  FOREIGN KEY (user_id) REFERENCES `user`(id),
  FOREIGN KEY (campaign_id) REFERENCES coupon_campaign(id)
) ENGINE=InnoDB;
