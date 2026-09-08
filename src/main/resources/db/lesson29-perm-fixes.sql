-- 第 29 课：整改权限补齐（书记/辅导员参与违纪与资助管理）
-- ============================================================
-- 依据用户整改单：
--   14 学工书记要可以新增违纪事件        → secretary 补 disc:case:add(40)
--   15 学工书记要可以对资助管理增删改查  → secretary 补 aid:fund:add/update/delete/operate(47~50)
--   10 辅导员可以对资助进行管理申请      → counselor 补 aid:fund:add/update(47,48)
-- 说明：菜单权限是"入口"，Service 层角色闸同步放开（AidServiceImpl/DiscServiceImpl）。
-- ============================================================

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0
  AND (
       (r.role_code = 'secretary' AND m.id IN (40, 47, 48, 49, 50))
    OR (r.role_code = 'counselor' AND m.id IN (47, 48))
  );

-- 校验：各角色的违纪/资助权限点
SELECT r.role_code, GROUP_CONCAT(m.perms ORDER BY m.id) perms
FROM sys_role r
JOIN sys_role_menu rm ON rm.role_id = r.id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.perms LIKE 'disc:%' OR m.perms LIKE 'aid:fund%'
GROUP BY r.role_code;
