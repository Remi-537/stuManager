-- 第 61 课：学院 / 专业 / 班级逻辑删除后允许复用编码。
-- 执行（mysql CLI，DELIMITER 不能交给普通 JDBC 执行）：
--   mysql --default-character-set=utf8mb4 -u root -p stuwork_manager < src/main/resources/db/lesson61-reuse-soft-deleted-code.sql
-- 先备份目标数据库；不要使用 --force，任何结构异常或活跃重复都应中止。
-- 回滚：先检查三表包含已删除记录的全量编码重复，存在重复则禁止回滚。
-- 无重复后，每张表用一条 ALTER 同时 DROP active 索引/生成列、ADD 原编码唯一键；
-- 校验后再删除 ddl_migration_done 中 lesson61_reuse_soft_deleted_code 标记。
-- 本脚本不改业务行、不改原编码、不重置状态；可重复执行，完成标记不替代结构校验。

DROP PROCEDURE IF EXISTS l61_check_duplicates;
DROP PROCEDURE IF EXISTS l61_reuse_edu_code;
DELIMITER $$
CREATE PROCEDURE l61_check_duplicates(IN tbl VARCHAR(64), IN code_col VARCHAR(64))
BEGIN
    IF NOT ((tbl = 'edu_college' AND code_col = 'college_code')
        OR (tbl = 'edu_major' AND code_col = 'major_code')
        OR (tbl = 'edu_class' AND code_col = 'class_code')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'lesson61：表名或字段不在迁移白名单内';
    END IF;
    -- 始终输出实际重复组（正常为空）；发现重复时停止，不自动删除/改写数据。
    SET @l61_sql = CONCAT('SELECT ''', tbl, ''' AS table_name, `', code_col,
        '` AS code, COUNT(*) AS duplicate_count, GROUP_CONCAT(id ORDER BY id) AS ids FROM `',
        tbl, '` WHERE deleted = 0 GROUP BY `', code_col, '` HAVING COUNT(*) > 1');
    PREPARE l61_stmt FROM @l61_sql;
    EXECUTE l61_stmt;
    DEALLOCATE PREPARE l61_stmt;
    SET @l61_sql = CONCAT('SELECT COUNT(*) INTO @l61_duplicates FROM (SELECT `', code_col,
        '` FROM `', tbl, '` WHERE deleted = 0 GROUP BY `', code_col,
        '` HAVING COUNT(*) > 1) duplicate_codes');
    PREPARE l61_stmt FROM @l61_sql;
    EXECUTE l61_stmt;
    DEALLOCATE PREPARE l61_stmt;
    IF @l61_duplicates > 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'lesson61：存在未删除的重复编码，请处理自检列出的记录后重试';
    END IF;
END$$

CREATE PROCEDURE l61_reuse_edu_code(IN tbl VARCHAR(64), IN code_col VARCHAR(64))
BEGIN
    DECLARE active_col VARCHAR(64);
    DECLARE source_charset VARCHAR(64);
    DECLARE source_collation VARCHAR(64);
    DECLARE source_length BIGINT;
    DECLARE source_type VARCHAR(64);
    DECLARE source_nullable VARCHAR(3);
    DECLARE active_exists INT DEFAULT 0;
    DECLARE active_index_exists INT DEFAULT 0;
    DECLARE drop_keys TEXT;
    DECLARE clauses TEXT DEFAULT '';
    DECLARE failure_text VARCHAR(128);

    IF NOT ((tbl = 'edu_college' AND code_col = 'college_code')
        OR (tbl = 'edu_major' AND code_col = 'major_code')
        OR (tbl = 'edu_class' AND code_col = 'class_code')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'lesson61：表名或字段不在迁移白名单内';
    END IF;
    SET active_col = CONCAT('uk_', code_col, '_active');
    SELECT data_type, character_maximum_length, character_set_name, collation_name, is_nullable
      INTO source_type, source_length, source_charset, source_collation, source_nullable
      FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = code_col;
    IF source_type IS NULL OR source_type <> 'varchar' OR source_length <> 20 OR source_nullable <> 'NO'
       OR NOT EXISTS (SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = tbl
                        AND column_name = 'deleted' AND is_nullable = 'NO') THEN
        SET failure_text = CONCAT('lesson61：源字段定义不符合预期，表：', tbl);
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = failure_text;
    END IF;

    SELECT COUNT(*) INTO active_exists FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = active_col;
    IF active_exists > 0 AND NOT EXISTS (
        SELECT 1 FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = active_col
           AND data_type = 'varchar' AND character_maximum_length = source_length
           AND character_set_name = source_charset AND collation_name = source_collation
           AND extra = 'VIRTUAL GENERATED'
           AND LOWER(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(generation_expression,
               '`', ''), ' ', ''), '(', ''), ')', ''), '\n', ''), ',', '')) = CONCAT('ifdeleted=0', code_col, 'null')
    ) THEN
        SET failure_text = CONCAT('lesson61：生成列定义不兼容，表：', tbl);
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = failure_text;
    END IF;

    SELECT COUNT(*) INTO active_index_exists FROM information_schema.statistics
     WHERE table_schema = DATABASE() AND table_name = tbl AND index_name = active_col;
    IF active_index_exists > 0 AND (active_index_exists <> 1 OR NOT EXISTS (
        SELECT 1 FROM information_schema.statistics
         WHERE table_schema = DATABASE() AND table_name = tbl AND index_name = active_col
           AND non_unique = 0 AND column_name = active_col AND seq_in_index = 1
           AND sub_part IS NULL AND is_visible = 'YES'
    )) THEN
        SET failure_text = CONCAT('lesson61：活跃唯一索引定义不兼容，表：', tbl);
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = failure_text;
    END IF;

    -- 按索引实际组成识别旧单列唯一键，兼容改名；绝不删除其他复合/普通索引。
    SELECT GROUP_CONCAT(CONCAT('DROP INDEX `', REPLACE(index_name, '`', '``'), '`') SEPARATOR ', ')
      INTO drop_keys FROM (
        SELECT index_name FROM information_schema.statistics
         WHERE table_schema = DATABASE() AND table_name = tbl
           AND non_unique = 0 AND index_name <> 'PRIMARY'
         GROUP BY index_name
        HAVING COUNT(*) = 1 AND MAX(column_name) = code_col
    ) old_unique_keys;
    IF drop_keys IS NOT NULL THEN
        SET clauses = drop_keys;
    END IF;
    IF active_exists = 0 THEN
        SET clauses = CONCAT_WS(', ', NULLIF(clauses, ''), CONCAT('ADD COLUMN `', active_col,
            '` VARCHAR(20) CHARACTER SET ', source_charset, ' COLLATE ', source_collation,
            ' GENERATED ALWAYS AS (IF(deleted = 0, `', code_col, '`, NULL)) VIRTUAL'));
    END IF;
    IF active_index_exists = 0 THEN
        SET clauses = CONCAT_WS(', ', NULLIF(clauses, ''), CONCAT('ADD UNIQUE KEY `', active_col,
            '` (`', active_col, '`)'));
    END IF;
    IF clauses <> '' THEN
        -- 同一条原子 ALTER 完成替换；加索引失败时旧约束不会被先行删除。
        SET @l61_sql = CONCAT('ALTER TABLE `', tbl, '` ', clauses);
        PREPARE l61_stmt FROM @l61_sql;
        EXECUTE l61_stmt;
        DEALLOCATE PREPARE l61_stmt;
    END IF;
END$$
DELIMITER ;

-- 三张表先全部做数据自检，再开始逐表 DDL。
CALL l61_check_duplicates('edu_college', 'college_code');
CALL l61_check_duplicates('edu_major', 'major_code');
CALL l61_check_duplicates('edu_class', 'class_code');
CALL l61_reuse_edu_code('edu_college', 'college_code');
CALL l61_reuse_edu_code('edu_major', 'major_code');
CALL l61_reuse_edu_code('edu_class', 'class_code');
-- 重查终态，也验证生成列与索引都存在且语义正确。
CALL l61_reuse_edu_code('edu_college', 'college_code');
CALL l61_reuse_edu_code('edu_major', 'major_code');
CALL l61_reuse_edu_code('edu_class', 'class_code');

CREATE TABLE IF NOT EXISTS ddl_migration_done (
    name VARCHAR(64) NOT NULL,
    done_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='一次性迁移执行标记';
INSERT IGNORE INTO ddl_migration_done (name) VALUES ('lesson61_reuse_soft_deleted_code');

DROP PROCEDURE IF EXISTS l61_check_duplicates;
DROP PROCEDURE IF EXISTS l61_reuse_edu_code;
SELECT table_name, column_name, collation_name, generation_expression
  FROM information_schema.columns
 WHERE table_schema = DATABASE() AND table_name IN ('edu_college', 'edu_major', 'edu_class')
   AND column_name IN ('uk_college_code_active', 'uk_major_code_active', 'uk_class_code_active')
 ORDER BY table_name;
SELECT name, done_time FROM ddl_migration_done WHERE name = 'lesson61_reuse_soft_deleted_code';
