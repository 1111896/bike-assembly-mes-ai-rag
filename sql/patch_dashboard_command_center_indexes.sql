-- Dashboard monthly rollups, process-cycle averages and BOM inventory coverage.
-- Safe to rerun against an existing MySQL 8 database.
SET @schema_name = DATABASE();

SET @ddl = IF(
  (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = @schema_name AND table_name = 'base_bom' AND index_name = 'idx_base_bom_item_status_id') = 0,
  'ALTER TABLE base_bom ADD INDEX idx_base_bom_item_status_id (item_id, status, bom_id)',
  'SELECT 1'
);
PREPARE dashboard_index_stmt FROM @ddl;
EXECUTE dashboard_index_stmt;
DEALLOCATE PREPARE dashboard_index_stmt;

SET @ddl = IF(
  (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = @schema_name AND table_name = 'pro_work_order' AND index_name = 'idx_pwo_unit_status_item') = 0,
  'ALTER TABLE pro_work_order ADD INDEX idx_pwo_unit_status_item (work_unit_id, status, item_id)',
  'SELECT 1'
);
PREPARE dashboard_index_stmt FROM @ddl;
EXECUTE dashboard_index_stmt;
DEALLOCATE PREPARE dashboard_index_stmt;

SET @ddl = IF(
  (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = @schema_name AND table_name = 'pro_work_order' AND index_name = 'idx_pwo_assignee_status_item') = 0,
  'ALTER TABLE pro_work_order ADD INDEX idx_pwo_assignee_status_item (assignee_user_id, status, item_id)',
  'SELECT 1'
);
PREPARE dashboard_index_stmt FROM @ddl;
EXECUTE dashboard_index_stmt;
DEALLOCATE PREPARE dashboard_index_stmt;

SET @ddl = IF(
  (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = @schema_name AND table_name = 'pro_work_process' AND index_name = 'idx_pwp_process_status_end') = 0,
  'ALTER TABLE pro_work_process ADD INDEX idx_pwp_process_status_end (process_id, status, end_time)',
  'SELECT 1'
);
PREPARE dashboard_index_stmt FROM @ddl;
EXECUTE dashboard_index_stmt;
DEALLOCATE PREPARE dashboard_index_stmt;

SET @ddl = IF(
  (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = @schema_name AND table_name = 'qms_defect' AND index_name = 'idx_qms_defect_created_order') = 0,
  'ALTER TABLE qms_defect ADD INDEX idx_qms_defect_created_order (create_time, work_order_id)',
  'SELECT 1'
);
PREPARE dashboard_index_stmt FROM @ddl;
EXECUTE dashboard_index_stmt;
DEALLOCATE PREPARE dashboard_index_stmt;
