-- 学生处 28 列学籍表：补齐独立字段 + 同步存量党员政治面貌。
-- 执行前备份，连接时显式选择目标库；本脚本不包含 USE，不会擅自切库。
-- 幂等，可重复执行。先执行本迁移再发布应用，否则新查询会缺列。
SET NAMES utf8mb4;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'stu_student' AND column_name = 'school_student_id') = 0,
    'ALTER TABLE stu_student ADD COLUMN school_student_id VARCHAR(100) DEFAULT NULL COMMENT ''学校学号ID（外部标识，非系统主键）''',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'stu_student' AND column_name = 'candidate_source') = 0,
    'ALTER TABLE stu_student ADD COLUMN candidate_source VARCHAR(100) DEFAULT NULL COMMENT ''考生来源''',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF(
    (SELECT COUNT(*) FROM information_schema.columns
     WHERE table_schema = DATABASE() AND table_name = 'stu_student' AND column_name = 'exam_type') = 0,
    'ALTER TABLE stu_student ADD COLUMN exam_type VARCHAR(100) DEFAULT NULL COMMENT ''考试类型''',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 与当前“活跃阶段优先；无活跃阶段=正式党员”的身份推导保持一致。
-- 阶段4仍是接收审批中，只有当前阶段5才是预备党员；不改变早期群众/团员。
UPDATE stu_student s
JOIN (
    SELECT p.student_id,
           COALESCE(MAX(CASE WHEN f.stage_status = 0 OR (f.stage_status = 1 AND f.complete_date IS NULL) THEN f.stage END), 6) AS effective_stage
    FROM party_profile p
    LEFT JOIN party_process f ON f.student_id = p.student_id
    WHERE p.deleted = 0 AND p.profile_type = 1 AND p.student_id IS NOT NULL
    GROUP BY p.student_id
) flow ON flow.student_id = s.id
SET s.political_status = CASE
    WHEN s.political_status = '中共党员' OR flow.effective_stage >= 6 THEN '中共党员'
    ELSE '中共党员（预备党员）' END
WHERE s.deleted = 0 AND flow.effective_stage >= 5;

UPDATE stu_student SET political_status = '中共党员（预备党员）'
WHERE political_status IN ('中共预备党员', '预备党员', '中共党员(预备党员)');

UPDATE stu_student SET political_status = '中共党员' WHERE political_status = '正式党员';
