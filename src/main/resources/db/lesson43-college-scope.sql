-- ============================================================
-- 第 43 课：院级收口 · 数据层（"全校级"四张表补学院归属）
-- 背景：业务权限第 29/36 课已收口到院级（dean=secretary=最高），但这四张表**没有学院字段**，
--       实质还是"全校级功能"：奖项全校共享、活动全校共享、综测方案全校共享、资助项目全校共享。
--       本课把它们的**数据范围**也收到院级：加 college_id + 回填 + 索引；
--       Service 层（同课代码改动）按"发布人学院"写入、查询按 applyScope 过滤本院。
-- 幂等：MySQL 8 的 ADD COLUMN 没有 IF NOT EXISTS → 临时存储过程查 information_schema 后动态执行
--       （同 lesson36 索引段的做法）。DELIMITER 是 mysql 客户端指令 → 必须 CLI 执行。
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课乱码教训）。
-- ============================================================

DROP PROCEDURE IF EXISTS add_col_if_absent;
DELIMITER $$
CREATE PROCEDURE add_col_if_absent(IN tbl VARCHAR(64), IN col VARCHAR(64), IN def TEXT)
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = col) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD COLUMN `', col, '` ', def);
        PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
END$$
DELIMITER ;

-- ① 奖项：全校发布 → 本院发布（存量都是计算机学院演示场景，回填 1）
CALL add_col_if_absent('award_item', 'college_id',
    'BIGINT NOT NULL DEFAULT 1 COMMENT ''主办学院（第 43 课：奖项院级化，发布人学院，dean/书记恒本院）''');

-- ② 活动：全校池 → 本院池（按发布者回填学院；发布者查不到学院的（admin 等）落 1）
CALL add_col_if_absent('act_activity', 'college_id',
    'BIGINT NOT NULL DEFAULT 1 COMMENT ''主办学院（第 43 课：活动院级化，取发布者学院；学生只见本院）''');

-- ③ 综测方案：全校模板 → 本院方案（指标树仍是全校"标准库"，方案本身归属学院）
CALL add_col_if_absent('assess_scheme', 'college_id',
    'BIGINT NOT NULL DEFAULT 1 COMMENT ''归属学院（第 43 课：综测方案院级化，维护/可见范围=本院）''');

-- ④ 资助项目：全校池 → 本院项目
CALL add_col_if_absent('aid_fund_item', 'college_id',
    'BIGINT NOT NULL DEFAULT 1 COMMENT ''主办学院（第 43 课：资助项目院级化，书记/院长恒本院）''');

-- 索引：四张表的范围过滤都按 college_id（列表页每请求必走）
DROP PROCEDURE IF EXISTS add_key_if_absent43;
DELIMITER $$
CREATE PROCEDURE add_key_if_absent43(IN tbl VARCHAR(64), IN idx VARCHAR(64), IN cols VARCHAR(255))
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.statistics
         WHERE table_schema = DATABASE() AND table_name = tbl AND index_name = idx) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD KEY `', idx, '` (', cols, ')');
        PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
    END IF;
END$$
DELIMITER ;
CALL add_key_if_absent43('award_item',     'idx_college', 'college_id');
CALL add_key_if_absent43('act_activity',   'idx_college', 'college_id');
CALL add_key_if_absent43('assess_scheme',  'idx_college', 'college_id');
CALL add_key_if_absent43('aid_fund_item',  'idx_college', 'college_id');
DROP PROCEDURE add_key_if_absent43;

-- 回填（幂等）：活动按发布者学院；发布者没有学院的（admin）保持默认 1
UPDATE act_activity a
JOIN sys_user u ON u.id = a.publisher_id AND u.college_id IS NOT NULL
SET a.college_id = u.college_id
WHERE a.college_id = 1;

DROP PROCEDURE IF EXISTS add_col_if_absent;

-- ⑥ 迁移期"全校池"遗留的跨院脏数据一次性清理（第 43 课）
--    旧机制下外院学生可以报名他院活动 / 给他院方案打分；院级化后这些行会让
--    学生"取消报名 404 退不掉"、"结果页看不到自己打分"等怪象——按新口径清掉。
--    活动报名：学生学院 ≠ 活动主办学院 → 置已取消(2)并补取消时间（保留行做痕迹）
UPDATE act_signup s
JOIN stu_student st ON st.id = s.student_id
JOIN edu_class ec ON ec.id = st.class_id
JOIN act_activity a ON a.id = s.activity_id
SET s.status = 2, s.cancel_time = NOW()
WHERE s.deleted = 0 AND s.status <> 2 AND ec.college_id <> a.college_id;

--    综测打分：学生学院 ≠ 方案归属学院 → 软删（打分行为在新口径下不合法）
DELETE r FROM assess_record r
JOIN assess_scheme sc ON sc.id = r.scheme_id
JOIN stu_student st ON st.id = r.student_id
LEFT JOIN edu_class ec ON ec.id = st.class_id
WHERE ec.college_id IS NULL OR ec.college_id <> sc.college_id;

-- ⑦ 自检：四张表 college_id 列存在 + 行数分布
SELECT 'award_item' AS tbl, COUNT(*) AS rows_total, MIN(college_id) AS min_col, MAX(college_id) AS max_col FROM award_item
UNION ALL SELECT 'act_activity', COUNT(*), MIN(college_id), MAX(college_id) FROM act_activity
UNION ALL SELECT 'assess_scheme', COUNT(*), MIN(college_id), MAX(college_id) FROM assess_scheme
UNION ALL SELECT 'aid_fund_item', COUNT(*), MIN(college_id), MAX(college_id) FROM aid_fund_item;
