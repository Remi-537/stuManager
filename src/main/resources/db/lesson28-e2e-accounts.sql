-- 第 28 课：端到端自动化测试账号种子（E2E 专用）
-- ============================================================
-- 【目的】Playwright 要按"角色"逐一遍历功能，需要六个角色的可用账号。
-- 库里有 admin / dean / zhangsan / lisi，缺 secretary / counselor / student_admin。
-- 【密码技巧】BCrypt 每次加盐结果不同，无法用 SQL 直接生成；
-- 直接复制 admin 的 password 列（同为 123456 的 BCrypt 密文）即可——同一明文可复用任一历史密文。
-- 【幂等】sys_user.username 有唯一键 uk_username，用 INSERT IGNORE 可重复执行。
-- ============================================================

-- 书记（本院处置线）
INSERT IGNORE INTO sys_user (username, password, real_name, status, user_type, college_id, phone, create_time)
SELECT 'secretary', password, '测试书记', 0, 1, 1, '13800000001', NOW()
FROM sys_user WHERE username = 'admin';

-- 辅导员（本班数据范围，下面把班级 1 挂到该账号）
INSERT IGNORE INTO sys_user (username, password, real_name, status, user_type, college_id, phone, create_time)
SELECT 'counselor', password, '测试辅导员', 0, 1, 1, '13800000002', NOW()
FROM sys_user WHERE username = 'admin';

-- 学生管理员（协助录入角色）
INSERT IGNORE INTO sys_user (username, password, real_name, status, user_type, college_id, phone, create_time)
SELECT 'stuadmin', password, '测试学生管理员', 0, 1, 1, '13800000003', NOW()
FROM sys_user WHERE username = 'admin';

-- 角色绑定（覆盖式：先删后插，保证脚本可重放）
DELETE ur FROM sys_user_role ur
JOIN sys_user u ON u.id = ur.user_id
WHERE u.username IN ('secretary', 'counselor', 'stuadmin');

INSERT IGNORE INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM sys_user u, sys_role r
WHERE (u.username = 'secretary' AND r.role_code = 'secretary')
   OR (u.username = 'counselor' AND r.role_code = 'counselor')
   OR (u.username = 'stuadmin'  AND r.role_code = 'student_admin');

-- 辅导员带班：班级 1（计算机学院 软件工程1班）
UPDATE edu_class SET counselor_id = (SELECT id FROM sys_user WHERE username = 'counselor')
WHERE id = 1;

-- 校验
SELECT u.id, u.username, u.real_name, u.user_type, u.college_id, GROUP_CONCAT(r.role_code) roles
FROM sys_user u
LEFT JOIN sys_user_role ur ON ur.user_id = u.id
LEFT JOIN sys_role r ON r.id = ur.role_id
WHERE u.username IN ('admin', 'dean', 'secretary', 'counselor', 'stuadmin', 'zhangsan', 'lisi')
GROUP BY u.id, u.username, u.real_name, u.user_type, u.college_id
ORDER BY u.id;
