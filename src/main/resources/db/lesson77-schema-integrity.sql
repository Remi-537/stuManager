-- =============================================================================
-- 学工管理系统 · 第 77 课：软删唯一键 + 关键外键（存量库迁移）
-- =============================================================================
-- 背景：逻辑删除表沿用普通唯一键时，已删行仍占编码；同时 67 张业务表没有任何外键，
--       删号/删班/换床等操作会留下孤儿数据。本脚本把唯一键改为「活跃行生成列唯一键」，
--       并为关键关系补 ON DELETE CASCADE / RESTRICT / SET NULL 外键。
--
-- 执行（mysql CLI，DELIMITER 不能交给普通 JDBC 执行）：
--   mysql --default-character-set=utf8mb4 -u root -p stuwork_manager < lesson77-schema-integrity.sql
-- 执行前必须备份；不要使用 --force，任何自检失败都应中止并先清理业务数据。
--
-- 设计要点：
-- 1. 先做全量数据自检（活跃重复 + 孤儿引用），任一失败即中止，不自动改写业务数据；
-- 2. 活跃唯一键 = VIRTUAL 生成列，deleted=1 时值为 NULL，MySQL 唯一索引允许多个 NULL；
-- 3. 同一条 ALTER 内完成「删旧唯一键 + 加生成列 + 加活跃唯一键」，失败时不会只删不建；
-- 4. 外键逐条检查同名/等价约束，重复执行安全；
-- 5. apt_bed 例外：表无 deleted 列，student_id IS NULL 表示空床，
--    唯一索引 uk_apt_bed_student 对多个 NULL 不生效，已等价于「仅约束在床学生」，不新增生成列；
-- 6. 审计/操作人列（publisher_id/reviewer_id/approver_id/executor_id/creator_id/reporter_id 等）
--    以及 parent_id=0 哨兵列（org_unit/org_apply/assess_indicator）刻意不加外键。
--
-- 已知语义变化：party_profile.uk_user_active 仅按 user_id 唯一（与 lesson49/50 一致），
-- 同一登录账号只能有一个活跃党团档案；若自检发现历史数据违反，会先中止并列出重复组。
-- =============================================================================

use stuwork_manager_test;

