-- 第 36 课：索引与冗余索引整改（性能审查 P1-5 / P1-9 的落地）
-- ============================================================
-- 为什么需要：性能审查发现 6 个"每次请求都会走"的查询列没有索引（数据量上百就会全表扫描/filesort），
--            另有 5 个索引是冗余或完全用不到的（纯写放大）。
--
-- 【知识点：MySQL 8 没有 CREATE INDEX IF NOT EXISTS】
--   ADD COLUMN / ADD KEY 重复执行都会报 1060/1061。想让 DDL 脚本可重放，标准做法是：
--   先查 information_schema.statistics 判断索引在不在，再用 PREPARE/EXECUTE 拼动态 SQL。
--   这里把这套逻辑封成一个临时存储过程，脚本末尾再 DROP 掉（不留在库里）。
--   ⚠️ DELIMITER 是 mysql **客户端**指令（不是 SQL），所以本脚本必须用 mysql CLI 执行：
--      mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < lesson36-index-fix.sql
-- ============================================================

DROP PROCEDURE IF EXISTS add_key_if_absent;
DROP PROCEDURE IF EXISTS drop_key_if_exists;

DELIMITER $$

CREATE PROCEDURE add_key_if_absent(IN tbl VARCHAR(64), IN idx VARCHAR(64), IN cols VARCHAR(255))
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.statistics
         WHERE table_schema = DATABASE() AND table_name = tbl AND index_name = idx) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD KEY `', idx, '` (', cols, ')');
        PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
END$$

CREATE PROCEDURE drop_key_if_exists(IN tbl VARCHAR(64), IN idx VARCHAR(64))
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.statistics
         WHERE table_schema = DATABASE() AND table_name = tbl AND index_name = idx) > 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` DROP KEY `', idx, '`');
        PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
END$$

DELIMITER ;

-- ---------------------------------------------------------------------------
-- ① 补索引：都落在"每次请求都会执行"的路径上
-- ---------------------------------------------------------------------------
-- 辅导员"本班"数据范围的来源：EduClassMapper.findClassIdsByCounselorId
--   WHERE counselor_id = ? AND deleted = 0 —— 每个辅导员的每个列表请求都要跑一次
CALL add_key_if_absent('edu_class', 'idx_counselor', 'counselor_id');

-- 综测结果分页排名：ORDER BY total_score DESC（AssessResultMapper.findByQuery）
--   没有覆盖索引就每次 filesort；(scheme_id, total_score) 复合索引可同时服务过滤与排序
CALL add_key_if_absent('assess_result', 'idx_scheme_score', 'scheme_id, total_score');

-- 活动列表：ORDER BY start_time DESC（ActActivityMapper.findByQuery / findBySignupStudent）
--   现有 idx_status_start(status, start_time) 的最左列是 status，不传 status 时用不上
CALL add_key_if_absent('act_activity', 'idx_start_time', 'start_time');

-- 用户列表按身份/状态过滤（SysUserMapper），sys_user 会随学生数一起增长
CALL add_key_if_absent('sys_user', 'idx_user_type', 'user_type');
CALL add_key_if_absent('sys_user', 'idx_status', 'status');

-- 危机事件：按类型过滤（统计分组）+ 按发生时间倒序分页
CALL add_key_if_absent('crisis_incident', 'idx_incident_type', 'incident_type');
CALL add_key_if_absent('crisis_incident', 'idx_occur_time', 'occur_time');

-- 资助项目：现有 idx_year_type(academic_year, fund_type) 的最左列是 academic_year，
--   但所有查询只按 fund_type 过滤 → 那个索引对现有查询完全用不上，这里补一个以 fund_type 打头的
CALL add_key_if_absent('aid_fund_item', 'idx_fund_type', 'fund_type');

-- ---------------------------------------------------------------------------
-- ② 删冗余/无用索引（纯写放大，删除零风险）
-- ---------------------------------------------------------------------------
-- 最左前缀已被唯一键覆盖：uk_scheme_student(scheme_id, student_id) 已含 scheme_id
CALL drop_key_if_exists('assess_result', 'idx_scheme');
-- uk_scheme_indicator(scheme_id, indicator_id) 已含 scheme_id
CALL drop_key_if_exists('assess_scheme_indicator', 'idx_scheme');
-- uk_item_student(item_id, student_id) 已含 item_id
CALL drop_key_if_exists('award_result', 'idx_item');
-- sys_oper_log 的唯一读取查询只有 LIKE 过滤 + ORDER BY id DESC，这两个索引永远不会被用到
CALL drop_key_if_exists('sys_oper_log', 'idx_create_time');
CALL drop_key_if_exists('sys_oper_log', 'idx_user');

-- 上面 idx_year_type 已被 idx_fund_type 取代（academic_year 无任何查询过滤），一并删掉
CALL drop_key_if_exists('aid_fund_item', 'idx_year_type');

DROP PROCEDURE IF EXISTS add_key_if_absent;
DROP PROCEDURE IF EXISTS drop_key_if_exists;

-- ---------------------------------------------------------------------------
-- ③ 校验：应看到新增的 8 个索引，且冗余的 6 个已消失
-- ---------------------------------------------------------------------------
SELECT table_name, index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
FROM information_schema.statistics
WHERE table_schema = DATABASE()
  AND (
        (table_name = 'edu_class'        AND index_name = 'idx_counselor')
     OR (table_name = 'assess_result'    AND index_name IN ('idx_scheme_score', 'idx_scheme'))
     OR (table_name = 'act_activity'     AND index_name = 'idx_start_time')
     OR (table_name = 'sys_user'         AND index_name IN ('idx_user_type', 'idx_status'))
     OR (table_name = 'crisis_incident'  AND index_name IN ('idx_incident_type', 'idx_occur_time'))
     OR (table_name = 'aid_fund_item'    AND index_name IN ('idx_fund_type', 'idx_year_type'))
     OR (table_name = 'assess_scheme_indicator' AND index_name = 'idx_scheme')
     OR (table_name = 'award_result'     AND index_name = 'idx_item')
     OR (table_name = 'sys_oper_log'     AND index_name IN ('idx_create_time', 'idx_user'))
  )
GROUP BY table_name, index_name
ORDER BY table_name, index_name;
