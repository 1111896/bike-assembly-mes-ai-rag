-- Auto-generated from 数据库设计.xlsx
-- Project: bike-assembly-mes
-- Database: bike_assembly_mes

-- NOTE: 数据库由外部指定（命令行或 JDBC URL），此脚本不包含 CREATE DATABASE / USE 语句
-- 执行命令: mysql -u root -p <database_name> < sql/init.sql

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS `sys_config`;
DROP TABLE IF EXISTS `erp_sync_log`;
DROP TABLE IF EXISTS `saf_training`;
DROP TABLE IF EXISTS `saf_safety_event`;
DROP TABLE IF EXISTS `andon_alert`;
DROP TABLE IF EXISTS `eqm_repair_order`;
DROP TABLE IF EXISTS `eqm_maintenance`;
DROP TABLE IF EXISTS `qms_defect`;
DROP TABLE IF EXISTS `qms_inspection`;
DROP TABLE IF EXISTS `qms_inspection_item`;
DROP TABLE IF EXISTS `wms_stock_doc`;
DROP TABLE IF EXISTS `wms_inventory`;
DROP TABLE IF EXISTS `wms_location`;
DROP TABLE IF EXISTS `pro_work_process`;
DROP TABLE IF EXISTS `pro_work_order`;
DROP TABLE IF EXISTS `base_equipment`;
DROP TABLE IF EXISTS `base_route`;
DROP TABLE IF EXISTS `base_bom`;
DROP TABLE IF EXISTS `base_process`;
DROP TABLE IF EXISTS `base_work_unit`;
DROP TABLE IF EXISTS `base_item`;
DROP TABLE IF EXISTS `sys_oper_log`;
DROP TABLE IF EXISTS `sys_role_menu`;
DROP TABLE IF EXISTS `sys_menu`;
DROP TABLE IF EXISTS `sys_role`;
DROP TABLE IF EXISTS `sys_user`;
SET FOREIGN_KEY_CHECKS = 1;