CREATE TABLE IF NOT EXISTS ddl_migration_done (
    name VARCHAR(64) NOT NULL,
    done_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='一次性迁移执行标记';

DROP PROCEDURE IF EXISTS l77_dup_check;
DROP PROCEDURE IF EXISTS l77_orphan_check;
DROP PROCEDURE IF EXISTS l77_active_key;
DROP PROCEDURE IF EXISTS l77_add_fk;
DROP TEMPORARY TABLE IF EXISTS l77_key_spec;

CREATE TEMPORARY TABLE l77_key_spec (
    tbl VARCHAR(64) NOT NULL,
    key_col VARCHAR(64) NOT NULL,
    old_idx VARCHAR(64) NOT NULL,
    old_cols VARCHAR(255) NOT NULL,
    src_col VARCHAR(64) NOT NULL DEFAULT '',
    kind VARCHAR(10) NOT NULL COMMENT 'CODE/NUM/CONCAT',
    expr VARCHAR(500) NOT NULL,
    group_cols VARCHAR(255) NOT NULL,
    group_where VARCHAR(255) NOT NULL DEFAULT '',
    key_len INT NOT NULL DEFAULT 64,
    comment_text VARCHAR(100) NOT NULL,
    PRIMARY KEY (tbl, key_col)
) ENGINE=InnoDB;

INSERT INTO l77_key_spec (tbl, key_col, old_idx, old_cols, src_col, kind, expr, group_cols, group_where, key_len, comment_text) VALUES
('act_signup', 'uk_activity_student_active', 'uk_activity_student', 'activity_id,student_id', '', 'CONCAT', 'IF(`deleted` = 0, CONCAT(`activity_id`, ''-'', `student_id`), NULL)', 'activity_id, student_id', '', 64, '活跃报名唯一键（软删不占位）'),
('apt_building', 'uk_building_code_active', 'uk_apt_building_code', 'building_code', 'building_code', 'CODE', 'IF(`deleted` = 0, `building_code`, NULL)', 'building_code', '', 0, '活跃楼栋编码唯一键（软删不占位）'),
('apt_room', 'uk_apt_room_active', 'uk_apt_room', 'building_id,room_no', '', 'CONCAT', 'IF(`deleted` = 0, CONCAT(`building_id`, '':'', `room_no`), NULL)', 'building_id, room_no', '', 100, '活跃房间唯一键（软删不占位）'),
('assess_indicator', 'uk_code_active', 'uk_code', 'code', 'code', 'CODE', 'IF(`deleted` = 0, `code`, NULL)', 'code', '', 0, '活跃指标编码唯一键（软删不占位）'),
('assess_result', 'uk_scheme_student_active', 'uk_scheme_student', 'scheme_id,student_id', '', 'CONCAT', 'IF(`deleted` = 0, CONCAT(`scheme_id`, ''-'', `student_id`), NULL)', 'scheme_id, student_id', '', 64, '活跃测评结果唯一键（软删不占位）'),
('award_application', 'uk_item_student_active', 'uk_item_student', 'item_id,student_id', '', 'CONCAT', 'IF(`deleted` = 0, CONCAT(`item_id`, ''-'', `student_id`), NULL)', 'item_id, student_id', '', 64, '活跃报名唯一键（软删后可重申）'),
('crisis_incident', 'uk_incident_no_active', 'uk_incident_no', 'incident_no', 'incident_no', 'CODE', 'IF(`deleted` = 0, `incident_no`, NULL)', 'incident_no', '', 0, '活跃事件编号唯一键（软删不占位）'),
('edu_class', 'uk_class_code_active', 'uk_class_code', 'class_code', 'class_code', 'CODE', 'IF(`deleted` = 0, `class_code`, NULL)', 'class_code', '', 0, '活跃班级编码唯一键（软删不占位）'),
('edu_college', 'uk_college_code_active', 'uk_college_code', 'college_code', 'college_code', 'CODE', 'IF(`deleted` = 0, `college_code`, NULL)', 'college_code', '', 0, '活跃学院编码唯一键（软删不占位）'),
('edu_major', 'uk_major_code_active', 'uk_major_code', 'major_code', 'major_code', 'CODE', 'IF(`deleted` = 0, `major_code`, NULL)', 'major_code', '', 0, '活跃专业编码唯一键（软删不占位）'),
('media_platform', 'uk_name_active', 'uk_name', 'name', 'name', 'CODE', 'IF(`deleted` = 0, `name`, NULL)', 'name', '', 0, '活跃平台名称唯一键（软删不占位）'),
('org_member', 'uk_unit_student_active', 'uk_unit_student', 'unit_id,student_id', '', 'CONCAT', 'IF(`deleted` = 0, CONCAT(`unit_id`, ''-'', `student_id`), NULL)', 'unit_id, student_id', '', 64, '活跃成员唯一键（软删不占位）'),
('org_unit', 'uk_unit_code_active', 'uk_unit_code', 'unit_code', 'unit_code', 'CODE', 'IF(`deleted` = 0, `unit_code`, NULL)', 'unit_code', '', 0, '活跃组织编号唯一键（软删不占位）'),
('party_profile', 'uk_student_active', 'uk_student_type', 'student_id,profile_type', '', 'CONCAT', 'IF(`deleted` = 0 AND `student_id` IS NOT NULL, CONCAT(`student_id`, ''-'', `profile_type`), NULL)', 'student_id, profile_type', 'student_id IS NOT NULL', 64, '活跃学生档案唯一键（软删不占位）'),
('party_profile', 'uk_user_active', 'uk_user_type', 'user_id,profile_type', 'user_id', 'NUM', 'IF(`deleted` = 0, `user_id`, NULL)', 'user_id', 'user_id IS NOT NULL', 0, '活跃账号唯一键（软删不占位）'),
('stu_student', 'uk_user_id_active', 'uk_user_id', 'user_id', 'user_id', 'NUM', 'IF(`deleted` = 0, `user_id`, NULL)', 'user_id', '', 0, '活跃学生账号唯一键（软删不占位）'),
('sys_role', 'uk_role_code_active', 'uk_role_code', 'role_code', 'role_code', 'CODE', 'IF(`deleted` = 0, `role_code`, NULL)', 'role_code', '', 0, '活跃角色编码唯一键（软删不占位）'),
('sys_user', 'uk_username_active', 'uk_username', 'username', 'username', 'CODE', 'IF(`deleted` = 0, `username`, NULL)', 'username', '', 0, '活跃登录账号唯一键（软删不占位）'),
('sys_user', 'uk_user_no_active', 'uk_user_no', 'user_no', 'user_no', 'CODE', 'IF(`deleted` = 0, `user_no`, NULL)', 'user_no', 'user_no IS NOT NULL', 0, '活跃学号工号唯一键（软删不占位）');

DELIMITER $$

-- 活跃重复自检：只查 deleted=0；NULL 不参与唯一性（与 MySQL 唯一索引语义一致）
CREATE PROCEDURE l77_dup_check(IN p_tbl VARCHAR(64), IN p_cols VARCHAR(255), IN p_where VARCHAR(255))
BEGIN
    DECLARE v_msg VARCHAR(128);
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                    WHERE table_schema = DATABASE() AND table_name = p_tbl AND column_name = 'deleted') THEN
        SET v_msg = CONCAT('lesson77：表 ', p_tbl, ' 缺少 deleted 列');
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
    END IF;
    SET @l77_sql = CONCAT('SELECT COUNT(*) INTO @l77_dup FROM (SELECT 1 FROM `', p_tbl,
        '` WHERE deleted = 0', IF(p_where = '', '', CONCAT(' AND ', p_where)),
        ' GROUP BY ', p_cols, ' HAVING COUNT(*) > 1) d');
    PREPARE l77_stmt FROM @l77_sql;
    EXECUTE l77_stmt;
    DEALLOCATE PREPARE l77_stmt;
    IF @l77_dup > 0 THEN
        SET @l77_sql = CONCAT('SELECT ', p_cols, ', COUNT(*) AS duplicate_rows FROM `', p_tbl,
            '` WHERE deleted = 0', IF(p_where = '', '', CONCAT(' AND ', p_where)),
            ' GROUP BY ', p_cols, ' HAVING COUNT(*) > 1 LIMIT 50');
        PREPARE l77_stmt FROM @l77_sql;
        EXECUTE l77_stmt;
        DEALLOCATE PREPARE l77_stmt;
        SET v_msg = CONCAT('lesson77：', p_tbl, ' 存在 ', @l77_dup, ' 组活跃重复数据，请先清理');
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
    END IF;
END$$

