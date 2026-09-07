-- 第 21 课：权限边界整改 —— admin 只做系统管理，业务权限最大到院长（dean）
-- 背景：原设计 admin 同时承担「系统管理」和「业务全量兜底」两个职责，职责越界。
-- 整改后：
--   admin（管理员）：只负责系统管理（用户/角色/菜单/字典/配置/日志/学院/专业/班级，菜单 id 1~32）；
--   dean（院长）：新增角色，实际业务权限最大——接管原 admin 的全部业务菜单
--                 （学生档案 33~36 / 请假 37~38 / 违纪 39~45 / 资助 46~55 / 党团 56~58）；
--                 功能上兜底放行（requireRole 恒过），但数据范围以本院为界
--                 （sys_user.college_id 匹配，与书记同款——需求：院长仅管理所属学院业务数据）；
--   counselor/secretary/student 数据范围不变。
-- 本脚本幂等可重放（INSERT IGNORE + 自愈式 DELETE/INSERT），老库升级与新库重放均适用。

-- ── ① 新增 dean 角色（新库已由 lesson5 种子带入，此处兜底老库）──────────────────
INSERT IGNORE INTO sys_role (role_code, role_name, sort, remark) VALUES
('dean', '院长', 2, '业务权限最大角色：功能兜底放行，数据范围本院');

-- ── ② dean 种子用户（账号 dean / 密码 123456，与 admin 同款 BCrypt 哈希）─────────
--    按 username 关联绑定角色，不写死用户 id（防 id 漂移，教训见踩坑 7）
--    college_id=1（计算机学院）：dean 数据范围=本院 的归属来源；未配置 = 空范围
INSERT IGNORE INTO sys_user (username, password, real_name, user_type, user_no, college_id, status)
VALUES ('dean', '$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu', '院长', 1, 'D0001', 1, 0);

-- 幂等兜底：老库里已存在的 dean 用户补上学院归属（重复执行无副作用）
UPDATE sys_user SET college_id = 1 WHERE username = 'dean' AND college_id IS NULL;

INSERT IGNORE INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM sys_user u, sys_role r
WHERE u.username = 'dean' AND r.role_code = 'dean' AND u.deleted = 0 AND r.deleted = 0;

-- ── ③ 业务菜单 33~58 从 admin 迁移给 dean（admin 退出实际业务）──────────────────
-- 自愈第一步：admin 在业务菜单范围内的旧授权全部清掉（dean 为新角色，无历史脏数据）
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE r.role_code = 'admin' AND m.id BETWEEN 33 AND 58;

-- 自愈第二步：按规则重建（INSERT IGNORE 幂等）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 33 AND 58
  AND r.role_code = 'dean';

-- 注：学院/专业/班级（21~32）、字典/配置/日志/用户/角色（1~20）仍归 admin——系统管理不动。
