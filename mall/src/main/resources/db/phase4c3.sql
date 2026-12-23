SET NAMES utf8mb4;

-- C3: explicit opt-in for one exact release. Existing agents stay private.
CREATE TABLE IF NOT EXISTS ai_agent_store (
  agent_id BIGINT PRIMARY KEY,
  version INT NOT NULL,
  FOREIGN KEY(agent_id,version) REFERENCES ai_agent_version(agent_id,version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Only a sanitized summary is stored. No model messages, arguments, private balances or keys.
CREATE TABLE IF NOT EXISTS ai_agent_trace (
  message_id BIGINT PRIMARY KEY,
  agent_id BIGINT NOT NULL,
  version INT NOT NULL,
  summary TEXT NOT NULL,
  FOREIGN KEY(message_id) REFERENCES ai_chat_message(id) ON DELETE CASCADE,
  FOREIGN KEY(agent_id,version) REFERENCES ai_agent_version(agent_id,version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