-- 孤儿引用自检：子列非 NULL 但父记录不存在
CREATE PROCEDURE l77_orphan_check(IN p_child VARCHAR(64), IN p_child_col VARCHAR(64),
                                  IN p_parent VARCHAR(64), IN p_parent_col VARCHAR(64))
BEGIN
    DECLARE v_msg VARCHAR(128);
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                    WHERE table_schema = DATABASE() AND table_name = p_child AND column_name = p_child_col)
       OR NOT EXISTS (SELECT 1 FROM information_schema.columns
                    WHERE table_schema = DATABASE() AND table_name = p_parent AND column_name = p_parent_col) THEN
        SET v_msg = CONCAT('lesson77：外键列不存在 ', p_child, '.', p_child_col, ' -> ', p_parent, '.', p_parent_col);
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
    END IF;
    SET @l77_sql = CONCAT('SELECT COUNT(*) INTO @l77_orphans FROM `', p_child,
        '` c LEFT JOIN `', p_parent, '` p ON c.`', p_child_col, '` = p.`', p_parent_col,
        '` WHERE c.`', p_child_col, '` IS NOT NULL AND p.`', p_parent_col, '` IS NULL');
    PREPARE l77_stmt FROM @l77_sql;
    EXECUTE l77_stmt;
    DEALLOCATE PREPARE l77_stmt;
    IF @l77_orphans > 0 THEN
        SET v_msg = CONCAT('lesson77：', p_child, '.', p_child_col, ' 存在 ', @l77_orphans,
            ' 条孤儿引用（无对应 ', p_parent, '.', p_parent_col, '），请先清理');
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
    END IF;
END$$

