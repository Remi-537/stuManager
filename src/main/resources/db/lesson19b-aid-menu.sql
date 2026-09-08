-- 第 16 课（配套）：资助工作权限点 + 自愈式授权（显式 id 46~55，衔接违纪模块 45）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (46, 0,  '资助管理', 'C', '/aid', 'aid:fund:list', 4),
    (47, 46, '项目新增', 'F', NULL, 'aid:fund:add', 1),
    (48, 46, '项目编辑', 'F', NULL, 'aid:fund:update', 2),
    (49, 46, '项目删除', 'F', NULL, 'aid:fund:delete', 3),
    (50, 46, '项目操作', 'F', NULL, 'aid:fund:operate', 4),
    (51, 46, '认定申请', 'F', NULL, 'aid:difficulty:apply', 5),
    (52, 46, '认定列表', 'F', NULL, 'aid:difficulty:list', 6),
    (53, 46, '资助申请', 'F', NULL, 'aid:apply:apply', 7),
    (54, 46, '申请列表', 'F', NULL, 'aid:apply:list', 8),
    (55, 46, '资助评审', 'F', NULL, 'aid:review:add', 9);

-- 自愈式授权：先删范围内不合规则的旧授权，再按规则重建（第 11 课重点知识五）
-- 规则（第 23 课定稿）：admin 超管全量（第 21 课曾剥离，需求变更后回授）；dean 全量；
--   secretary/counselor 学院/班级审核线；student 申请 + 查本人进度
--   （52/54 列表在 Service applyScope 按"学生本人"过滤，学生只能看到自己的——
--    第 22 课冒烟发现的授权缺口：原先漏了 52/54，学生申请后查不到自己的列表 403）
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 46 AND 55
  AND NOT (
       (r.role_code = 'admin'     AND m.id BETWEEN 46 AND 55)
    OR (r.role_code = 'dean'      AND m.id BETWEEN 46 AND 55)
    OR (r.role_code = 'secretary' AND m.id IN (46, 52, 54, 55))
    OR (r.role_code = 'counselor' AND m.id IN (46, 52, 54, 55))
    OR (r.role_code = 'student'   AND m.id IN (46, 51, 52, 53, 54))
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 46 AND 55
  AND (
       (r.role_code = 'admin'     AND m.id BETWEEN 46 AND 55)
    OR (r.role_code = 'dean'      AND m.id BETWEEN 46 AND 55)
    OR (r.role_code = 'secretary' AND m.id IN (46, 52, 54, 55))
    OR (r.role_code = 'counselor' AND m.id IN (46, 52, 54, 55))
    OR (r.role_code = 'student'   AND m.id IN (46, 51, 52, 53, 54))
  );
