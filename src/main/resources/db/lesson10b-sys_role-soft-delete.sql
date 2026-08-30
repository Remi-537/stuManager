-- 角色表补充逻辑删除列：让角色与用户/专业模块一致（删除=软删进回收站，彻底删除=物理删除）
ALTER TABLE sys_role
    ADD COLUMN deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删除' AFTER status;