-- 活跃唯一键迁移：校验列/旧键 -> 原子 ALTER -> 终态复核
CREATE PROCEDURE l77_active_key(IN p_tbl VARCHAR(64), IN p_key VARCHAR(64))
BEGIN
    DECLARE v_old_idx VARCHAR(64);
    DECLARE v_old_cols VARCHAR(255);
    DECLARE v_src_col VARCHAR(64);
    DECLARE v_kind VARCHAR(10);
    DECLARE v_expr VARCHAR(500);
    DECLARE v_key_len INT DEFAULT 64;
    DECLARE v_comment VARCHAR(100);
    DECLARE v_src_type VARCHAR(64);
    DECLARE v_src_charset VARCHAR(64);
    DECLARE v_src_collation VARCHAR(64);
    DECLARE v_col_def VARCHAR(1000);
    DECLARE v_expected VARCHAR(1000);
    DECLARE v_actual VARCHAR(1000);
    DECLARE v_extra VARCHAR(64);
    DECLARE v_col_rows INT DEFAULT 0;
    DECLARE v_idx_rows INT DEFAULT 0;
    DECLARE v_old_rows INT DEFAULT 0;
    DECLARE v_drop_keys VARCHAR(1000);
    DECLARE v_clauses VARCHAR(2000) DEFAULT '';
    DECLARE v_msg VARCHAR(128);

    SELECT old_idx, old_cols, src_col, kind, expr, key_len, comment_text
      INTO v_old_idx, v_old_cols, v_src_col, v_kind, v_expr, v_key_len, v_comment
      FROM l77_key_spec WHERE tbl = p_tbl AND key_col = p_key;
    IF v_old_idx IS NULL THEN
        SET v_msg = CONCAT('lesson77：未登记的迁移键 ', p_tbl, '.', p_key);
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                    WHERE table_schema = DATABASE() AND table_name = p_tbl AND column_name = 'deleted') THEN
        SET v_msg = CONCAT('lesson77：表 ', p_tbl, ' 缺少 deleted 列');
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
    END IF;

    IF v_kind = 'CODE' THEN
        SELECT column_type, character_set_name, collation_name
          INTO v_src_type, v_src_charset, v_src_collation
          FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = p_tbl AND column_name = v_src_col;
        IF v_src_type IS NULL OR v_src_type NOT LIKE 'varchar%' THEN
            SET v_msg = CONCAT('lesson77：源列定义不符合预期 ', p_tbl, '.', v_src_col);
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
        END IF;
        SET v_col_def = CONCAT('`', p_key, '` ', v_src_type, ' CHARACTER SET ', v_src_charset,
            ' COLLATE ', v_src_collation, ' GENERATED ALWAYS AS (', v_expr, ') VIRTUAL COMMENT ', QUOTE(v_comment));
    ELSEIF v_kind = 'NUM' THEN
        SELECT column_type INTO v_src_type
          FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = p_tbl AND column_name = v_src_col;
        IF v_src_type IS NULL OR v_src_type NOT LIKE 'bigint%' THEN
            SET v_msg = CONCAT('lesson77：源列定义不符合预期 ', p_tbl, '.', v_src_col);
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
        END IF;
        SET v_col_def = CONCAT('`', p_key, '` ', v_src_type,
            ' GENERATED ALWAYS AS (', v_expr, ') VIRTUAL COMMENT ', QUOTE(v_comment));
    ELSE
        SET v_col_def = CONCAT('`', p_key, '` VARCHAR(', v_key_len,
            ') CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci GENERATED ALWAYS AS (', v_expr,
            ') VIRTUAL COMMENT ', QUOTE(v_comment));
    END IF;

    SELECT COUNT(*) INTO v_col_rows FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = p_tbl AND column_name = p_key;
    IF v_col_rows > 0 THEN
        SELECT extra,
               LOWER(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(generation_expression, '_utf8mb4', ''), '_utf8mb3', ''), '_utf8', ''), CHAR(39), ''), CHAR(92), ''), '`', ''), ' ', ''), '(', ''), ')', ''), '\n', ''), ',', ''))
          INTO v_extra, v_actual
          FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = p_tbl AND column_name = p_key;
        SET v_expected = LOWER(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(v_expr, '_utf8mb4', ''), '_utf8mb3', ''), '_utf8', ''), CHAR(39), ''), CHAR(92), ''), '`', ''), ' ', ''), '(', ''), ')', ''), '\n', ''), ',', ''));
        IF v_extra NOT LIKE '%VIRTUAL GENERATED%' OR v_actual <> v_expected THEN
            SET v_msg = CONCAT('lesson77：生成列定义不兼容 ', p_tbl, '.', p_key);
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
        END IF;
    END IF;

    SELECT COUNT(*) INTO v_idx_rows FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = p_tbl AND index_name = p_key;
    IF v_idx_rows > 0 AND (v_idx_rows <> 1 OR NOT EXISTS (
        SELECT 1 FROM information_schema.statistics
         WHERE table_schema = DATABASE() AND table_name = p_tbl AND index_name = p_key
           AND non_unique = 0 AND column_name = p_key AND seq_in_index = 1 AND sub_part IS NULL)) THEN
        SET v_msg = CONCAT('lesson77：活跃唯一索引定义不兼容 ', p_tbl, '.', p_key);
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
    END IF;

    SELECT COUNT(*) INTO v_old_rows FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = p_tbl AND index_name = v_old_idx;
    IF v_old_rows > 0 THEN
        SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index) INTO v_actual
          FROM information_schema.statistics
         WHERE table_schema = DATABASE() AND table_name = p_tbl AND index_name = v_old_idx AND non_unique = 0;
        IF v_actual IS NULL OR v_actual <> v_old_cols THEN
            SET v_msg = CONCAT('lesson77：旧唯一键定义不符合预期 ', p_tbl, '.', v_old_idx);
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
        END IF;
    END IF;

    -- 按实际组成识别旧唯一键（兼容改名），只删与旧键完全同列的 UNIQUE INDEX
    SELECT GROUP_CONCAT(CONCAT('DROP INDEX `', REPLACE(index_name, '`', '``'), '`') SEPARATOR ', ')
      INTO v_drop_keys
      FROM (
        SELECT index_name
          FROM information_schema.statistics
         WHERE table_schema = DATABASE() AND table_name = p_tbl
           AND non_unique = 0 AND index_name <> 'PRIMARY' AND index_name <> p_key
           AND sub_part IS NULL
         GROUP BY index_name
        HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index) = v_old_cols
      ) old_keys;
    IF v_drop_keys IS NOT NULL AND v_drop_keys <> '' THEN SET v_clauses = v_drop_keys; END IF;
    IF v_col_rows = 0 THEN
        SET v_clauses = CONCAT_WS(', ', NULLIF(v_clauses, ''), CONCAT('ADD COLUMN ', v_col_def));
    END IF;
    IF v_idx_rows = 0 THEN
        SET v_clauses = CONCAT_WS(', ', NULLIF(v_clauses, ''), CONCAT('ADD UNIQUE KEY `', p_key, '` (`', p_key, '`)'));
    END IF;
    IF v_clauses <> '' THEN
        SET @l77_sql = CONCAT('ALTER TABLE `', p_tbl, '` ', v_clauses);
        PREPARE l77_stmt FROM @l77_sql;
        EXECUTE l77_stmt;
        DEALLOCATE PREPARE l77_stmt;
    END IF;

    SELECT COUNT(*) INTO v_col_rows FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = p_tbl AND column_name = p_key;
    SELECT COUNT(*) INTO v_idx_rows FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = p_tbl AND index_name = p_key;
    SELECT COUNT(*) INTO v_old_rows FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = p_tbl AND index_name = v_old_idx;
    IF v_col_rows = 0 OR v_idx_rows <> 1 OR v_old_rows > 0 THEN
        SET v_msg = CONCAT('lesson77：迁移后校验失败 ', p_tbl, '.', p_key);
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
    END IF;
END$$

-- 外键补齐：校验列类型/可空性 -> 同名或等价约束去重 -> ALTER ADD CONSTRAINT
CREATE PROCEDURE l77_add_fk(IN p_child VARCHAR(64), IN p_child_col VARCHAR(64),
                            IN p_parent VARCHAR(64), IN p_parent_col VARCHAR(64), IN p_rule VARCHAR(20))
