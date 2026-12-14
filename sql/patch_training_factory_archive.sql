-- Additive, re-runnable schema for factory mapping and private report archives.
SET NAMES utf8mb4 COLLATE utf8mb4_unicode_ci;
SET @schema_name = DATABASE();

CREATE TABLE IF NOT EXISTS mes_factory (
  factory_id BIGINT NOT NULL AUTO_INCREMENT,
  factory_code VARCHAR(64) NOT NULL,
  factory_name VARCHAR(128) NOT NULL,
  latitude DECIMAL(10,7) NULL COMMENT 'GCJ-02 latitude',
  longitude DECIMAL(10,7) NULL COMMENT 'GCJ-02 longitude',
  status CHAR(1) NOT NULL DEFAULT '0',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (factory_id), UNIQUE KEY uk_mes_factory_code (factory_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='MES 厂区位置';

CREATE TABLE IF NOT EXISTS mes_report_archive (
  archive_id BIGINT NOT NULL AUTO_INCREMENT,
  owner_user_id BIGINT NOT NULL,
  report_type VARCHAR(40) NOT NULL,
  file_name VARCHAR(255) NOT NULL,
  object_key VARCHAR(512) NOT NULL,
  filter_json JSON NULL,
  data_scope VARCHAR(16) NOT NULL,
  file_size BIGINT NOT NULL,
  sha256 CHAR(64) NOT NULL,
  expires_at DATETIME NOT NULL,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (archive_id),
  KEY idx_mes_report_archive_owner_expiry (owner_user_id, expires_at),
  KEY idx_mes_report_archive_expiry (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='私有对象存储报表';

SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE base_work_unit ADD COLUMN factory_id BIGINT NULL COMMENT ''所属厂区；沿层级继承''', 'SELECT 1')
  FROM information_schema.columns WHERE table_schema=@schema_name AND table_name='base_work_unit' AND column_name='factory_id');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

INSERT INTO sys_menu (`menu_id`,`parent_id`,`menu_name`,`path`,`component`,`icon`,`visible`,`keep_alive`,`redirect`,`perms`,`menu_type`,`order_num`,`status`)
VALUES (1107,1100,'厂区与地图配置','factory-map','base/factory','MapLocation','1','0',NULL,'admin:work-unit:view','C',7,'0')
ON DUPLICATE KEY UPDATE `menu_name`=VALUES(`menu_name`),`component`=VALUES(`component`),`perms`=VALUES(`perms`),`status`='0';

INSERT IGNORE INTO sys_role_menu (`role_id`,`menu_id`)
SELECT rm.role_id, 1107 FROM sys_role_menu rm WHERE rm.menu_id=1104;
INSERT IGNORE INTO sys_role_menu (`role_id`,`menu_id`)
SELECT r.role_id, 1107 FROM sys_role r WHERE r.role_key IN ('admin','planner','viewer');
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE base_work_unit ADD COLUMN layout_x DECIMAL(6,3) NULL COMMENT ''厂区平面示意坐标 X，0..100''', 'SELECT 1')
  FROM information_schema.columns WHERE table_schema=@schema_name AND table_name='base_work_unit' AND column_name='layout_x');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE base_work_unit ADD COLUMN layout_y DECIMAL(6,3) NULL COMMENT ''厂区平面示意坐标 Y，0..100''', 'SELECT 1')
  FROM information_schema.columns WHERE table_schema=@schema_name AND table_name='base_work_unit' AND column_name='layout_y');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = (SELECT IF(COUNT(*) = 0, 'ALTER TABLE base_work_unit ADD INDEX idx_work_unit_factory (factory_id)', 'SELECT 1')
  FROM information_schema.statistics WHERE table_schema=@schema_name AND table_name='base_work_unit' AND index_name='idx_work_unit_factory');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
