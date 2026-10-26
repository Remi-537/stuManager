-- 第 66 课：活动所属学年（发布时选择，默认当前学年；决定活动 PU 的学年归属）
-- ============================================================
-- 【为什么】PU 流水已按学年落库，但学年过去取"签到发生日"；新增活动学年后，
--   同一场活动产生的 PU 统一归属活动学年，跨年签到不再把分数记到别的学年。
-- 【口径】activity.academic_year 文本形如 2026-2027（9/1 ~ 次年 8/31）。
--   历史流水**不重算**（审计定格），仅新建流水走活动学年；旧活动回填一次。
-- 【幂等】加列/加索引均先查 information_schema；回填只补空值。
-- ============================================================

-- ---------------------------------------------------------------------------
-- 1. 加列（可空；新数据由应用层保证非空，旧数据回填）
-- ---------------------------------------------------------------------------
use stuwork_manager_test;

DROP PROCEDURE IF EXISTS add_col_if_absent66;
DELIMITER $$
CREATE PROCEDURE add_col_if_absent66(IN tbl VARCHAR(64), IN col VARCHAR(64), IN def TEXT)
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = col) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD COLUMN `', col, '` ', def);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL add_col_if_absent66('act_activity', 'academic_year',
    'VARCHAR(20) DEFAULT NULL COMMENT ''所属学年（如 2026-2027；决定本活动 PU 的学年归属）'' AFTER `publisher_id`');

-- ---------------------------------------------------------------------------
-- 2. 回填旧活动：按开始时间套 9/1 口径
-- ---------------------------------------------------------------------------
UPDATE act_activity
SET academic_year = CONCAT(
        YEAR(start_time) - IF(MONTH(start_time) >= 9, 0, 1),
        '-',
        YEAR(start_time) - IF(MONTH(start_time) >= 9, 0, 1) + 1)
WHERE academic_year IS NULL OR academic_year = '';

-- ---------------------------------------------------------------------------
-- 3. 索引：按学年筛选活动列表
-- ---------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS add_idx_if_absent66;
DELIMITER $$
CREATE PROCEDURE add_idx_if_absent66(IN tbl VARCHAR(64), IN idx VARCHAR(64), IN cols TEXT)
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND table_name = tbl AND index_name = idx) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD INDEX `', idx, '` (', cols, ')');
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL add_idx_if_absent66('act_activity', 'idx_academic_year', '`academic_year`, `status`');

DROP PROCEDURE IF EXISTS add_col_if_absent66;
DROP PROCEDURE IF EXISTS add_idx_if_absent66;
