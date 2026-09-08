-- 第 24 课：权限模型回调 —— admin 恢复"系统最高权限"（含业务，覆盖 dean）
-- 背景：第 21 课曾把 admin 限定为"仅系统管理"。新需求：
--   admin = 系统最高权限（业务全通 + 全量数据范围，高于 dean）。
-- 本脚本只做菜单授权补全；Service 层放行已由代码注入（admin 分支进 requireRole/范围助手）。
-- dean 保持"业务第二高、本院范围"不动。幂等可重放。

-- admin 授权全部菜单（含已有 1~32 与业务 33~64；将来新增菜单重跑本脚本即自动纳入）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin';
