-- MySQL: run after patch_ai_phase2.sql; safe to re-run. No images or plaintext vectors in these tables.
CREATE TABLE IF NOT EXISTS user_face_template (
  user_id BIGINT NOT NULL,
  embedding_ciphertext MEDIUMBLOB NOT NULL,
  consented_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  CONSTRAINT fk_face_template_user FOREIGN KEY (user_id) REFERENCES sys_user(user_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='加密的人脸特征模板，不存原始照片';

SET @face_schema = DATABASE();
SET @face_sql = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @face_schema AND table_name = 'user_face_template' AND column_name = 'template_version') = 0, 'ALTER TABLE user_face_template ADD COLUMN template_version VARCHAR(36) NOT NULL DEFAULT ''LEGACY''', 'SELECT 1');
PREPARE face_stmt FROM @face_sql; EXECUTE face_stmt; DEALLOCATE PREPARE face_stmt;
SET @face_sql = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @face_schema AND table_name = 'user_face_template' AND column_name = 'enrollment_source') = 0, 'ALTER TABLE user_face_template ADD COLUMN enrollment_source VARCHAR(24) NOT NULL DEFAULT ''LEGACY''', 'SELECT 1');
PREPARE face_stmt FROM @face_sql; EXECUTE face_stmt; DEALLOCATE PREPARE face_stmt;
SET @face_sql = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @face_schema AND table_name = 'user_face_template' AND column_name = 'index_status') = 0, 'ALTER TABLE user_face_template ADD COLUMN index_status VARCHAR(12) NOT NULL DEFAULT ''PENDING''', 'SELECT 1');
PREPARE face_stmt FROM @face_sql; EXECUTE face_stmt; DEALLOCATE PREPARE face_stmt;
SET @face_sql = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = @face_schema AND table_name = 'user_face_template' AND column_name = 'revoked') = 0, 'ALTER TABLE user_face_template ADD COLUMN revoked TINYINT(1) NOT NULL DEFAULT 0', 'SELECT 1');
PREPARE face_stmt FROM @face_sql; EXECUTE face_stmt; DEALLOCATE PREPARE face_stmt;

CREATE TABLE IF NOT EXISTS face_vector_sync_task (
  user_id BIGINT NOT NULL PRIMARY KEY,
  template_version VARCHAR(36) NOT NULL,
  operation VARCHAR(8) NOT NULL,
  attempts INT NOT NULL DEFAULT 0,
  next_attempt_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_face_sync_due (next_attempt_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='人脸向量同步任务；不含图像或特征';

-- Existing encrypted templates are reindexed using the existing encryption key.
UPDATE user_face_template SET template_version = UUID(), index_status = 'PENDING' WHERE template_version = 'LEGACY';
INSERT INTO face_vector_sync_task (user_id, template_version, operation)
SELECT user_id, template_version, IF(revoked = 1, 'DELETE', 'UPSERT') FROM user_face_template
WHERE index_status IN ('PENDING', 'ERROR')
ON DUPLICATE KEY UPDATE template_version = VALUES(template_version),
  operation = VALUES(operation), attempts = 0, next_attempt_at = NOW();