BEGIN
    DECLARE v_name VARCHAR(64);
    DECLARE v_child_type VARCHAR(64);
    DECLARE v_parent_type VARCHAR(64);
    DECLARE v_nullable VARCHAR(3);
    DECLARE v_same INT DEFAULT 0;
    DECLARE v_equiv INT DEFAULT 0;
    DECLARE v_rule VARCHAR(20);
    DECLARE v_ref_table VARCHAR(64);
    DECLARE v_ref_col VARCHAR(64);
    DECLARE v_msg VARCHAR(128);

    SET v_name = CONCAT('fk_', p_child, '_', p_child_col);
    SELECT column_type, is_nullable INTO v_child_type, v_nullable
      FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = p_child AND column_name = p_child_col;
    SELECT column_type INTO v_parent_type
      FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = p_parent AND column_name = p_parent_col;
    IF v_child_type IS NULL OR v_parent_type IS NULL THEN
        SET v_msg = CONCAT('lesson77：外键列不存在 ', p_child, '.', p_child_col, ' -> ', p_parent, '.', p_parent_col);
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
    END IF;
    IF v_child_type <> v_parent_type THEN
        SET v_msg = CONCAT('lesson77：外键列类型不一致 ', p_child, '.', p_child_col, ' -> ', p_parent, '.', p_parent_col);
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
    END IF;
    IF p_rule = 'SET NULL' AND v_nullable <> 'YES' THEN
        SET v_msg = CONCAT('lesson77：SET NULL 外键要求子列可空 ', p_child, '.', p_child_col);
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
    END IF;

    SELECT COUNT(*) INTO v_same FROM information_schema.referential_constraints
     WHERE constraint_schema = DATABASE() AND constraint_name = v_name;
    IF v_same > 0 THEN
        SELECT delete_rule, referenced_table_name INTO v_rule, v_ref_table
          FROM information_schema.referential_constraints
         WHERE constraint_schema = DATABASE() AND constraint_name = v_name;
        SELECT referenced_column_name INTO v_ref_col
          FROM information_schema.key_column_usage
         WHERE constraint_schema = DATABASE() AND table_name = p_child
           AND constraint_name = v_name AND column_name = p_child_col LIMIT 1;
        IF v_rule <> p_rule OR v_ref_table <> p_parent OR v_ref_col <> p_parent_col THEN
            SET v_msg = CONCAT('lesson77：同名外键定义不一致 ', v_name);
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_msg;
        END IF;
    ELSE
        SELECT COUNT(*) INTO v_equiv
          FROM information_schema.key_column_usage k
          JOIN information_schema.referential_constraints r
            ON r.constraint_schema = k.constraint_schema
           AND r.constraint_name = k.constraint_name
           AND r.table_name = k.table_name
         WHERE k.table_schema = DATABASE() AND k.table_name = p_child
           AND k.column_name = p_child_col
           AND k.referenced_table_name = p_parent
           AND k.referenced_column_name = p_parent_col
           AND r.delete_rule = p_rule
           AND (SELECT COUNT(*) FROM information_schema.key_column_usage k2
                 WHERE k2.constraint_schema = k.constraint_schema
                   AND k2.constraint_name = k.constraint_name
                   AND k2.table_name = k.table_name) = 1;
        IF v_equiv = 0 THEN
            SET @l77_sql = CONCAT('ALTER TABLE `', p_child, '` ADD CONSTRAINT `', v_name,
                '` FOREIGN KEY (`', p_child_col, '`) REFERENCES `', p_parent, '` (`', p_parent_col,
                '`) ON DELETE ', p_rule);
            PREPARE l77_stmt FROM @l77_sql;
            EXECUTE l77_stmt;
            DEALLOCATE PREPARE l77_stmt;
        END IF;
    END IF;
END$$

DELIMITER ;

-- ===== ① 全量自检：活跃唯一键重复 =====
CALL l77_dup_check('act_signup', 'activity_id, student_id', '');
CALL l77_dup_check('apt_building', 'building_code', '');
CALL l77_dup_check('apt_room', 'building_id, room_no', '');
CALL l77_dup_check('assess_indicator', 'code', '');
CALL l77_dup_check('assess_result', 'scheme_id, student_id', '');
CALL l77_dup_check('award_application', 'item_id, student_id', '');
CALL l77_dup_check('crisis_incident', 'incident_no', '');
CALL l77_dup_check('edu_class', 'class_code', '');
CALL l77_dup_check('edu_college', 'college_code', '');
CALL l77_dup_check('edu_major', 'major_code', '');
CALL l77_dup_check('media_platform', 'name', '');
CALL l77_dup_check('org_member', 'unit_id, student_id', '');
CALL l77_dup_check('org_unit', 'unit_code', '');
CALL l77_dup_check('party_profile', 'student_id, profile_type', 'student_id IS NOT NULL');
CALL l77_dup_check('party_profile', 'user_id', 'user_id IS NOT NULL');
CALL l77_dup_check('stu_student', 'user_id', '');
CALL l77_dup_check('sys_role', 'role_code', '');
CALL l77_dup_check('sys_user', 'username', '');
CALL l77_dup_check('sys_user', 'user_no', 'user_no IS NOT NULL');

