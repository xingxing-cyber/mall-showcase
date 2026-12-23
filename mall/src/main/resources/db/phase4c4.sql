SET NAMES utf8mb4;

-- C4: one durable, owner-bound decision per verified quotation. No model-supplied action IDs.
CREATE TABLE IF NOT EXISTS ai_cart_plan (
  id BIGINT PRIMARY KEY,
  display_id BIGINT NOT NULL UNIQUE,
  user_id BIGINT NOT NULL,
  session_id BIGINT NOT NULL,
  agent_id BIGINT NOT NULL,
  version INT NOT NULL,
  snapshot TEXT NOT NULL,
  state VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  expires_at BIGINT NOT NULL,
  created DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  decided DATETIME(3) NULL,
  KEY idx_plan_session(session_id,state),
  KEY idx_plan_guide(agent_id,state),
  FOREIGN KEY(id) REFERENCES ai_agent_trace(message_id) ON DELETE CASCADE,
  FOREIGN KEY(display_id) REFERENCES ai_chat_message(id) ON DELETE CASCADE,
  FOREIGN KEY(agent_id,version) REFERENCES ai_agent_version(agent_id,version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
