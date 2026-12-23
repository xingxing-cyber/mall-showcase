SET NAMES utf8mb4;

-- 活动名额不是独立的 SKU 库存。held = 排队中 + 未取消且未退款的订单。
CREATE TABLE IF NOT EXISTS flash_sale (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  sku_id BIGINT NOT NULL,
  list_price DECIMAL(10,2) NOT NULL,
  price DECIMAL(10,2) NOT NULL,
  quota INT NOT NULL,
  held INT NOT NULL DEFAULT 0,
  revision BIGINT NOT NULL DEFAULT 0,
  starts DATETIME NOT NULL,
  ends DATETIME NOT NULL,
  stopped TINYINT NOT NULL DEFAULT 0,
  KEY sale_window (stopped,ends),
  CHECK (held BETWEEN 0 AND quota AND price>0 AND price<list_price AND starts<ends)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 请求即持久化的订单命令。只有未完成的命令保留地址快照。
CREATE TABLE IF NOT EXISTS flash_request (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  sale_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  state VARCHAR(12) NOT NULL DEFAULT 'QUEUED',
  receiver_info TEXT,
  order_no VARCHAR(32) UNIQUE,
  failure VARCHAR(80),
  generation INT NOT NULL DEFAULT 1,
  attempts INT NOT NULL DEFAULT 0,
  next_at DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  created DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  UNIQUE KEY one_buyer (sale_id,user_id),
  KEY due (state,next_at,id),
  KEY sale_state (sale_id,state),
  FOREIGN KEY (sale_id) REFERENCES flash_sale(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
