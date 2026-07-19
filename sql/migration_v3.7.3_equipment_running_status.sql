-- ============================================================================
-- migration_v3.7.3_equipment_running_status.sql
-- 为 base_equipment 增加 running_status 列：0=可运行 1=不可运行(故障/维修中)
-- 历史数据根据活动维修单和进行中保养回填
-- 可重复执行；不覆盖已有非空值
-- ============================================================================

DELIMITER $$

DROP PROCEDURE IF EXISTS v373_add_running_status$$

CREATE PROCEDURE v373_add_running_status()
BEGIN
    DECLARE tbl_exists INT DEFAULT 0;
    DECLARE col_exists INT DEFAULT 0;
    DECLARE is_nullable INT DEFAULT 0;

    -- Step 1: 检查表存在
    SELECT COUNT(*) INTO tbl_exists FROM information_schema.TABLES
    WHERE table_schema = DATABASE() AND table_name = 'base_equipment';
    IF tbl_exists = 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'base_equipment 表不存在';
    END IF;

    -- Step 2: 检查列是否存在
    SELECT COUNT(*) INTO col_exists FROM information_schema.COLUMNS
    WHERE table_schema = DATABASE() AND table_name = 'base_equipment'
      AND column_name = 'running_status';

    IF col_exists = 0 THEN
        -- 首次添加：先允许NULL，再回填，最后设NOT NULL
        ALTER TABLE `base_equipment`
          ADD COLUMN `running_status` CHAR(1) NULL COMMENT '设备运行状态: 0=可运行 1=不可运行(故障/维修中)'
          AFTER `status`;
        SELECT '✅ running_status 列已添加(NULLABLE)，开始回填...' AS result;

        -- 回填1：存在活动维修单(待维修或维修中)的设备 → 不可运行
        UPDATE base_equipment e
        SET e.running_status = '1'
        WHERE EXISTS (
            SELECT 1 FROM eqm_repair_order r
            WHERE r.equipment_id = e.equipment_id
              AND r.status IN ('0', '1')
        ) AND e.running_status IS NULL;

        SELECT CONCAT('活动维修单回填完成，影响行数: ', ROW_COUNT()) AS result;

        -- 回填2：存在进行中保养(status='1')的设备 → 不可运行
        UPDATE base_equipment e
        SET e.running_status = '1'
        WHERE EXISTS (
            SELECT 1 FROM eqm_maintenance m
            WHERE m.equipment_id = e.equipment_id
              AND m.status = '1'
        ) AND e.running_status IS NULL;

        SELECT CONCAT('进行中保养回填完成，影响行数: ', ROW_COUNT()) AS result;

        -- 回填3：剩余设备 → 可运行
        UPDATE base_equipment
        SET running_status = '0'
        WHERE running_status IS NULL;

        SELECT CONCAT('剩余设备回填为0(可运行)，影响行数: ', ROW_COUNT()) AS result;

        -- 设置为NOT NULL
        ALTER TABLE `base_equipment`
          MODIFY COLUMN `running_status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '设备运行状态: 0=可运行 1=不可运行(故障/维修中)';

        SELECT '✅ running_status 列已设为 NOT NULL DEFAULT 0' AS result;
    ELSE
        -- 列已存在：检查是否已有值（可重复执行）
        SELECT COLUMN_IS_NULLABLE INTO is_nullable FROM information_schema.COLUMNS
        WHERE table_schema = DATABASE() AND table_name = 'base_equipment'
          AND column_name = 'running_status';

        SELECT CONCAT('running_status 列已存在，nullable=', is_nullable, '，跳过添加') AS result;

        -- 如果还是nullable，尝试修复
        IF is_nullable > 0 THEN
            UPDATE base_equipment SET running_status = '0' WHERE running_status IS NULL;
            ALTER TABLE `base_equipment`
              MODIFY COLUMN `running_status` CHAR(1) NOT NULL DEFAULT '0' COMMENT '设备运行状态: 0=可运行 1=不可运行(故障/维修中)';
            SELECT '✅ nullable → NOT NULL 已修复' AS result;
        END IF;
    END IF;

    -- Step 3: 验证
    SELECT running_status, COUNT(*) AS cnt FROM base_equipment GROUP BY running_status;

END$$

DELIMITER ;

CALL v373_add_running_status();
DROP PROCEDURE IF EXISTS v373_add_running_status;