-- 系统管理 / 用户信息表
CREATE TABLE `sys_user` (
  `user_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `username` VARCHAR(64) NOT NULL COMMENT '登录账号',
  `password` VARCHAR(128) NOT NULL COMMENT '密码密文',
  `nickname` VARCHAR(64) NULL COMMENT '用户姓名',
  `phone` VARCHAR(20) NULL COMMENT '手机号',
  `role_id` BIGINT NULL COMMENT '角色ID',
  `openid` VARCHAR(128) NULL COMMENT '微信openid',
  `avatar` VARCHAR(512) NULL COMMENT '微信头像URL',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NULL COMMENT '更新时间',
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `uk_sys_user_username` (`username`),
  UNIQUE KEY `uk_sys_user_openid` (`openid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户信息表';

-- 系统管理 / 角色表
CREATE TABLE `sys_role` (
  `role_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '角色ID',
  `role_name` VARCHAR(64) NOT NULL COMMENT '角色名称',
  `role_key` VARCHAR(64) NOT NULL COMMENT '角色编码',
  `data_scope` VARCHAR(16) NOT NULL DEFAULT 'SELF' COMMENT '数据范围: ALL=全部 SELF=本人',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`role_id`),
  UNIQUE KEY `uk_sys_role_role_key` (`role_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色表';

-- 系统管理 / 菜单权限表
CREATE TABLE `sys_menu` (
  `menu_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '菜单ID',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父菜单ID',
  `menu_name` VARCHAR(64) NOT NULL COMMENT '菜单名称',
  `path` VARCHAR(128) NULL COMMENT '路由路径',
  `perms` VARCHAR(128) NULL COMMENT '权限标识',
  `menu_type` CHAR(1) NOT NULL DEFAULT 'M' COMMENT '菜单类型',
  `order_num` INT NULL DEFAULT 0 COMMENT '排序',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  PRIMARY KEY (`menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='菜单权限表';

-- 系统管理 / 角色菜单关联表
CREATE TABLE `sys_role_menu` (
  `role_menu_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_id` BIGINT NOT NULL COMMENT '角色ID',
  `menu_id` BIGINT NOT NULL COMMENT '菜单/权限ID',
  PRIMARY KEY (`role_menu_id`),
  UNIQUE KEY `uk_role_menu` (`role_id`, `menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色-菜单/权限关联表';

-- 系统管理 / 操作日志表
CREATE TABLE `sys_oper_log` (
  `log_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `module` VARCHAR(64) NULL COMMENT '模块',
  `oper_type` VARCHAR(32) NULL COMMENT '操作类型',
  `oper_user` VARCHAR(64) NULL COMMENT '操作人',
  `oper_user_id` BIGINT NULL COMMENT '操作用户ID',
  `oper_ip` VARCHAR(64) NULL COMMENT 'IP地址',
  `request_method` VARCHAR(16) NULL COMMENT '请求方式',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `oper_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  `error_msg` VARCHAR(255) NULL COMMENT '错误信息',
  `change_summary` VARCHAR(500) NULL COMMENT '变更摘要',
  PRIMARY KEY (`log_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='操作日志表';

-- 基础数据 / 统一物料/产品表
CREATE TABLE `base_item` (
  `item_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '物料ID',
  `item_code` VARCHAR(64) NOT NULL COMMENT '物料编码',
  `item_name` VARCHAR(128) NOT NULL COMMENT '物料名称',
  `item_type` VARCHAR(1) NOT NULL COMMENT '物料类型',
  `spec_model` VARCHAR(128) NULL COMMENT '规格型号',
  `unit` VARCHAR(16) NOT NULL COMMENT '单位',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`item_id`),
  UNIQUE KEY `uk_base_item_item_code` (`item_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='统一物料/产品表（成品、半成品、零部件、原材料）';

-- 基础数据 / 生产单元表
CREATE TABLE `base_work_unit` (
  `unit_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '生产单元ID',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父级ID',
  `unit_code` VARCHAR(64) NOT NULL COMMENT '单元编码',
  `unit_name` VARCHAR(128) NOT NULL COMMENT '单元名称',
  `unit_type` CHAR(1) NOT NULL COMMENT '单元类型',
  `leader` VARCHAR(64) NULL COMMENT '负责人',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`unit_id`),
  UNIQUE KEY `uk_base_work_unit_unit_code` (`unit_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='生产单元表（部门/车间/产线/工位树形结构）';

-- 基础数据 / 工序表
CREATE TABLE `base_process` (
  `process_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '工序ID',
  `process_code` VARCHAR(64) NOT NULL COMMENT '工序编码',
  `process_name` VARCHAR(128) NOT NULL COMMENT '工序名称',
  `standard_minutes` INT NULL DEFAULT 0 COMMENT '标准工时分钟',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`process_id`),
  UNIQUE KEY `uk_base_process_process_code` (`process_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工序表';

-- 基础数据 / BOM主表
CREATE TABLE `base_bom` (
  `bom_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT 'BOM ID',
  `item_id` BIGINT NOT NULL COMMENT '成品物料ID',
  `bom_code` VARCHAR(64) NOT NULL COMMENT 'BOM编码',
  `version` VARCHAR(32) NOT NULL DEFAULT 'V1.0' COMMENT '版本',
  `details_json` JSON NOT NULL COMMENT '子件明细JSON',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`bom_id`),
  UNIQUE KEY `uk_base_bom_bom_code` (`bom_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='BOM主表（明细JSON）';

-- 基础数据 / 工艺路线主表
CREATE TABLE `base_route` (
  `route_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '路线ID',
  `item_id` BIGINT NOT NULL COMMENT '产品物料ID',
  `route_code` VARCHAR(64) NOT NULL COMMENT '路线编码',
  `version` VARCHAR(32) NOT NULL DEFAULT 'V1.0' COMMENT '版本',
  `steps_json` JSON NOT NULL COMMENT '工序步骤JSON',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`route_id`),
  UNIQUE KEY `uk_route_code_version` (`route_code`, `version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工艺路线主表（工序步骤JSON）';

-- 基础数据 / 设备台账表
CREATE TABLE `base_equipment` (
  `equipment_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '设备ID',
  `equipment_code` VARCHAR(64) NOT NULL COMMENT '设备编码',
  `equipment_name` VARCHAR(128) NOT NULL COMMENT '设备名称',
  `unit_id` BIGINT NULL COMMENT '所属生产单元',
  `model` VARCHAR(128) NULL COMMENT '规格型号',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '设备状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`equipment_id`),
  UNIQUE KEY `uk_base_equipment_equipment_code` (`equipment_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备台账表';

-- 生产执行 / 单车工单表
CREATE TABLE `pro_work_order` (
  `work_order_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '工单ID',
  `work_order_no` VARCHAR(64) NOT NULL COMMENT '工单编号',
  `order_no` VARCHAR(64) NULL COMMENT '订单号',
  `item_id` BIGINT NOT NULL COMMENT '产品ID',
  `plan_qty` DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '计划数量',
  `unit` VARCHAR(16) NOT NULL COMMENT '单位',
  `plan_start_time` DATETIME NULL COMMENT '计划开始时间',
  `plan_end_time` DATETIME NULL COMMENT '计划结束时间',
  `work_unit_id` BIGINT NULL COMMENT '派工单元',
  `route_id` BIGINT NULL COMMENT '工艺路线ID',
  `assignee_user_id` BIGINT NULL COMMENT '指派执行人ID',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '工单状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`work_order_id`),
  UNIQUE KEY `uk_pro_work_order_work_order_no` (`work_order_no`),
  INDEX `idx_pwo_assignee` (`assignee_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='单车工单表（订单及派工信息）';

-- 生产执行 / 工序流转表
CREATE TABLE `pro_work_process` (
  `process_record_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '流转记录ID',
  `work_order_id` BIGINT NOT NULL COMMENT '工单ID',
  `process_id` BIGINT NOT NULL COMMENT '工序ID',
  `equipment_id` BIGINT NULL COMMENT '设备ID',
  `operator` VARCHAR(64) NULL COMMENT '操作人',
  `operator_user_id` BIGINT NULL COMMENT '操作人ID',
  `start_time` DATETIME NULL COMMENT '开始时间',
  `end_time` DATETIME NULL COMMENT '结束时间',
  `report_qty` DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '报工数量',
  `qc_result` CHAR(1) NULL COMMENT '质检结果',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`process_record_id`),
  INDEX `idx_pwp_operator` (`operator_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工序流转表（报工、质检、扫码）';

-- 物料库存 / 仓储位置表
CREATE TABLE `wms_location` (
  `location_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '库位ID',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父级ID',
  `location_code` VARCHAR(64) NOT NULL COMMENT '位置编码',
  `location_name` VARCHAR(128) NOT NULL COMMENT '位置名称',
  `location_type` CHAR(1) NOT NULL COMMENT '位置类型',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`location_id`),
  UNIQUE KEY `uk_wms_location_location_code` (`location_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='仓储位置表（仓库/库区树形）';

-- 物料库存 / 库存表
CREATE TABLE `wms_inventory` (
  `inventory_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '库存ID',
  `item_id` BIGINT NOT NULL COMMENT '物料ID',
  `location_id` BIGINT NOT NULL COMMENT '库位ID',
  `qty` DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '库存数量',
  `locked_qty` DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '锁定数量',
  `batch_no` VARCHAR(64) NULL COMMENT '批次号',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`inventory_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='库存表（库存数量与锁定数量）';

-- 物料库存 / 库存单据主表
CREATE TABLE `wms_stock_doc` (
  `doc_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '单据ID',
  `doc_no` VARCHAR(64) NOT NULL COMMENT '单据编号',
  `doc_type` CHAR(1) NOT NULL COMMENT '单据类型',
  `related_order_no` VARCHAR(64) NULL COMMENT '关联单号',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '单据状态',
  `details_json` JSON NOT NULL COMMENT '明细JSON',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`doc_id`),
  UNIQUE KEY `uk_wms_stock_doc_doc_no` (`doc_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='库存单据主表（明细JSON）';

-- 质量管理 / 质检项标准表
CREATE TABLE `qms_inspection_item` (
  `inspection_item_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '质检项ID',
  `process_id` BIGINT NULL COMMENT '工序ID',
  `item_name` VARCHAR(128) NOT NULL COMMENT '质检项名称',
  `standard` VARCHAR(255) NULL COMMENT '检验标准',
  `check_method` VARCHAR(128) NULL COMMENT '检验方式',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`inspection_item_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='质检项标准表';

-- 质量管理 / 质检单表
CREATE TABLE `qms_inspection` (
  `inspection_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '质检单ID',
  `inspection_no` VARCHAR(64) NOT NULL COMMENT '质检单号',
  `work_order_id` BIGINT NOT NULL COMMENT '工单ID',
  `process_id` BIGINT NULL COMMENT '工序ID',
  `process_record_id` BIGINT NULL COMMENT '关联工序执行记录ID(pro_work_process.process_record_id)',
  `result` CHAR(1) NOT NULL DEFAULT '0' COMMENT '检验结果',
  `details_json` JSON NOT NULL COMMENT '质检明细JSON',
  `inspector` VARCHAR(64) NULL COMMENT '检验人',
  `inspector_user_id` BIGINT NULL COMMENT '检验人ID',
  `inspection_time` DATETIME NULL COMMENT '检验时间',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态: 0=待检, 1=已录入, 2=已确认',
  `inspection_round` INT NOT NULL DEFAULT 1 COMMENT '质检轮次（从1开始，初检=1，复检递增）',
  `parent_inspection_id` BIGINT NULL COMMENT '上一张质检单ID（复检时关联初检/上一次质检单）',
  `confirmed_by` VARCHAR(64) NULL COMMENT '确认人',
  `confirmed_user_id` BIGINT NULL COMMENT '确认人ID',
  `confirm_time` DATETIME NULL COMMENT '确认时间',
  `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`inspection_id`),
  UNIQUE KEY `uk_qms_inspection_inspection_no` (`inspection_no`),
  INDEX `idx_qi_inspector` (`inspector_user_id`),
  INDEX `idx_qms_process_record` (`process_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='质检单表（明细JSON）';

-- 质量管理 / 不合格品表
CREATE TABLE `qms_defect` (
  `defect_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '不合格品ID',
  `inspection_id` BIGINT NULL COMMENT '质检单ID',
  `work_order_id` BIGINT NOT NULL COMMENT '工单ID',
  `process_id` BIGINT NULL COMMENT '工序ID',
  `defect_type` VARCHAR(64) NOT NULL COMMENT '缺陷类型',
  `qty` DECIMAL(18,4) NOT NULL DEFAULT 0 COMMENT '数量',
  `handle_result` VARCHAR(255) NULL COMMENT '处理结果',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`defect_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='不合格品表（处理闭环）';

-- 设备管理 / 设备维护表
CREATE TABLE `eqm_maintenance` (
  `maintenance_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '维护ID',
  `equipment_id` BIGINT NOT NULL COMMENT '设备ID',
  `maintenance_type` CHAR(1) NOT NULL COMMENT '维护类型',
  `plan_time` DATETIME NULL COMMENT '计划时间',
  `finish_time` DATETIME NULL COMMENT '完成时间',
  `responsible_user` VARCHAR(64) NULL COMMENT '责任人',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `remark` VARCHAR(255) NULL COMMENT '备注',
  PRIMARY KEY (`maintenance_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备维护表（计划与记录合一）';

-- 设备管理 / 设备维修工单表
CREATE TABLE `eqm_repair_order` (
  `repair_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '维修单ID',
  `equipment_id` BIGINT NOT NULL COMMENT '设备ID',
  `fault_desc` VARCHAR(255) NOT NULL COMMENT '故障描述',
  `report_user` VARCHAR(64) NULL COMMENT '报修人',
  `reporter_user_id` BIGINT NULL COMMENT '报修人ID',
  `report_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报修时间',
  `repair_user` VARCHAR(64) NULL COMMENT '维修人',
  `handler_user_id` BIGINT NULL COMMENT '维修人ID',
  `finish_time` DATETIME NULL COMMENT '完成时间',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `result_desc` VARCHAR(255) NULL COMMENT '维修结果',
  PRIMARY KEY (`repair_id`),
  INDEX `idx_ero_reporter` (`reporter_user_id`),
  INDEX `idx_ero_handler` (`handler_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备维修工单表（报修、维修、验收）';

-- 安灯管理 / 安灯告警表
CREATE TABLE `andon_alert` (
  `alert_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '告警ID',
  `alert_no` VARCHAR(64) NOT NULL COMMENT '告警编号',
  `work_order_id` BIGINT NULL COMMENT '工单ID',
  `unit_id` BIGINT NULL COMMENT '生产单元ID',
  `equipment_id` BIGINT NULL COMMENT '设备ID',
  `alert_type` VARCHAR(64) NOT NULL COMMENT '告警类型',
  `alert_level` CHAR(1) NOT NULL DEFAULT '1' COMMENT '告警等级',
  `reporter_user_id` BIGINT NULL COMMENT '上报人ID',
  `handler_user_id` BIGINT NULL COMMENT '处理人ID',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '告警时间',
  `handle_time` DATETIME NULL COMMENT '处理时间',
  PRIMARY KEY (`alert_id`),
  UNIQUE KEY `uk_andon_alert_alert_no` (`alert_no`),
  INDEX `idx_aa_reporter` (`reporter_user_id`),
  INDEX `idx_aa_handler` (`handler_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='安灯告警表';

-- 安全管理 / 安全事件表
CREATE TABLE `saf_safety_event` (
  `event_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '事件ID',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父级ID',
  `event_type` CHAR(1) NOT NULL COMMENT '事件类型',
  `title` VARCHAR(128) NOT NULL COMMENT '事件标题',
  `level` CHAR(1) NULL COMMENT '风险等级',
  `responsible_user` VARCHAR(64) NULL COMMENT '责任人',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `event_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
  `close_time` DATETIME NULL COMMENT '关闭时间',
  PRIMARY KEY (`event_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='安全事件表（检查、隐患树形）';

-- 安全管理 / 培训活动表
CREATE TABLE `saf_training` (
  `training_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '培训ID',
  `training_title` VARCHAR(128) NOT NULL COMMENT '培训主题',
  `training_type` VARCHAR(64) NULL COMMENT '培训类型',
  `trainer` VARCHAR(64) NULL COMMENT '讲师',
  `start_time` DATETIME NULL COMMENT '开始时间',
  `end_time` DATETIME NULL COMMENT '结束时间',
  `users_json` JSON NULL COMMENT '参训人员JSON',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  PRIMARY KEY (`training_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='培训活动表（计划、记录、人员JSON）';

-- ERP同步 / ERP同步日志表
CREATE TABLE `erp_sync_log` (
  `sync_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '同步ID',
  `biz_type` VARCHAR(64) NOT NULL COMMENT '业务类型',
  `biz_id` VARCHAR(64) NULL COMMENT '业务ID',
  `sync_direction` CHAR(1) NOT NULL COMMENT '同步方向',
  `sync_status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '同步状态',
  `request_data` JSON NULL COMMENT '请求数据',
  `response_data` JSON NULL COMMENT '响应数据',
  `sync_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '同步时间',
  PRIMARY KEY (`sync_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP同步日志表';

-- 系统配置 / 系统参数配置表
CREATE TABLE `sys_config` (
  `config_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '配置ID',
  `config_key` VARCHAR(128) NOT NULL COMMENT '配置键',
  `config_value` VARCHAR(255) NULL COMMENT '配置值',
  `config_name` VARCHAR(128) NOT NULL COMMENT '配置名称',
  `config_type` VARCHAR(64) NULL COMMENT '配置类型',
  `status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '状态',
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`config_id`),
  UNIQUE KEY `uk_sys_config_config_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统参数配置表';

-- Foreign keys
SET FOREIGN_KEY_CHECKS = 0;
ALTER TABLE `sys_user` ADD CONSTRAINT `fk_sys_user_role_id` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`role_id`);
ALTER TABLE `sys_role_menu` ADD CONSTRAINT `fk_srm_role_id` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`role_id`);
ALTER TABLE `sys_role_menu` ADD CONSTRAINT `fk_srm_menu_id` FOREIGN KEY (`menu_id`) REFERENCES `sys_menu` (`menu_id`);
ALTER TABLE `base_bom` ADD CONSTRAINT `fk_base_bom_item_id` FOREIGN KEY (`item_id`) REFERENCES `base_item` (`item_id`);
ALTER TABLE `base_route` ADD CONSTRAINT `fk_base_route_item_id` FOREIGN KEY (`item_id`) REFERENCES `base_item` (`item_id`);
ALTER TABLE `base_equipment` ADD CONSTRAINT `fk_base_equipment_unit_id` FOREIGN KEY (`unit_id`) REFERENCES `base_work_unit` (`unit_id`);
ALTER TABLE `pro_work_order` ADD CONSTRAINT `fk_pro_work_order_item_id` FOREIGN KEY (`item_id`) REFERENCES `base_item` (`item_id`);
ALTER TABLE `pro_work_order` ADD CONSTRAINT `fk_pro_work_order_work_unit_id` FOREIGN KEY (`work_unit_id`) REFERENCES `base_work_unit` (`unit_id`);
ALTER TABLE `pro_work_order` ADD CONSTRAINT `fk_pro_work_order_route_id` FOREIGN KEY (`route_id`) REFERENCES `base_route` (`route_id`);
ALTER TABLE `pro_work_process` ADD CONSTRAINT `fk_pro_work_process_work_order_id` FOREIGN KEY (`work_order_id`) REFERENCES `pro_work_order` (`work_order_id`);
ALTER TABLE `pro_work_process` ADD CONSTRAINT `fk_pro_work_process_process_id` FOREIGN KEY (`process_id`) REFERENCES `base_process` (`process_id`);
ALTER TABLE `pro_work_process` ADD CONSTRAINT `fk_pro_work_process_equipment_id` FOREIGN KEY (`equipment_id`) REFERENCES `base_equipment` (`equipment_id`);
ALTER TABLE `wms_inventory` ADD CONSTRAINT `fk_wms_inventory_item_id` FOREIGN KEY (`item_id`) REFERENCES `base_item` (`item_id`);
ALTER TABLE `wms_inventory` ADD CONSTRAINT `fk_wms_inventory_location_id` FOREIGN KEY (`location_id`) REFERENCES `wms_location` (`location_id`);
ALTER TABLE `qms_inspection_item` ADD CONSTRAINT `fk_qms_inspection_item_process_id` FOREIGN KEY (`process_id`) REFERENCES `base_process` (`process_id`);
ALTER TABLE `qms_inspection` ADD CONSTRAINT `fk_qms_inspection_work_order_id` FOREIGN KEY (`work_order_id`) REFERENCES `pro_work_order` (`work_order_id`);
ALTER TABLE `qms_inspection` ADD CONSTRAINT `fk_qms_inspection_process_id` FOREIGN KEY (`process_id`) REFERENCES `base_process` (`process_id`);
ALTER TABLE `qms_defect` ADD CONSTRAINT `fk_qms_defect_inspection_id` FOREIGN KEY (`inspection_id`) REFERENCES `qms_inspection` (`inspection_id`);
ALTER TABLE `qms_defect` ADD CONSTRAINT `fk_qms_defect_work_order_id` FOREIGN KEY (`work_order_id`) REFERENCES `pro_work_order` (`work_order_id`);
ALTER TABLE `qms_defect` ADD CONSTRAINT `fk_qms_defect_process_id` FOREIGN KEY (`process_id`) REFERENCES `base_process` (`process_id`);
ALTER TABLE `eqm_maintenance` ADD CONSTRAINT `fk_eqm_maintenance_equipment_id` FOREIGN KEY (`equipment_id`) REFERENCES `base_equipment` (`equipment_id`);
ALTER TABLE `eqm_repair_order` ADD CONSTRAINT `fk_eqm_repair_order_equipment_id` FOREIGN KEY (`equipment_id`) REFERENCES `base_equipment` (`equipment_id`);
ALTER TABLE `andon_alert` ADD CONSTRAINT `fk_andon_alert_work_order_id` FOREIGN KEY (`work_order_id`) REFERENCES `pro_work_order` (`work_order_id`);
ALTER TABLE `andon_alert` ADD CONSTRAINT `fk_andon_alert_unit_id` FOREIGN KEY (`unit_id`) REFERENCES `base_work_unit` (`unit_id`);
ALTER TABLE `andon_alert` ADD CONSTRAINT `fk_andon_alert_equipment_id` FOREIGN KEY (`equipment_id`) REFERENCES `base_equipment` (`equipment_id`);
SET FOREIGN_KEY_CHECKS = 1;

-- Minimal seed data for local testing
INSERT INTO `sys_role` (`role_id`, `role_key`, `role_name`, `data_scope`, `status`, `create_time`) VALUES
  (1, 'admin', '系统管理员', 'ALL', '0', NOW()),
  (2, 'user', '普通用户', 'SELF', '0', NOW()),
  (3, 'operator', '生产操作员', 'SELF', '0', NOW()),
  (4, 'inspector', '质量检验员', 'ALL', '0', NOW()),
  (5, 'maintainer', '维修人员', 'SELF', '0', NOW()),
  (6, 'supervisor', '班组管理员', 'ALL', '0', NOW()),
  (7, 'warehouse', '仓库人员', 'SELF', '0', NOW())
ON DUPLICATE KEY UPDATE `role_name` = VALUES(`role_name`), `data_scope` = VALUES(`data_scope`);

INSERT INTO `sys_user` (`user_id`, `username`, `password`, `nickname`, `phone`, `role_id`, `status`, `create_time`) VALUES
  (1, 'admin', '$2a$10$egz8SQ/GFyZpXTKg2ML3oeLlxA8qT4gLRGKgY2QDhekgFPAPqnvQm', '系统管理员', '13800000000', 1, '0', NOW())
ON DUPLICATE KEY UPDATE `nickname` = VALUES(`nickname`);

-- 权限节点种子数据（menu_type=F）
INSERT INTO `sys_menu` (`menu_id`, `parent_id`, `menu_name`, `path`, `perms`, `menu_type`, `order_num`, `status`) VALUES
(100, 0, '首页', NULL, NULL, 'M', 1, '0'),
(101, 100, '查看首页', NULL, 'app:home:view', 'F', 1, '0'),
(200, 0, '工单', NULL, NULL, 'M', 2, '0'),
(201, 200, '查看本人', NULL, 'app:work-order:view', 'F', 1, '0'),
(202, 200, '查看全部', NULL, 'app:work-order:view-all', 'F', 2, '0'),
(300, 0, '工序报工', NULL, NULL, 'M', 3, '0'),
(301, 300, '查看本人', NULL, 'app:work-process:view', 'F', 1, '0'),
(302, 300, '查看全部', NULL, 'app:work-process:view-all', 'F', 2, '0'),
(303, 300, '新建报工', NULL, 'app:work-process:create', 'F', 3, '0'),
(304, 300, '开始工序', NULL, 'app:work-process:start', 'F', 4, '0'),
(305, 300, '完成工序', NULL, 'app:work-process:complete', 'F', 5, '0'),
(400, 0, '质量检验', NULL, NULL, 'M', 4, '0'),
(401, 400, '查看本人', NULL, 'app:inspection:view', 'F', 1, '0'),
(402, 400, '查看全部', NULL, 'app:inspection:view-all', 'F', 2, '0'),
(403, 400, '录入检验', NULL, 'app:inspection:create', 'F', 3, '0'),
(404, 400, '确认结果', NULL, 'app:inspection:confirm', 'F', 4, '0'),
(500, 0, '安灯告警', NULL, NULL, 'M', 5, '0'),
(501, 500, '查看本人', NULL, 'app:andon:view', 'F', 1, '0'),
(502, 500, '查看全部', NULL, 'app:andon:view-all', 'F', 2, '0'),
(503, 500, '上报告警', NULL, 'app:andon:create', 'F', 3, '0'),
(504, 500, '处理告警', NULL, 'app:andon:handle', 'F', 4, '0'),
(505, 500, '关闭告警', NULL, 'app:andon:close', 'F', 5, '0'),
(506, 500, '查看待处理', NULL, 'app:andon:view-pending', 'F', 6, '0'),
(600, 0, '设备报修', NULL, NULL, 'M', 6, '0'),
(601, 600, '查看本人', NULL, 'app:repair:view', 'F', 1, '0'),
(602, 600, '查看全部', NULL, 'app:repair:view-all', 'F', 2, '0'),
(603, 600, '提交报修', NULL, 'app:repair:create', 'F', 3, '0'),
(604, 600, '受理维修', NULL, 'app:repair:accept', 'F', 4, '0'),
(605, 600, '完成维修', NULL, 'app:repair:complete', 'F', 5, '0'),
(606, 600, '查看待处理', NULL, 'app:repair:view-pending', 'F', 6, '0'),
(700, 0, '库存查询', NULL, NULL, 'M', 7, '0'),
(701, 700, '查看库存', NULL, 'app:inventory:view', 'F', 1, '0'),
(900, 0, '系统管理', NULL, NULL, 'M', 9, '0'),
(901, 900, '查看用户', NULL, 'admin:user:view', 'F', 1, '0'),
(902, 900, '管理用户', NULL, 'admin:user:manage', 'F', 2, '0'),
(903, 900, '查看角色', NULL, 'admin:role:view', 'F', 3, '0'),
(904, 900, '管理角色', NULL, 'admin:role:manage', 'F', 4, '0'),
(905, 900, '权限配置', NULL, 'admin:permission:manage', 'F', 5, '0'),
(910, 0, '工单管理', NULL, NULL, 'M', 10, '0'),
(911, 910, '指派执行人', NULL, 'admin:work-order:assign', 'F', 1, '0')
ON DUPLICATE KEY UPDATE `menu_name` = VALUES(`menu_name`), `perms` = VALUES(`perms`), `menu_type` = VALUES(`menu_type`);

-- 管理员角色绑定全部权限
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id FROM sys_role r
CROSS JOIN sys_menu m
WHERE r.role_key = 'admin' AND m.menu_type = 'F' AND m.status = '0'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- ==================== 各角色权限分配 ====================

-- 普通用户：基础小程序功能
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'user' AND m.perms IN (
    'app:home:view', 'app:work-order:view',
    'app:work-process:view',
    'app:andon:view', 'app:repair:view',
    'app:inventory:view'
) AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- 生产操作员：工单/报工/安灯/报修/库存
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'operator' AND m.perms IN (
    'app:home:view', 'app:work-order:view',
    'app:work-process:view', 'app:work-process:create',
    'app:work-process:start', 'app:work-process:complete',
    'app:andon:view', 'app:andon:create',
    'app:repair:view', 'app:repair:create',
    'app:inventory:view'
) AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- 质量检验员：检验全权限 + 基础功能 + 关联数据查看
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'inspector' AND m.perms IN (
    'app:home:view',
    'app:work-order:view', 'app:work-order:view-all',
    'app:work-process:view', 'app:work-process:view-all',
    'app:inspection:view', 'app:inspection:view-all',
    'app:inspection:create', 'app:inspection:confirm',
    'app:inventory:view'
) AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- 维修人员：报修全权限 + 基础功能
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'maintainer' AND m.perms IN (
    'app:home:view', 'app:repair:view',
    'app:repair:accept', 'app:repair:complete',
    'app:repair:view-pending',
    'app:inventory:view'
) AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- 班组管理员：查看全部数据权限 + 安灯处理/关闭
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'supervisor' AND m.perms IN (
    'app:home:view',
    'app:work-order:view', 'app:work-order:view-all',
    'app:work-process:view', 'app:work-process:view-all',
    'app:inspection:view', 'app:inspection:view-all',
    'app:andon:view', 'app:andon:view-all',
    'app:andon:view-pending',
    'app:andon:handle', 'app:andon:close',
    'app:repair:view', 'app:repair:view-all',
    'app:inventory:view'
) AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- 仓库人员：仅库存功能
INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.role_id, m.menu_id FROM sys_role r, sys_menu m
WHERE r.role_key = 'warehouse' AND m.perms IN (
    'app:home:view', 'app:inventory:view'
) AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

INSERT INTO `sys_config` (`config_id`, `config_key`, `config_value`, `config_name`, `config_type`, `status`, `update_time`) VALUES
  (1, 'system.name', 'Bike Assembly MES', '系统名称', 'system', '0', NOW())
ON DUPLICATE KEY UPDATE `config_value` = VALUES(`config_value`);
