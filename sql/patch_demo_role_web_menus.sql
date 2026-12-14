-- Restore role-appropriate management console routes for seeded demo accounts.
-- Idempotent: safe to apply repeatedly; does not grant admin/settings access.
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, grant_menu.menu_id
FROM sys_role r
JOIN (
  SELECT 'operator' AS role_key, 1600 AS menu_id UNION ALL
  SELECT 'operator', 1201 UNION ALL
  SELECT 'operator', 1202 UNION ALL
  SELECT 'inspector', 1600 UNION ALL
  SELECT 'inspector', 1401 UNION ALL
  SELECT 'inspector', 1402
) grant_menu ON grant_menu.role_key = r.role_key
JOIN sys_menu m ON m.menu_id = grant_menu.menu_id AND m.status = '0'
WHERE NOT EXISTS (
  SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
);
