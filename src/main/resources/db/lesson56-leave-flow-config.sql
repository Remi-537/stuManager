-- 第 56 课：请假审批流程可配置化（系统管理 → 请假流程配置）
-- ⚠️【已被第 57 课取代】本课用 3 个 sys_config 键表达"两级审批"，层级数写死为 2。
--   第 57 课改成 leave_flow_level 表（层级数不限、每级角色 + 天数上限），并由
--   lesson57-leave-flow-levels.sql 把这里的键迁移进表后**删除**这 3 个键。
--   本文件保留为历史（教学留痕）：新库请直接执行 lesson57。
-- ============================================================
-- 【为什么】原先"一级辅导员、二级学工书记"是写死在 LeaveApplyServiceImpl 里的。
--   管理员需要在界面上决定：一级谁批、二级谁批、超过几天转二级审批。
--
-- 【怎么存】复用 sys_config（键值对），不新建表：审批流程本质就是几个配置项。
--   leave.approval.level1.roles  一级审批角色（逗号分隔角色编码，如 counselor / dean）
--   leave.approval.level2.roles  二级审批角色（超过阈值天数时进入）
--   leave.maxDays                二级审批阈值天数（第 11 课已存在，本次一并纳入同一页面配置）
--
-- 【读法】LeaveApplyServiceImpl.approvalRoles() 解析：空值/读坏一律回落默认（辅导员 / 学工书记），
--   保证"配置写坏了也不会没人能批"；admin 与 dean 是角色闸里的硬编码兜底，改配置关不掉。
--
-- 【幂等】INSERT IGNORE：键已存在时不动（避免覆盖管理员在界面上改过的值）。

INSERT IGNORE INTO sys_config (config_key, config_value, remark) VALUES
    ('leave.approval.level1.roles', 'counselor', '请假一级审批角色（逗号分隔角色编码，如 counselor,dean）'),
    ('leave.approval.level2.roles', 'secretary', '请假二级审批角色（请假天数超过阈值时进入）');
