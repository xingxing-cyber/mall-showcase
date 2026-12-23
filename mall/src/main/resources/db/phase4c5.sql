SET NAMES utf8mb4;

-- C5: administrative event summaries. Old C3/C4 traces remain readable without invented round data.
CREATE TABLE IF NOT EXISTS ai_agent_execution (
  message_id BIGINT PRIMARY KEY,
  plan_id BIGINT NULL,
  events JSON NOT NULL,
  FOREIGN KEY(message_id) REFERENCES ai_agent_trace(message_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
