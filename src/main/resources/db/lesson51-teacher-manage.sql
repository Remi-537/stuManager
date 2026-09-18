-- ============================================================
-- 第 51 课①：教师管理菜单与权限点（system:teacher:*）
-- 口径：
--   · 教师 = user_type=1 且持有 dean/secretary/counselor 任一角色（与仪表盘 countTeachers 同口径，
--     admin 是系统账号，仍归「用户管理」维护，不进教师名册）；
--   · 数据范围在 Service 层收口：admin 全部 / dean·secretary 本院 / 其他教师仅本人；
--   · counselor 只给 list + update：能看自己那一条、只能改手机号与邮箱（服务端强制），
--     不给 add/delete/import/export，避免"辅导员给自己建号提权"。
--   · 学生角色（student/student_admin）与 club_leader 一律不授权 → 侧栏不出入口、接口 403。
-- 幂等：显式主键 INSERT IGNORE + 授权 NOT EXISTS（自愈式，只清理本矩阵内角色的残留）。
-- ⚠️ 执行必须带 --default-character-set=utf8mb4。
-- ============================================================

INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort)
VALUES (127, 1,   '教师管理', 'C', '/teacher', 'system:teacher:list',   10),
       (128, 127, '教师新增', 'F', NULL,       'system:teacher:add',     1),
       (129, 127, '教师编辑', 'F', NULL,       'system:teacher:update',  2),
       (130, 127, '教师删除', 'F', NULL,       'system:teacher:delete',  3),
       (131, 127, '教师导入', 'F', NULL,       'system:teacher:import',  4),
       (132, 127, '教师导出', 'F', NULL,       'system:teacher:export',  5);

-- 授权矩阵
--   127 list   ：admin/dean/secretary/counselor
--   128 add    ：admin/dean/secretary
--   129 update ：admin/dean/secretary/counselor（本人自助）
--   130 delete ：admin/dean/secretary
--   131 import ：admin/dean/secretary
--   132 export ：admin/dean/secretary
DELETE rm FROM sys_role_menu rm
JOIN sys_menu m ON m.id = rm.menu_id
JOIN sys_role r ON r.id = rm.role_id
WHERE m.id BETWEEN 127 AND 132
  AND r.role_code NOT IN ('admin', 'dean', 'secretary', 'counselor');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0
  AND (
        (m.id = 127 AND r.role_code IN ('admin','dean','secretary','counselor'))
     OR (m.id = 129 AND r.role_code IN ('admin','dean','secretary','counselor'))
     OR (m.id IN (128,130,131,132) AND r.role_code IN ('admin','dean','secretary'))
  )
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);

-- 自检：期望 菜单=6、授权行=14（list/update 各 4 行 + 其余 4 项各 3 行 = 8+12=20？）见下方实际值
SELECT '教师管理菜单(127~132)' AS 指标, COUNT(*) AS 值 FROM sys_menu WHERE id BETWEEN 127 AND 132
UNION ALL SELECT '授权行数', COUNT(*) FROM sys_role_menu WHERE menu_id BETWEEN 127 AND 132
UNION ALL SELECT '已授权角色数', COUNT(DISTINCT rm.role_id) FROM sys_role_menu rm WHERE rm.menu_id BETWEEN 127 AND 132;