-- ===== ② 全量自检：外键孤儿引用 =====
CALL l77_orphan_check('sys_user_role', 'user_id', 'sys_user', 'id');
CALL l77_orphan_check('sys_user_role', 'role_id', 'sys_role', 'id');
CALL l77_orphan_check('sys_role_menu', 'role_id', 'sys_role', 'id');
CALL l77_orphan_check('sys_role_menu', 'menu_id', 'sys_menu', 'id');
CALL l77_orphan_check('sys_user', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('edu_major', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('edu_class', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('edu_class', 'major_id', 'edu_major', 'id');
CALL l77_orphan_check('edu_class', 'counselor_id', 'sys_user', 'id');
CALL l77_orphan_check('stu_student', 'user_id', 'sys_user', 'id');
CALL l77_orphan_check('stu_student', 'class_id', 'edu_class', 'id');
CALL l77_orphan_check('apt_room', 'building_id', 'apt_building', 'id');
CALL l77_orphan_check('apt_bed', 'room_id', 'apt_room', 'id');
CALL l77_orphan_check('apt_bed', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('act_activity', 'org_unit_id', 'org_unit', 'id');
CALL l77_orphan_check('act_activity', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('act_checkin_token', 'activity_id', 'act_activity', 'id');
CALL l77_orphan_check('act_pu_role', 'activity_id', 'act_activity', 'id');
CALL l77_orphan_check('act_activity_pu_role', 'activity_id', 'act_activity', 'id');
CALL l77_orphan_check('act_activity_pu_role', 'pu_role_id', 'act_pu_role', 'id');
CALL l77_orphan_check('act_signup', 'activity_id', 'act_activity', 'id');
CALL l77_orphan_check('act_signup', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('act_signup', 'pu_role_id', 'act_pu_role', 'id');
CALL l77_orphan_check('act_pu_ledger', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('act_pu_ledger', 'pu_role_id', 'act_pu_role', 'id');
CALL l77_orphan_check('aid_application', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('aid_application', 'fund_item_id', 'aid_fund_item', 'id');
CALL l77_orphan_check('aid_difficulty_apply', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('aid_fund_item', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('award_application', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('award_application', 'item_id', 'award_item', 'id');
CALL l77_orphan_check('award_review', 'application_id', 'award_application', 'id');
CALL l77_orphan_check('award_item', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('leave_apply', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('leave_approve', 'apply_id', 'leave_apply', 'id');
CALL l77_orphan_check('disc_case', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('disc_decision', 'case_id', 'disc_case', 'id');
CALL l77_orphan_check('disc_decision', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('disc_appeal', 'decision_id', 'disc_decision', 'id');
CALL l77_orphan_check('disc_appeal', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('disc_remove', 'decision_id', 'disc_decision', 'id');
CALL l77_orphan_check('disc_remove', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('crisis_incident', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('crisis_incident', 'class_id', 'edu_class', 'id');
CALL l77_orphan_check('crisis_incident', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('crisis_action', 'incident_id', 'crisis_incident', 'id');
CALL l77_orphan_check('crisis_summary', 'incident_id', 'crisis_incident', 'id');
CALL l77_orphan_check('crisis_incident_attachment', 'incident_id', 'crisis_incident', 'id');
CALL l77_orphan_check('keyed_student', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('keyed_record', 'keyed_id', 'keyed_student', 'id');
CALL l77_orphan_check('keyed_case_attachment', 'keyed_id', 'keyed_student', 'id');
CALL l77_orphan_check('employment_info', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('employment_info', 'class_id', 'edu_class', 'id');
CALL l77_orphan_check('employment_info', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('enlist_record', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('enlist_record', 'class_id', 'edu_class', 'id');
CALL l77_orphan_check('enlist_record', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('enlist_attachment', 'enlist_id', 'enlist_record', 'id');
CALL l77_orphan_check('keyed_student', 'class_id', 'edu_class', 'id');
CALL l77_orphan_check('keyed_student', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('org_unit', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('org_member', 'unit_id', 'org_unit', 'id');
CALL l77_orphan_check('org_member', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('org_member_apply', 'unit_id', 'org_unit', 'id');
CALL l77_orphan_check('org_member_apply', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('org_apply', 'target_unit_id', 'org_unit', 'id');
CALL l77_orphan_check('org_apply', 'applicant_student_id', 'stu_student', 'id');
CALL l77_orphan_check('org_apply', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('media_article', 'platform_id', 'media_platform', 'id');
CALL l77_orphan_check('media_article', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('sys_message', 'user_id', 'sys_user', 'id');
CALL l77_orphan_check('sys_notice', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('sys_notice_attachment', 'notice_id', 'sys_notice', 'id');
CALL l77_orphan_check('assess_scheme', 'college_id', 'edu_college', 'id');
CALL l77_orphan_check('assess_record', 'scheme_id', 'assess_scheme', 'id');
CALL l77_orphan_check('assess_record', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('assess_record', 'indicator_id', 'assess_indicator', 'id');
CALL l77_orphan_check('assess_result', 'scheme_id', 'assess_scheme', 'id');
CALL l77_orphan_check('assess_result', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('assess_scheme_dimension', 'scheme_id', 'assess_scheme', 'id');
CALL l77_orphan_check('assess_scheme_indicator', 'scheme_id', 'assess_scheme', 'id');
CALL l77_orphan_check('assess_scheme_indicator', 'indicator_id', 'assess_indicator', 'id');
CALL l77_orphan_check('assess_result_dimension', 'scheme_id', 'assess_scheme', 'id');
CALL l77_orphan_check('assess_result_dimension', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('assess_result_pu_detail', 'scheme_id', 'assess_scheme', 'id');
CALL l77_orphan_check('assess_result_pu_detail', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('party_profile', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('party_profile', 'user_id', 'sys_user', 'id');
CALL l77_orphan_check('party_process', 'student_id', 'stu_student', 'id');
CALL l77_orphan_check('party_dev_material', 'step_id', 'party_dev_step', 'id');
CALL l77_orphan_check('party_dev_material', 'profile_id', 'party_profile', 'id');
CALL l77_orphan_check('stu_profile_change', 'student_id', 'stu_student', 'id');

-- ===== ③ 活跃唯一键迁移（删旧键 + 生成列 + 唯一索引，一条 ALTER 原子完成） =====
CALL l77_active_key('act_signup', 'uk_activity_student_active');
CALL l77_active_key('apt_building', 'uk_building_code_active');
CALL l77_active_key('apt_room', 'uk_apt_room_active');
CALL l77_active_key('assess_indicator', 'uk_code_active');
CALL l77_active_key('assess_result', 'uk_scheme_student_active');
CALL l77_active_key('award_application', 'uk_item_student_active');
CALL l77_active_key('crisis_incident', 'uk_incident_no_active');
CALL l77_active_key('edu_class', 'uk_class_code_active');
CALL l77_active_key('edu_college', 'uk_college_code_active');
CALL l77_active_key('edu_major', 'uk_major_code_active');
CALL l77_active_key('media_platform', 'uk_name_active');
CALL l77_active_key('org_member', 'uk_unit_student_active');
CALL l77_active_key('org_unit', 'uk_unit_code_active');
CALL l77_active_key('party_profile', 'uk_student_active');
CALL l77_active_key('party_profile', 'uk_user_active');
CALL l77_active_key('stu_student', 'uk_user_id_active');
CALL l77_active_key('sys_role', 'uk_role_code_active');
CALL l77_active_key('sys_user', 'uk_username_active');
CALL l77_active_key('sys_user', 'uk_user_no_active');

-- ===== ④ 关键外键补齐 =====
CALL l77_add_fk('sys_user_role', 'user_id', 'sys_user', 'id', 'CASCADE');
CALL l77_add_fk('sys_user_role', 'role_id', 'sys_role', 'id', 'CASCADE');
CALL l77_add_fk('sys_role_menu', 'role_id', 'sys_role', 'id', 'CASCADE');
CALL l77_add_fk('sys_role_menu', 'menu_id', 'sys_menu', 'id', 'CASCADE');
CALL l77_add_fk('sys_user', 'college_id', 'edu_college', 'id', 'SET NULL');
CALL l77_add_fk('edu_major', 'college_id', 'edu_college', 'id', 'RESTRICT');
CALL l77_add_fk('edu_class', 'college_id', 'edu_college', 'id', 'RESTRICT');
CALL l77_add_fk('edu_class', 'major_id', 'edu_major', 'id', 'RESTRICT');
CALL l77_add_fk('edu_class', 'counselor_id', 'sys_user', 'id', 'SET NULL');
CALL l77_add_fk('stu_student', 'user_id', 'sys_user', 'id', 'RESTRICT');
CALL l77_add_fk('stu_student', 'class_id', 'edu_class', 'id', 'SET NULL');
CALL l77_add_fk('apt_room', 'building_id', 'apt_building', 'id', 'RESTRICT');
CALL l77_add_fk('apt_bed', 'room_id', 'apt_room', 'id', 'RESTRICT');
CALL l77_add_fk('apt_bed', 'student_id', 'stu_student', 'id', 'SET NULL');
CALL l77_add_fk('act_activity', 'org_unit_id', 'org_unit', 'id', 'SET NULL');
CALL l77_add_fk('act_activity', 'college_id', 'edu_college', 'id', 'RESTRICT');
CALL l77_add_fk('act_checkin_token', 'activity_id', 'act_activity', 'id', 'CASCADE');
CALL l77_add_fk('act_pu_role', 'activity_id', 'act_activity', 'id', 'CASCADE');
CALL l77_add_fk('act_activity_pu_role', 'activity_id', 'act_activity', 'id', 'CASCADE');
CALL l77_add_fk('act_activity_pu_role', 'pu_role_id', 'act_pu_role', 'id', 'CASCADE');
CALL l77_add_fk('act_signup', 'activity_id', 'act_activity', 'id', 'CASCADE');
CALL l77_add_fk('act_signup', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('act_signup', 'pu_role_id', 'act_pu_role', 'id', 'SET NULL');
CALL l77_add_fk('act_pu_ledger', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('act_pu_ledger', 'pu_role_id', 'act_pu_role', 'id', 'SET NULL');
CALL l77_add_fk('aid_application', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('aid_application', 'fund_item_id', 'aid_fund_item', 'id', 'RESTRICT');
CALL l77_add_fk('aid_difficulty_apply', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('aid_fund_item', 'college_id', 'edu_college', 'id', 'RESTRICT');
CALL l77_add_fk('award_application', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('award_application', 'item_id', 'award_item', 'id', 'RESTRICT');
CALL l77_add_fk('award_review', 'application_id', 'award_application', 'id', 'CASCADE');
CALL l77_add_fk('award_item', 'college_id', 'edu_college', 'id', 'RESTRICT');
CALL l77_add_fk('leave_apply', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('leave_approve', 'apply_id', 'leave_apply', 'id', 'CASCADE');
CALL l77_add_fk('disc_case', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('disc_decision', 'case_id', 'disc_case', 'id', 'CASCADE');
CALL l77_add_fk('disc_decision', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('disc_appeal', 'decision_id', 'disc_decision', 'id', 'CASCADE');
CALL l77_add_fk('disc_appeal', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('disc_remove', 'decision_id', 'disc_decision', 'id', 'CASCADE');
CALL l77_add_fk('disc_remove', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('crisis_incident', 'student_id', 'stu_student', 'id', 'SET NULL');
CALL l77_add_fk('crisis_incident', 'class_id', 'edu_class', 'id', 'RESTRICT');
CALL l77_add_fk('crisis_incident', 'college_id', 'edu_college', 'id', 'RESTRICT');
CALL l77_add_fk('crisis_action', 'incident_id', 'crisis_incident', 'id', 'CASCADE');
CALL l77_add_fk('crisis_summary', 'incident_id', 'crisis_incident', 'id', 'CASCADE');
CALL l77_add_fk('crisis_incident_attachment', 'incident_id', 'crisis_incident', 'id', 'CASCADE');
CALL l77_add_fk('keyed_student', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('keyed_record', 'keyed_id', 'keyed_student', 'id', 'CASCADE');
CALL l77_add_fk('keyed_case_attachment', 'keyed_id', 'keyed_student', 'id', 'CASCADE');
CALL l77_add_fk('employment_info', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('employment_info', 'class_id', 'edu_class', 'id', 'SET NULL');
CALL l77_add_fk('employment_info', 'college_id', 'edu_college', 'id', 'SET NULL');
CALL l77_add_fk('enlist_record', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('enlist_record', 'class_id', 'edu_class', 'id', 'SET NULL');
CALL l77_add_fk('enlist_record', 'college_id', 'edu_college', 'id', 'SET NULL');
CALL l77_add_fk('enlist_attachment', 'enlist_id', 'enlist_record', 'id', 'CASCADE');
CALL l77_add_fk('keyed_student', 'class_id', 'edu_class', 'id', 'SET NULL');
CALL l77_add_fk('keyed_student', 'college_id', 'edu_college', 'id', 'SET NULL');
CALL l77_add_fk('org_unit', 'college_id', 'edu_college', 'id', 'RESTRICT');
CALL l77_add_fk('org_member', 'unit_id', 'org_unit', 'id', 'CASCADE');
CALL l77_add_fk('org_member', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('org_member_apply', 'unit_id', 'org_unit', 'id', 'CASCADE');
CALL l77_add_fk('org_member_apply', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('org_apply', 'target_unit_id', 'org_unit', 'id', 'SET NULL');
CALL l77_add_fk('org_apply', 'applicant_student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('org_apply', 'college_id', 'edu_college', 'id', 'RESTRICT');
CALL l77_add_fk('media_article', 'platform_id', 'media_platform', 'id', 'RESTRICT');
CALL l77_add_fk('media_article', 'college_id', 'edu_college', 'id', 'RESTRICT');
CALL l77_add_fk('sys_message', 'user_id', 'sys_user', 'id', 'CASCADE');
CALL l77_add_fk('sys_notice', 'college_id', 'edu_college', 'id', 'RESTRICT');
CALL l77_add_fk('sys_notice_attachment', 'notice_id', 'sys_notice', 'id', 'CASCADE');
CALL l77_add_fk('assess_scheme', 'college_id', 'edu_college', 'id', 'RESTRICT');
CALL l77_add_fk('assess_record', 'scheme_id', 'assess_scheme', 'id', 'CASCADE');
CALL l77_add_fk('assess_record', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('assess_record', 'indicator_id', 'assess_indicator', 'id', 'RESTRICT');
CALL l77_add_fk('assess_result', 'scheme_id', 'assess_scheme', 'id', 'CASCADE');
CALL l77_add_fk('assess_result', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('assess_scheme_dimension', 'scheme_id', 'assess_scheme', 'id', 'CASCADE');
CALL l77_add_fk('assess_scheme_indicator', 'scheme_id', 'assess_scheme', 'id', 'CASCADE');
CALL l77_add_fk('assess_scheme_indicator', 'indicator_id', 'assess_indicator', 'id', 'RESTRICT');
CALL l77_add_fk('assess_result_dimension', 'scheme_id', 'assess_scheme', 'id', 'CASCADE');
CALL l77_add_fk('assess_result_dimension', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('assess_result_pu_detail', 'scheme_id', 'assess_scheme', 'id', 'CASCADE');
CALL l77_add_fk('assess_result_pu_detail', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('party_profile', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('party_profile', 'user_id', 'sys_user', 'id', 'RESTRICT');
CALL l77_add_fk('party_process', 'student_id', 'stu_student', 'id', 'RESTRICT');
CALL l77_add_fk('party_dev_material', 'step_id', 'party_dev_step', 'id', 'RESTRICT');
CALL l77_add_fk('party_dev_material', 'profile_id', 'party_profile', 'id', 'CASCADE');
CALL l77_add_fk('stu_profile_change', 'student_id', 'stu_student', 'id', 'RESTRICT');

INSERT IGNORE INTO ddl_migration_done (name) VALUES ('lesson77_schema_integrity');

DROP PROCEDURE IF EXISTS l77_dup_check;
DROP PROCEDURE IF EXISTS l77_orphan_check;
DROP PROCEDURE IF EXISTS l77_active_key;
DROP PROCEDURE IF EXISTS l77_add_fk;
DROP TEMPORARY TABLE IF EXISTS l77_key_spec;

-- 终态展示：活跃唯一键、外键数量、迁移标记
SELECT table_name, index_name, column_name FROM information_schema.statistics
 WHERE table_schema = DATABASE() AND index_name IN (
   'uk_activity_student_active', 'uk_building_code_active', 'uk_apt_room_active', 'uk_code_active',
   'uk_scheme_student_active', 'uk_item_student_active', 'uk_incident_no_active', 'uk_class_code_active',
   'uk_college_code_active', 'uk_major_code_active', 'uk_name_active', 'uk_unit_student_active',
   'uk_unit_code_active', 'uk_student_active', 'uk_user_active', 'uk_user_id_active',
   'uk_role_code_active', 'uk_username_active', 'uk_user_no_active')
 ORDER BY table_name, index_name;
SELECT COUNT(*) AS foreign_key_count
  FROM information_schema.referential_constraints WHERE constraint_schema = DATABASE();
SELECT name, done_time FROM ddl_migration_done WHERE name = 'lesson77_schema_integrity';
