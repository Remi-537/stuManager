-- ============================================================
-- 第 50 课：代码审查整改 · 数据层补丁（工单 C / H / M / L）
-- ============================================================
-- 幂等：所有 DDL 均走 information_schema 守卫，可反复执行。
-- 必须用 mysql CLI 执行（DELIMITER 是客户端指令）：
--   mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < lesson50-review-fixes.sql
-- ============================================================

-- ---------- ① 通用守卫过程 ----------
DROP PROCEDURE IF EXISTS add_uk_if_absent;
DELIMITER $$
CREATE PROCEDURE add_uk_if_absent(IN tbl VARCHAR(64), IN idx VARCHAR(64), IN cols VARCHAR(255))
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND table_name = tbl AND index_name = idx) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD UNIQUE KEY `', idx, '` (', cols, ')');
        PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
END$$

CREATE PROCEDURE add_active_uk_if_absent(IN tbl VARCHAR(64), IN col VARCHAR(64), IN expr TEXT, IN idx VARCHAR(64))
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = col) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD COLUMN `', col, '` VARCHAR(64) GENERATED ALWAYS AS (', expr, ') VIRTUAL, ADD UNIQUE KEY `', idx, '` (`', col, '`)');
        PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
END$$
DELIMITER ;

-- ---------- ② H-05：资助申请「同一学生同一项目·活跃行唯一」 ----------
-- 先自检重复行；如有重复，请先人工清理（脚本不自动删业务数据）：
--   SELECT student_id, fund_item_id, COUNT(*) FROM aid_application WHERE deleted = 0
--    GROUP BY student_id, fund_item_id HAVING COUNT(*) > 1;
CALL add_active_uk_if_absent('aid_application', 'uk_student_fund_active',
     'IF(deleted = 0, CONCAT(student_id, ''-'', fund_item_id), NULL)', 'uk_student_fund_active');

-- ---------- ③ M-05：申诉 / 解除申请「一决定一条」 ----------
-- 先自检重复行：
--   SELECT decision_id, COUNT(*) c FROM disc_appeal GROUP BY decision_id HAVING c > 1;
--   SELECT decision_id, COUNT(*) c FROM disc_remove  GROUP BY decision_id HAVING c > 1;
CALL add_uk_if_absent('disc_appeal', 'uk_decision', 'decision_id');
CALL add_uk_if_absent('disc_remove', 'uk_decision', 'decision_id');

-- ---------- ④ F2/M-09：党团档案「活跃行唯一」（与 lesson49 同款，供已建库补跑） ----------
DROP PROCEDURE IF EXISTS l50_profile_active_uk;
DELIMITER $$
CREATE PROCEDURE l50_profile_active_uk()
BEGIN
    -- 【整改 F2/M-09】旧复合唯一键不含 deleted：软删档案后查询过滤 deleted=0 查不到，
    -- 但唯一键仍占位 → 重新申请必然撞键 400，列表里又看不到档案、无法定位 → 学生永久死锁。
    -- 改为「活跃行唯一」：生成列仅在 deleted=0 时有值，deleted=1 的行生成 NULL（NULL 不参与唯一约束）。
    IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
               AND table_name = 'party_profile' AND index_name = 'uk_student') THEN
        ALTER TABLE party_profile DROP INDEX uk_student;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
               AND table_name = 'party_profile' AND index_name = 'uk_student_type') THEN
        ALTER TABLE party_profile DROP INDEX uk_student_type;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
               AND table_name = 'party_profile' AND index_name = 'uk_user') THEN
        ALTER TABLE party_profile DROP INDEX uk_user;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
               AND table_name = 'party_profile' AND index_name = 'uk_user_type') THEN
        ALTER TABLE party_profile DROP INDEX uk_user_type;
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE()
        AND table_name = 'party_profile' AND column_name = 'uk_student_active') = 0 THEN
        ALTER TABLE party_profile
            ADD COLUMN uk_student_active VARCHAR(64) GENERATED ALWAYS AS
                (IF(deleted = 0 AND student_id IS NOT NULL, CONCAT(student_id, '-', profile_type), NULL)) VIRTUAL,
            ADD UNIQUE KEY uk_student_active (uk_student_active);
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE()
        AND table_name = 'party_profile' AND column_name = 'uk_user_active') = 0 THEN
        ALTER TABLE party_profile
            ADD COLUMN uk_user_active BIGINT GENERATED ALWAYS AS (IF(deleted = 0, user_id, NULL)) VIRTUAL,
            ADD UNIQUE KEY uk_user_active (uk_user_active);
    END IF;
END$$
DELIMITER ;
CALL l50_profile_active_uk();
DROP PROCEDURE IF EXISTS l50_profile_active_uk;

-- ---------- ⑤ L-02：清理悬空权限点 party:league:list（菜单 118 复用既有 party:profile:list） ----------
UPDATE sys_menu SET perms = 'party:profile:list' WHERE id = 118 AND perms = 'party:league:list';

-- ---------- ⑥ L-03：清理陈旧权限点 media:info:*（lesson48 已 DROP media_info 表，权限点却残留） ----------
DELETE rm FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id WHERE m.perms LIKE 'media:info:%';
DELETE FROM sys_menu WHERE perms LIKE 'media:info:%';

DROP PROCEDURE IF EXISTS add_uk_if_absent;
DROP PROCEDURE IF EXISTS add_active_uk_if_absent;

-- ---------- ⑦ 迁移标记（表已由 lesson49 建好；这里 IF NOT EXISTS 兜底） ----------
CREATE TABLE IF NOT EXISTS ddl_migration_done (
    name      VARCHAR(64) NOT NULL,
    done_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '一次性迁移执行标记';
INSERT IGNORE INTO ddl_migration_done (name) VALUES ('lesson50_review_fixes');

-- ---------- ⑧ 自检 ----------
SELECT 'aid_application 活跃重复(期望0)' AS 指标, COUNT(*) AS 值 FROM (
    SELECT student_id, fund_item_id FROM aid_application WHERE deleted = 0
    GROUP BY student_id, fund_item_id HAVING COUNT(*) > 1) x
UNION ALL SELECT 'party_profile 活跃重复(期望0)', COUNT(*) FROM (
    SELECT student_id, profile_type FROM party_profile WHERE deleted = 0 AND student_id IS NOT NULL
    GROUP BY student_id, profile_type HAVING COUNT(*) > 1) y
UNION ALL SELECT '悬空权限点 media:info:* (期望0)', COUNT(*) FROM sys_menu WHERE perms LIKE 'media:info:%'
UNION ALL SELECT 'lesson50 标记(期望1)', COUNT(*) FROM ddl_migration_done WHERE name = 'lesson50_review_fixes';
