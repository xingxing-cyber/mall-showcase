SET NAMES utf8mb4;

-- B2：每库一个当前索引，重建时更换索引 ID；NULL 表示已确认但尚未处理的片段。
CREATE TABLE IF NOT EXISTS knowledge_index (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  base_id BIGINT NOT NULL UNIQUE,
  profile_id BIGINT NOT NULL,
  endpoint VARCHAR(512) NOT NULL,
  model VARCHAR(128) NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'QUEUED',
  total INT NOT NULL,
  completed INT NOT NULL DEFAULT 0,
  dimensions INT NOT NULL DEFAULT 0,
  heartbeat DATETIME NULL,
  error_message VARCHAR(200) NULL,
  KEY by_status(status,id),
  FOREIGN KEY(base_id) REFERENCES knowledge_base(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS knowledge_vector (
  index_id BIGINT NOT NULL,
  document_id BIGINT NOT NULL,
  seq INT NOT NULL,
  embedding BLOB NULL,
  PRIMARY KEY(index_id,document_id,seq),
  FOREIGN KEY(index_id) REFERENCES knowledge_index(id) ON DELETE CASCADE,
  FOREIGN KEY(document_id,seq) REFERENCES knowledge_chunk(document_id,seq) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
