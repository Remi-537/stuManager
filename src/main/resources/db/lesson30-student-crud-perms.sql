-- 第 30 课：学生管理操作按钮可见性（整改：学生以上身份可增删改查）
-- ============================================================
-- 用户口径：
--   ① 学生以上的身份（辅导员/书记/院长）在学生管理中可查看学生信息；
--   ② 操作按钮可以显示——因为数据范围已限制为"本院/本班"，越权由 Service 复核兜底。
-- 现状：admin/dean 已有 33~36；counselor 有 33,34,35（缺删除）；secretary 只有 33。
-- 本次：secretary 补 34(新增)/35(修改)/36(删除)；counselor 补 36(删除)。
-- ============================================================

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0
  AND (
       (r.role_code = 'secretary' AND m.id IN (34, 35, 36))
    OR (r.role_code = 'counselor' AND m.id IN (36))
  );

-- 校验
SELECT r.role_code, GROUP_CONCAT(m.id ORDER BY m.id) student_menus
FROM sys_role r JOIN sys_role_menu rm ON rm.role_id = r.id JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 33 AND 36
GROUP BY r.role_code;
