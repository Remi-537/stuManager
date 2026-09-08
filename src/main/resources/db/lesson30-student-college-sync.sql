-- 第 30 课：存量学生账号归属学院回填（整改 3）
-- ============================================================
-- 现象：辅导员通过 Excel 导入/手工建档的学生，在"用户管理"里归属学院为空
--   （学生管理能看到学院，是因为列表是 stu_student→edu_class 五表 JOIN 出来的，
--    而 sys_user.college_id 从来没写过）。
-- 修法：① 代码侧建档/转班时同步（StuStudentServiceImpl）；
--       ② 本脚本把存量数据一次性回填。
-- ============================================================

UPDATE sys_user u
JOIN stu_student s ON s.user_id = u.id
JOIN edu_class c ON c.id = s.class_id
SET u.college_id = c.college_id
WHERE u.college_id IS NULL
  AND s.deleted = 0
  AND c.deleted = 0;

-- 校验：学生账号中归属学院仍为空的条数（应为 0）
SELECT COUNT(*) AS student_users_without_college
FROM sys_user u
JOIN stu_student s ON s.user_id = u.id
WHERE u.college_id IS NULL AND s.deleted = 0;
