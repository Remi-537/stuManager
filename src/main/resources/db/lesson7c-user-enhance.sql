-- 第 7 课补充②：逻辑删除列 + 用户修改权限点
-- 删除策略：软删除进"回收站"（deleted=1，不可登录、默认列表不显示）；
--           彻底删除只能对已软删的用户执行（先删后清，防误删）。
ALTER TABLE sys_user
    ADD COLUMN deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删除' AFTER status;

-- 权限点：用户修改（编辑功能需要）
INSERT IGNORE INTO sys_menu (parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (2, '用户修改', 'F', NULL, 'system:user:update', 4);
-- 管理员(id=1)补挂新权限点
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) SELECT 1, id FROM sys_menu WHERE perms = 'system:user:update';
