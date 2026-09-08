-- 第 29 课：学生管理员 = 学生（先完全等同，后续再单独扩展"活动管理"）
-- ============================================================
-- 用户口径：学生管理员本质仍是学生 → 先与学生完全相同的权限与界面；
-- 后续新增"活动"模块时，再单独授予学生管理员活动管理权限（见 docs/03 后续计划）。
-- 做法：把 student 角色的全部菜单复制给 student_admin（幂等）。
-- ============================================================

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT sa.id, rm.menu_id
FROM sys_role sa
JOIN sys_role st ON st.role_code = 'student'
JOIN sys_role_menu rm ON rm.role_id = st.id
WHERE sa.role_code = 'student_admin' AND sa.deleted = 0;

-- 校验：两角色菜单应完全一致
SELECT r.role_code, GROUP_CONCAT(rm.menu_id ORDER BY rm.menu_id) menus
FROM sys_role r JOIN sys_role_menu rm ON rm.role_id = r.id
WHERE r.role_code IN ('student', 'student_admin')
GROUP BY r.role_code;
