-- ============================================================================
-- migration_v3.8_route_code_version_unique.sql
-- 将 base_route 唯一约束从 route_code 单列 → (route_code, version) 联合唯一
-- 允许同一编码存在多个版本（如 ASM-001 V1.0 / ASM-001 V2.0）
-- 可重复执行
-- ============================================================================

DELIMITER $$

DROP PROCEDURE IF EXISTS v38_fix_route_unique$$

CREATE PROCEDURE v38_fix_route_unique()
    label_proc: BEGIN
    DECLARE old_idx INT DEFAULT 0;
    DECLARE new_idx INT DEFAULT 0;

    -- 检查旧索引是否存在
    SELECT COUNT(*) INTO old_idx
    FROM information_schema.STATISTICS
    WHERE table_schema = DATABASE()
      AND table_name = 'base_route'
      AND index_name = 'uk_base_route_route_code';

    -- 检查新索引是否已存在
    SELECT COUNT(*) INTO new_idx
    FROM information_schema.STATISTICS
    WHERE table_schema = DATABASE()
      AND table_name = 'base_route'
      AND index_name = 'uk_route_code_version';

    -- 新索引已存在 → 跳过
    IF new_idx > 0 THEN
        SELECT '✅ uk_route_code_version 已存在，跳过' AS result;
        -- 顺便清理旧索引
        IF old_idx > 0 THEN
            ALTER TABLE `base_route` DROP INDEX `uk_base_route_route_code`;
            SELECT '🧹 旧索引 uk_base_route_route_code 已删除' AS result;
        END IF;
        LEAVE label_proc;
    END IF;

    -- 删除旧索引
    IF old_idx > 0 THEN
        ALTER TABLE `base_route` DROP INDEX `uk_base_route_route_code`;
        SELECT '🧹 旧索引 uk_base_route_route_code 已删除' AS result;
    END IF;

    -- 预检：新约束下是否存在重复数据
    IF EXISTS (
        SELECT 1 FROM base_route
        GROUP BY route_code, version
        HAVING COUNT(*) > 1
    ) THEN
        SELECT '⚠️ 以下 (route_code, version) 存在重复，请人工处理：' AS error;
        SELECT route_code, version, COUNT(*) AS cnt,
               GROUP_CONCAT(route_id ORDER BY route_id) AS ids
        FROM base_route
        GROUP BY route_code, version
        HAVING COUNT(*) > 1;
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'base_route 存在重复 (route_code, version)，已在上方输出。';
    END IF;

    -- 创建新联合唯一索引
    ALTER TABLE `base_route` ADD UNIQUE INDEX `uk_route_code_version` (`route_code`, `version`);
    SELECT '✅ uk_route_code_version (route_code, version) 联合唯一索引创建成功' AS result;

END$$

DELIMITER ;

CALL v38_fix_route_unique();
DROP PROCEDURE IF EXISTS v38_fix_route_unique;
