SET NAMES utf8mb4;

-- 第四阶段 A：就地扩展原模型行，保留已保存的地址、启停状态和密文。1 号为可恢复的启动配置。
SET @model_ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE()
    AND table_name='ai_settings' AND column_name='managed'), 'DO 0',
    'ALTER TABLE ai_settings MODIFY id BIGINT NOT NULL AUTO_INCREMENT,
      ADD managed TINYINT NOT NULL DEFAULT 1,
      ADD label VARCHAR(48) NOT NULL DEFAULT ''客服模型'',
      ADD kind VARCHAR(12) NOT NULL DEFAULT ''CHAT'',
      ADD temperature DECIMAL(3,2) NOT NULL DEFAULT 0.70,
      ADD max_tokens INT NOT NULL DEFAULT 1024,
      ADD timeout_seconds INT NOT NULL DEFAULT 60,
      ADD input_rate DECIMAL(12,6) NULL,
      ADD output_rate DECIMAL(12,6) NULL');
PREPARE model_stmt FROM @model_ddl;
EXECUTE model_stmt;
DEALLOCATE PREPARE model_stmt;
INSERT IGNORE INTO ai_settings(id,enabled,endpoint,model,encrypted_key,managed) VALUES(1,0,'','','',0);
CREATE TABLE IF NOT EXISTS ai_routing (
  id TINYINT PRIMARY KEY, primary_id BIGINT NOT NULL, backup_id BIGINT NULL
) ENGINE=InnoDB;
INSERT IGNORE INTO ai_routing(id,primary_id) VALUES(1,1);
CREATE TABLE IF NOT EXISTS ai_prompt (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, content TEXT NOT NULL, created DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS ai_invocation (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, profile_id BIGINT NOT NULL, label VARCHAR(48) NOT NULL, model VARCHAR(128) NOT NULL,
  scene VARCHAR(12) NOT NULL, outcome VARCHAR(12) NOT NULL, elapsed_ms BIGINT NOT NULL,
  input_tokens INT NULL, output_tokens INT NULL, total_tokens INT NULL, cost DECIMAL(22,12) NULL,
  created DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY scene_date(scene,created), KEY by_profile(profile_id,id), KEY by_outcome(outcome,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
