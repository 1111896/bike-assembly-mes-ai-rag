-- ============================================================
-- Migration: JimuReport 积木报表集成
-- 新增报表设计器和预览菜单项 + 权限码。
-- 可重复执行（幂等）。
-- ============================================================

-- JimuReport 数据表（JimuReport 启动时自动创建，此处仅做参考）
-- 主要表：jimu_report, jimu_report_data_source, jimu_report_link, jimu_report_map, jimu_report_share

-- ==================== 报表菜单项（父节点 1500=报表中心） ====================
INSERT INTO `sys_menu` (`menu_id`, `parent_id`, `menu_name`, `path`, `component`, `icon`, `visible`, `keep_alive`, `redirect`, `perms`, `menu_type`, `order_num`, `status`) VALUES
(1506, 1500, '报表设计', 'report/jimu-designer', 'report/jimu/designer', 'EditPen', '1', '0', NULL, NULL, 'C', 6, '0'),
(1507, 1500, '自定义报表', 'report/jimu-viewer', 'report/jimu/viewer', 'DataAnalysis', '1', '0', NULL, NULL, 'C', 7, '0')
ON DUPLICATE KEY UPDATE `menu_name` = VALUES(`menu_name`), `component` = VALUES(`component`), `perms` = VALUES(`perms`), `menu_type` = VALUES(`menu_type`);

-- ==================== 权限码（按钮级） ====================
INSERT INTO `sys_menu` (`menu_id`, `parent_id`, `menu_name`, `path`, `component`, `icon`, `visible`, `keep_alive`, `redirect`, `perms`, `menu_type`, `order_num`, `status`) VALUES
(15061, 1506, '报表设计', NULL, NULL, NULL, '0', '0', NULL, 'admin:report:design', 'F', 1, '0'),
(15062, 1506, '报表导出', NULL, NULL, NULL, '0', '0', NULL, 'admin:report:export', 'F', 2, '0'),
(15071, 1507, '报表查看', NULL, NULL, NULL, '0', '0', NULL, 'admin:report:view', 'F', 1, '0')
ON DUPLICATE KEY UPDATE `menu_name` = VALUES(`menu_name`), `perms` = VALUES(`perms`), `menu_type` = VALUES(`menu_type`);

-- ==================== 授予 admin 角色权限 ====================
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.`role_id`, m.`menu_id`
FROM `sys_role` r CROSS JOIN `sys_menu` m
WHERE r.`role_key` = 'admin'
  AND m.`menu_id` IN (1506, 1507, 15061, 15062, 15071)
  AND NOT EXISTS (
      SELECT 1 FROM `sys_role_menu` rm
      WHERE rm.`role_id` = r.`role_id` AND rm.`menu_id` = m.`menu_id`
  );

-- ==================== 系统配置 ====================
INSERT INTO `sys_config` (`config_key`, `config_value`, `config_name`, `remark`) VALUES
('report.jimu.enabled', 'true', '积木报表开关', 'true=启用 false=禁用'),
('report.jimu.url', '', '积木报表地址', '留空使用同源部署，否则填写完整URL（如 http://192.168.1.10:8080）')
ON DUPLICATE KEY UPDATE `config_name` = VALUES(`config_name`), `remark` = VALUES(`remark`);
