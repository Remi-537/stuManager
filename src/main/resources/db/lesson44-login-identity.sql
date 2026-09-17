-- ============================================================
-- 第 44 课①：登录身份改造的数据层——学生用"学号"、教师用"工号"登录（admin 不变）
-- 登录代码侧已支持 user_no 通道（SysUserMapper.findByLoginAccount），
-- 本脚本给缺编号的账号补齐 user_no（幂等：只补 NULL；撞唯一键的自动跳过）。
-- ⚠️ 执行必须带 --default-character-set=utf8mb4。
-- ============================================================

-- ① 三个 E2E/演示账号给"好记"的固定编号（登录时可直接用）
UPDATE sys_user SET user_no = 'GZ000001' WHERE username = 'secretary' AND user_no IS NULL;
UPDATE sys_user SET user_no = 'GZ000002' WHERE username = 'counselor' AND user_no IS NULL;
-- 学生管理员=学生（第 29 课口径），发学号不发工号
UPDATE sys_user SET user_no = '20240000' WHERE username = 'stuadmin' AND user_no IS NULL;

-- ② 其余缺编号的账号按身份批量生成：教师=工号 GZ+6位全量ID；学生=学号 2024+6位全量ID（整改 M-31：不再取模，杜绝自撞号）
--    （NOT EXISTS 防与既有编号撞 uk_user_no；撞号的行保持 NULL，下次再补）
UPDATE sys_user u
-- 【整改 M-31】原用 id % 1000000 / id % 10000 取模：同一 UPDATE 内可生成重复编号（如 id 相差 10000 的两行），
-- 而 NOT EXISTS 只看语句执行前的存量、看不到本语句刚生成的值 → 撞唯一键 1062 → 整个脚本中断。
-- 改用全量 id（自增主键天然唯一）拼接，从根上消除自撞号。
SET u.user_no = CASE WHEN u.user_type = 1 THEN CONCAT('GZ', LPAD(u.id, 6, '0'))
                    ELSE CONCAT('2024', LPAD(u.id, 6, '0')) END
WHERE u.user_no IS NULL
  AND u.deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM (SELECT user_no FROM sys_user WHERE user_no IS NOT NULL) t
      WHERE t.user_no = CASE WHEN u.user_type = 1 THEN CONCAT('GZ', LPAD(u.id, 6, '0'))
                             ELSE CONCAT('2024', LPAD(u.id, 6, '0')) END
  );

-- ③ 菜单名对齐第 44 课④口径：管理端侧栏改叫"社团学生会管理"
UPDATE sys_menu SET menu_name = '社团学生会管理' WHERE id = 86 AND menu_name = '社团与学生会';

-- ④ 自检：应无 deleted=0 且 user_no IS NULL 的账号；固定编号三条在位
SELECT '无编号账号(期望0)' AS 指标, COUNT(*) AS 值 FROM sys_user WHERE deleted = 0 AND user_no IS NULL
UNION ALL SELECT 'secretary编号', IFNULL(MAX(user_no), '-') FROM sys_user WHERE username = 'secretary'
UNION ALL SELECT 'counselor编号', IFNULL(MAX(user_no), '-') FROM sys_user WHERE username = 'counselor'
UNION ALL SELECT 'stuadmin编号', IFNULL(MAX(user_no), '-') FROM sys_user WHERE username = 'stuadmin'
UNION ALL SELECT '菜单86名', IFNULL(MAX(menu_name), '-') FROM sys_menu WHERE id = 86;