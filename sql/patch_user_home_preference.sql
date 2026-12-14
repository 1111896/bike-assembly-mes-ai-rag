-- Run against the MES MySQL database; safe to re-run.
CREATE TABLE IF NOT EXISTS user_home_preference (
  user_id BIGINT NOT NULL PRIMARY KEY,
  shortcut_keys JSON NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_user_home_preference_user FOREIGN KEY (user_id)
    REFERENCES sys_user(user_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='用户个人工作台快捷入口配置';
