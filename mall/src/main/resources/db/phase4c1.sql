SET NAMES utf8mb4;

-- C1: drafts are mutable, releases are append-only. No credentials or copies of knowledge documents.
CREATE TABLE IF NOT EXISTS ai_agent (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  draft TEXT NOT NULL,
  revision BIGINT NOT NULL DEFAULT 1,
  published INT NOT NULL DEFAULT 0,
  enabled TINYINT NOT NULL DEFAULT 0,
  deleted TINYINT NOT NULL DEFAULT 0,
  updated DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  KEY idx_agent_list(deleted,updated)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS ai_agent_version (
  agent_id BIGINT NOT NULL,
  version INT NOT NULL,
  config TEXT NOT NULL,
  restored_from INT NULL,
  created DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY(agent_id,version),
  FOREIGN KEY(agent_id) REFERENCES ai_agent(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
