-- 第 29 课：党团档案增删改查权限（整改 17/18）
-- 80 编辑档案 / 81 删除档案（父菜单 56 党团管理）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (80, 56, '编辑档案', 'F', NULL, 'party:profile:update', 3),
    (81, 56, '删除档案', 'F', NULL, 'party:profile:delete', 4);

-- dean/secretary/counselor 可维护（数据范围：本院/本班）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id IN (80, 81) AND r.role_code IN ('dean', 'secretary', 'counselor');

-- admin 系统最高权限
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND m.id IN (80, 81);

SELECT r.role_code, GROUP_CONCAT(m.perms ORDER BY m.id) party_perms
FROM sys_role r JOIN sys_role_menu rm ON rm.role_id = r.id JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.perms LIKE 'party:%'
GROUP BY r.role_code;
