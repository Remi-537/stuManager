-- 第 27 课（系统模块补齐）：权限点缺失修复 + 用户新增
-- ============================================================
-- 【问题】代码里 @SaCheckPermission 用了 3 个权限点，但 sys_menu 里从来没有这些行：
--   system:role:update  → 角色编辑（PUT /system/role/{id}）
--   system:role:assign  → 菜单权限页 + 分配菜单（GET/PUT /system/menu/**）
--   system:user:assign  → 用户分配角色（POST /system/user/{id}/roles）
-- 后果：按钮 v-if 恒 false（界面看不到），即使调接口也恒 403（admin 的权限同样来自菜单表）。
-- 【教训】权限点是"数据"，不是"代码常量"——写 @SaCheckPermission 时必须同步种菜单，
-- 否则功能"看起来实现了，实际永远进不去"。
-- ============================================================

-- 显式 id 77~79（衔接危机 71~76）；parent 2=用户管理、3=角色管理
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (77, 3, '角色修改', 'F', NULL, 'system:role:update', 3),
    (78, 3, '分配菜单', 'F', NULL, 'system:role:assign', 4),
    (79, 2, '分配角色', 'F', NULL, 'system:user:assign', 3);

-- 系统管理权限只授 admin（系统维护模块的口径：其他角色只有通知/参数只读）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND m.id IN (77, 78, 79);

-- 校验：这三个权限点现在应能查到且 admin 已授权
SELECT m.id, m.menu_name, m.perms, COUNT(rm.role_id) AS granted_roles
FROM sys_menu m
LEFT JOIN sys_role_menu rm ON rm.menu_id = m.id
WHERE m.id IN (77, 78, 79)
GROUP BY m.id, m.menu_name, m.perms;
