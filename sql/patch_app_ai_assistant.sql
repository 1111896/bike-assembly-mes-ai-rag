-- Run against the MES MySQL database; safe to re-run.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS user_home_preference (
  user_id BIGINT NOT NULL PRIMARY KEY,
  shortcut_keys JSON NOT NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_user_home_preference_user FOREIGN KEY (user_id)
    REFERENCES sys_user(user_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='用户个人工作台快捷入口配置';

INSERT INTO sys_menu
    (menu_id, parent_id, menu_name, path, component, icon, visible, keep_alive,
     redirect, perms, menu_type, order_num, status)
VALUES
    (702, 0, 'AI 助手', NULL, NULL, NULL, '0', '0', NULL, 'app:ai:view', 'F', 8, '0')
ON DUPLICATE KEY UPDATE
    menu_name = VALUES(menu_name),
    perms = VALUES(perms),
    menu_type = VALUES(menu_type),
    order_num = VALUES(order_num),
    status = VALUES(status);

-- Grant only the App AI conversation entry to production and quality roles.
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.perms = 'app:ai:view' AND m.status = '0'
WHERE r.role_key IN ('operator', 'inspector')
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu rm
      WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );

-- Make the new shortcut available in existing saved home layouts. Visibility still depends on app:ai:view.
UPDATE user_home_preference
SET shortcut_keys = JSON_ARRAY_APPEND(shortcut_keys, '$', 'aiAssistant')
WHERE JSON_TYPE(shortcut_keys) = 'ARRAY'
  AND JSON_CONTAINS(shortcut_keys, JSON_QUOTE('aiAssistant')) = 0;
