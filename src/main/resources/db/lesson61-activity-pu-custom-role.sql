-- ===========================================================================
-- 第 61 课：参与身份名称与分值支持自定义
--
-- act_pu_role 增加 activity_id：
--   NULL     = 全局模板（管理员维护，多个活动可复用）
--   非 NULL  = 某活动专属身份（发布者改名/新增时自动派生，不影响其他活动）
--
-- 兼容旧数据：存量档位全部是全局模板，列默认 NULL，无需回填。
-- 可重复执行（列/索引已存在则跳过）。
-- ===========================================================================

DROP PROCEDURE IF EXISTS add_col_if_absent61;
DELIMITER $$
CREATE PROCEDURE add_col_if_absent61(IN tbl VARCHAR(64), IN col VARCHAR(64), IN def TEXT)
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = col) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD COLUMN `', col, '` ', def);
        PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
END$$
DELIMITER ;

CALL add_col_if_absent61('act_pu_role', 'activity_id',
    'BIGINT DEFAULT NULL COMMENT ''归属活动：NULL=全局模板；非空=该活动自定义身份'' AFTER id');

DROP PROCEDURE IF EXISTS add_idx_if_absent61;
DELIMITER $$
CREATE PROCEDURE add_idx_if_absent61(IN tbl VARCHAR(64), IN idx VARCHAR(64), IN cols TEXT)
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND table_name = tbl AND index_name = idx) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD INDEX `', idx, '` (', cols, ')');
        PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
END$$
DELIMITER ;

CALL add_idx_if_absent61('act_pu_role', 'idx_pu_role_activity', '`activity_id`');

DROP PROCEDURE IF EXISTS add_col_if_absent61;
DROP PROCEDURE IF EXISTS add_idx_if_absent61;
