SET NAMES utf8mb4;

-- The order transaction only appends an event. RabbitMQ receives the random event ID, never the body.
CREATE TABLE IF NOT EXISTS message_outbox (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id CHAR(36) NOT NULL UNIQUE,
  business_key VARCHAR(96) NOT NULL UNIQUE,
  recipient BIGINT NOT NULL,
  order_no VARCHAR(32),
  kind VARCHAR(16) NOT NULL,
  title VARCHAR(80) NOT NULL,
  body VARCHAR(1000),
  state VARCHAR(12) NOT NULL DEFAULT 'READY',
  attempts INT NOT NULL DEFAULT 0,
  replays INT NOT NULL DEFAULT 0,
  lease CHAR(36),
  next_at DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  failure VARCHAR(32),
  created DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  finished DATETIME(3),
  KEY outbox_due(next_at,id),
  KEY outbox_state(state,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
