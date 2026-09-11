-- ============================================================
-- 第 41 课：系统设置菜单行（前端把 字典/参数/操作日志 收进一页 SettingsManage.vue）
-- 说明：
--   ① 只加 1 行 C 菜单（id 112），**不新增权限点**——入口可见性沿用 system:dict:list
--      （当前只有 admin 持有），页内按钮仍走各功能原有的 add/update/delete 权限点；
--   ② 字典管理(12)/参数管理(16)/日志管理(20) 三行保留：它们的 F 子行
--      （13~15/17~19）是页内按钮权限的载体，删了会破坏既有授权数据；
--   ③ 幂等：菜单 INSERT IGNORE（显式主键）；授权 NOT EXISTS。
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课的乱码教训）：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < lesson41-settings-menu.sql
-- ============================================================

INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort)
VALUES (112, 0, '系统设置', 'C', '/settings', 'system:dict:list', 4);

-- 授权 admin（NOT EXISTS 显式防重）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND r.deleted = 0 AND m.id = 112
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);

-- 自检：应见 112/系统设置 一行 + admin 已授权
SELECT m.id, m.menu_name, m.path, COUNT(rm.role_id) AS granted_roles
FROM sys_menu m LEFT JOIN sys_role_menu rm ON rm.menu_id = m.id
WHERE m.id = 112 GROUP BY m.id, m.menu_name, m.path;
