-- 第 76 课：账号密码生命周期
-- 1) 新增 must_change_password：新建账号 / 管理员重置密码后置 1，本人改密成功后清零；
-- 2) 存量账号保持 0（避免升级后全员被强制改密）；
-- 3) 该脚本只执行一次（MySQL 不支持 ADD COLUMN IF NOT EXISTS）。

use stuwork_manager_test;

ALTER TABLE `sys_user`
  ADD COLUMN `must_change_password` tinyint NOT NULL DEFAULT '0'
    COMMENT '是否必须修改密码：0否 1是（首次登录/管理员重置后）'
    AFTER `status`;
