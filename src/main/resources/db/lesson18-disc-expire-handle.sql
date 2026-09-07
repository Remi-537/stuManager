-- 第 15 课：违纪处分收尾 —— 期满提醒标记列 + 申诉处理权限点
-- 【知识点】为什么"提醒"要加 expire_notified 标记列？
--   定时任务每天跑一次，如果只按"到期"判断，学生每天都会收到重复提醒（骚扰）。
--   加一个"已提醒"标记：任务只处理 到期且未提醒 的记录，发完立刻置 1——幂等去重（踩坑 #7 思想的定时任务版）。

ALTER TABLE disc_decision
    ADD COLUMN expire_notified TINYINT NOT NULL DEFAULT 0 COMMENT '期满提醒是否已发：0未发 1已发' AFTER remark;

-- 权限点 45：申诉处理（admin / secretary）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (45, 39, '申诉处理', 'F', NULL, 'disc:appeal:handle', 6);

DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id = 45
  AND NOT ((r.role_code = 'admin' AND m.id = 45) OR (r.role_code = 'secretary' AND m.id = 45));

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id = 45
  AND (r.role_code = 'admin' OR r.role_code = 'secretary');
