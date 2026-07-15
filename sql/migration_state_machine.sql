-- ============================================================
-- Migration: 工序流转状态机
-- 添加乐观锁 version 字段、实际时间、工序顺序号、返工次数、
-- 质检备注、状态流转日志表，以及新权限码。
-- 可重复执行（幂等）。
-- ============================================================

-- ==================== 安全 ALTER 存储过程 ====================
DROP PROCEDURE IF EXISTS `sm_add_column_if_missing`;

DELIMITER //

CREATE PROCEDURE `sm_add_column_if_missing`(
    IN tbl_name VARCHAR(128),
    IN col_name VARCHAR(128),
    IN col_def  VARCHAR(512)
)
BEGIN
    DECLARE cnt INT DEFAULT 0;
    SELECT COUNT(*) INTO cnt
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = tbl_name
      AND COLUMN_NAME = col_name;

    IF cnt = 0 THEN
        SET @dyn_sql = CONCAT('ALTER TABLE `', tbl_name, '` ADD COLUMN `', col_name, '` ', col_def);
        PREPARE stmt FROM @dyn_sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //

DELIMITER ;

-- ==================== pro_work_order 新增字段 ====================
CALL sm_add_column_if_missing('pro_work_order', 'version',           "INT          NOT NULL DEFAULT 0   COMMENT '乐观锁版本号'");
CALL sm_add_column_if_missing('pro_work_order', 'actual_start_time', "DATETIME     NULL                 COMMENT '实际开始时间'");
CALL sm_add_column_if_missing('pro_work_order', 'actual_end_time',   "DATETIME     NULL                 COMMENT '实际完工时间'");

-- ==================== pro_work_process 新增字段 ====================
CALL sm_add_column_if_missing('pro_work_process', 'version',        "INT          NOT NULL DEFAULT 0   COMMENT '乐观锁版本号'");
CALL sm_add_column_if_missing('pro_work_process', 'step_seq',       "INT          NOT NULL DEFAULT 0   COMMENT '工序顺序号（从1开始）'");
CALL sm_add_column_if_missing('pro_work_process', 'rework_count',   "INT          NOT NULL DEFAULT 0   COMMENT '返工次数'");
CALL sm_add_column_if_missing('pro_work_process', 'qc_result_note', "VARCHAR(500) NULL                 COMMENT '质检备注'");

DROP PROCEDURE IF EXISTS `sm_add_column_if_missing`;

-- ==================== 状态流转日志表 ====================
CREATE TABLE IF NOT EXISTS `pro_status_transition_log` (
    `log_id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '日志ID',
    `entity_type`     VARCHAR(32)  NOT NULL COMMENT '实体类型: WORK_ORDER / WORK_PROCESS',
    `entity_id`       BIGINT       NOT NULL COMMENT '实体主键ID',
    `from_status`     CHAR(1)      NOT NULL COMMENT '变更前状态',
    `to_status`       CHAR(1)      NOT NULL COMMENT '变更后状态',
    `action`          VARCHAR(32)  NOT NULL COMMENT '操作动作',
    `operator_user_id` BIGINT      NULL     COMMENT '操作人ID',
    `operator_name`   VARCHAR(64)  NULL     COMMENT '操作人姓名',
    `remark`          VARCHAR(500) NULL     COMMENT '备注',
    `transition_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '变更时间',
    PRIMARY KEY (`log_id`),
    INDEX `idx_tsl_entity` (`entity_type`, `entity_id`),
    INDEX `idx_tsl_time` (`transition_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='状态流转日志表';

-- ==================== 管理端新权限码（工单管理 1201 子权限） ====================
INSERT INTO `sys_menu` (`menu_id`, `parent_id`, `menu_name`, `path`, `component`, `icon`, `visible`, `keep_alive`, `redirect`, `perms`, `menu_type`, `order_num`, `status`) VALUES
(12015, 1201, '下达工单', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-order:release', 'F', 5, '0'),
(12016, 1201, '暂停工单', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-order:pause',   'F', 6, '0'),
(12017, 1201, '恢复工单', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-order:resume',  'F', 7, '0'),
(12018, 1201, '取消工单', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-order:cancel',  'F', 8, '0'),
(12019, 1201, '关闭工单', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-order:close',   'F', 9, '0')
ON DUPLICATE KEY UPDATE `menu_name` = VALUES(`menu_name`), `perms` = VALUES(`perms`), `menu_type` = VALUES(`menu_type`);

-- ==================== 管理端新权限码（生产工序 1202 子权限） ====================
INSERT INTO `sys_menu` (`menu_id`, `parent_id`, `menu_name`, `path`, `component`, `icon`, `visible`, `keep_alive`, `redirect`, `perms`, `menu_type`, `order_num`, `status`) VALUES
(12024, 1202, '跳过工序', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-process:skip',     'F', 4, '0'),
(12025, 1202, '取消工序', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-process:cancel',   'F', 5, '0'),
(12026, 1202, '质检通过', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-process:qc-pass',  'F', 6, '0'),
(12027, 1202, '质检驳回', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-process:qc-fail',  'F', 7, '0'),
(12028, 1202, '返工操作', NULL, NULL, NULL, '0', '0', NULL, 'admin:work-process:rework',   'F', 8, '0')
ON DUPLICATE KEY UPDATE `menu_name` = VALUES(`menu_name`), `perms` = VALUES(`perms`), `menu_type` = VALUES(`menu_type`);

-- ==================== 小程序新权限码（工序报工 300 子权限） ====================
INSERT INTO `sys_menu` (`menu_id`, `parent_id`, `menu_name`, `path`, `component`, `icon`, `visible`, `keep_alive`, `redirect`, `perms`, `menu_type`, `order_num`, `status`) VALUES
(306, 300, '报工',      NULL, NULL, NULL, '0', '0', NULL, 'app:work-process:report',         'F', 6, '0'),
(307, 300, '发起返工',  NULL, NULL, NULL, '0', '0', NULL, 'app:work-process:rework-start',   'F', 7, '0'),
(308, 300, '返工完成',  NULL, NULL, NULL, '0', '0', NULL, 'app:work-process:rework-complete', 'F', 8, '0')
ON DUPLICATE KEY UPDATE `menu_name` = VALUES(`menu_name`), `perms` = VALUES(`perms`), `menu_type` = VALUES(`menu_type`);

-- ==================== 给 admin 角色授予全部新权限 ====================
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.`role_id`, m.`menu_id`
FROM `sys_role` r
CROSS JOIN `sys_menu` m
WHERE r.`role_key` = 'admin'
  AND m.`menu_id` IN (12015, 12016, 12017, 12018, 12019, 12024, 12025, 12026, 12027, 12028, 306, 307, 308)
  AND NOT EXISTS (
      SELECT 1 FROM `sys_role_menu` rm
      WHERE rm.`role_id` = r.`role_id` AND rm.`menu_id` = m.`menu_id`
  );

-- ==================== 给 operator 角色授予小程序新权限 ====================
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.`role_id`, m.`menu_id`
FROM `sys_role` r
CROSS JOIN `sys_menu` m
WHERE r.`role_key` = 'operator'
  AND m.`menu_id` IN (306, 307, 308)
  AND NOT EXISTS (
      SELECT 1 FROM `sys_role_menu` rm
      WHERE rm.`role_id` = r.`role_id` AND rm.`menu_id` = m.`menu_id`
  );
