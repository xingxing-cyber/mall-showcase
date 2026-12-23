SET NAMES utf8mb4;

-- 第四阶段 B1：原文件只保存在库内，删除知识库时一并清理文档与片段。
CREATE TABLE IF NOT EXISTS knowledge_base (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(60) NOT NULL UNIQUE,
  description VARCHAR(300) NOT NULL DEFAULT '',
  enabled TINYINT NOT NULL DEFAULT 1
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS knowledge_document (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  base_id BIGINT NOT NULL,
  filename VARCHAR(180) NOT NULL,
  file_size INT NOT NULL,
  source MEDIUMBLOB NOT NULL,
  enabled TINYINT NOT NULL DEFAULT 1,
  status VARCHAR(16) NOT NULL DEFAULT 'QUEUED',
  attempt INT NOT NULL DEFAULT 0,
  started DATETIME NULL,
  error_message VARCHAR(200) NULL,
  char_count INT NOT NULL DEFAULT 0,
  chunk_count INT NOT NULL DEFAULT 0,
  created DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY by_base(base_id,id), KEY by_status(status,id),
  FOREIGN KEY(base_id) REFERENCES knowledge_base(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS knowledge_chunk (
  document_id BIGINT NOT NULL,
  seq INT NOT NULL,
  content VARCHAR(500) NOT NULL,
  PRIMARY KEY(document_id,seq),
  FOREIGN KEY(document_id) REFERENCES knowledge_document(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
