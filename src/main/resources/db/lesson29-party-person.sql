-- 第 29 课：党团档案支持教师（整改 17/18）
-- ============================================================
-- 现状：party_profile.student_id NOT NULL UNIQUE —— 只能存学生档案。
-- 整改：
--   ① student_id 允许 NULL（教师档案没有学生档案）；
--   ② 新增 person_type（1教师 2学生，默认 2）区分师生；
--   ③ 新增 user_id（教师/学生对应的登录账号），并对教师档案建唯一键（MySQL 唯一键允许多个 NULL）。
-- ============================================================

ALTER TABLE party_profile
    MODIFY COLUMN student_id BIGINT NULL COMMENT '学生档案ID（→stu_student.id；教师档案为 NULL）',
    ADD COLUMN person_type TINYINT NOT NULL DEFAULT 2 COMMENT '人员类型：1教师 2学生' AFTER student_id,
    ADD COLUMN user_id BIGINT NULL COMMENT '登录账号ID（→sys_user.id；教师档案必填）' AFTER person_type,
    ADD UNIQUE KEY uk_user (user_id);

-- 存量数据：均为学生档案
UPDATE party_profile SET person_type = 2 WHERE person_type IS NULL;

DESCRIBE party_profile;
