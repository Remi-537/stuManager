-- 第 7 课（设计修订）：sys_user 增加「身份类型 + 业务编号」
-- 背景：sys_user 是登录账号表，user_type 是数据权限的第一开关（学生管理员本质是学生）；
--       user_no 是全局唯一业务编号：学生=学号，教师/管理岗=工号（一个编号一个主权，
--       阶段 2 的学生档案表不再重复存学号，通过 user_id 关联取用）。
-- 执行方式：IDEA Database 面板选中 stuwork_manager 执行，或 mysql -uroot -p123456 < 本文件

-- 1) 新增字段：用户身份 + 工号（学生工号为空，唯一索引允许多个 NULL）
ALTER TABLE sys_user
    ADD COLUMN user_type TINYINT    NOT NULL DEFAULT 2 COMMENT '用户身份：1教师/管理岗 2学生' AFTER real_name,
    ADD COLUMN user_no   VARCHAR(50) DEFAULT NULL COMMENT '工号(教师/管理岗)，学生为NULL' AFTER user_type,
    ADD UNIQUE KEY uk_user_no (user_no);

-- 2) 现有用户回填：admin=教师(管理员)工号 T0001；其余=学生，学号回填
UPDATE sys_user SET user_type = 1, user_no = 'T0001' WHERE username = 'admin';
UPDATE sys_user SET user_type = 2, user_no = '20230001' WHERE username = 'zhangsan';
UPDATE sys_user SET user_type = 2, user_no = '20230002' WHERE username = 'lisi';
UPDATE sys_user SET user_type = 2, user_no = '20230003' WHERE username = 'user01';
