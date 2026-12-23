SET NAMES utf8mb4;

-- B5：只关联本轮实际查到的 SKU 或本人订单，读取卡片时重新核对可见性。
CREATE TABLE IF NOT EXISTS ai_chat_card (
  message_id BIGINT NOT NULL,
  position_no INT NOT NULL,
  sku_id BIGINT NULL,
  order_id BIGINT NULL,
  PRIMARY KEY(message_id,position_no),
  FOREIGN KEY(message_id) REFERENCES ai_chat_message(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 每条回复只保留最近一次评价，不收集自由文本或买家联系方式。
CREATE TABLE IF NOT EXISTS ai_chat_feedback (
  message_id BIGINT PRIMARY KEY,
  rating VARCHAR(24) NOT NULL,
  updated DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_feedback_time(updated),
  FOREIGN KEY(message_id) REFERENCES ai_chat_message(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
