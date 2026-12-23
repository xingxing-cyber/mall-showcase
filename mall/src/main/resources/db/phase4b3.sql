SET NAMES utf8mb4;

-- B3：只发布管理员明确批准的索引版本。重建索引时撤销旧版本，需重新确认。
CREATE TABLE IF NOT EXISTS ai_rag_config (
  id TINYINT PRIMARY KEY,
  enabled TINYINT NOT NULL DEFAULT 0,
  base_id BIGINT NULL,
  index_id BIGINT NULL,
  top_k INT NOT NULL DEFAULT 3,
  min_score DOUBLE NOT NULL DEFAULT 0.3,
  keyword_weight INT NOT NULL DEFAULT 55,
  version BIGINT NOT NULL DEFAULT 0,
  FOREIGN KEY(base_id) REFERENCES knowledge_base(id) ON DELETE SET NULL,
  FOREIGN KEY(index_id) REFERENCES knowledge_index(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT IGNORE INTO ai_rag_config(id) VALUES(1);

-- 仅存关联键，不复制原文。删除向量/消息时清理引用。
CREATE TABLE IF NOT EXISTS ai_chat_source (
  message_id BIGINT NOT NULL,
  position_no INT NOT NULL,
  index_id BIGINT NOT NULL,
  document_id BIGINT NOT NULL,
  seq INT NOT NULL,
  PRIMARY KEY(message_id,position_no),
  FOREIGN KEY(message_id) REFERENCES ai_chat_message(id) ON DELETE CASCADE,
  FOREIGN KEY(index_id,document_id,seq) REFERENCES knowledge_vector(index_id,document_id,seq) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 独立于模型计费记录；不存会话、用户、提问、片段正文和异常信息。
CREATE TABLE IF NOT EXISTS ai_rag_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  base_id BIGINT NULL,
  index_id BIGINT NULL,
  outcome VARCHAR(20) NOT NULL,
  follow_up TINYINT NOT NULL,
  hit_count INT NOT NULL,
  matches_text VARCHAR(512) NOT NULL,
  min_score DOUBLE NOT NULL,
  elapsed_ms BIGINT NOT NULL,
  created DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
