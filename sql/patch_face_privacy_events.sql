-- MySQL. Additive, repeatable migration; contains no biometric data.
CREATE TABLE IF NOT EXISTS user_face_event (
  event_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  actor_id BIGINT NULL,
  action VARCHAR(16) NOT NULL,
  result VARCHAR(8) NOT NULL,
  template_version VARCHAR(36) NULL,
  occurred_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  KEY idx_face_event_user_time (user_id, occurred_at, event_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='人脸隐私操作记录，不保存照片、向量、分数或令牌';
-- Intentionally no FK: deleting an account must not block pending vector cleanup.
