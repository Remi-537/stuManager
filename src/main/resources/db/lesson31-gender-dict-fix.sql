-- 第 31 课：修正 gender 字典与学生表口径矛盾
-- ============================================================
-- 问题（用户整改）：
--   sys_dict_data 里 gender 原为「男='0' / 女='1'」，
--   而 stu_student.gender 列注释、StuStudent 实体、前端 StudentManage.vue 的 GENDER_MAP
--   统一为「0未知 1男 2女」——同一套编码两处口径，前端下拉/回显会错位。
--
-- 修正后（与 stu_student 口径一致）：未知='0' 男='1' 女='2'
--
-- 执行顺序说明（sys_dict_data 有唯一键 uk_dict_code_value(dict_code, dict_value)）：
--   ① 先把「女」从 '1' 挪到 '2'（'2' 原本没人占用）
--   ② 再把「男」从 '0' 挪到 '1'（此时 '1' 已被①腾空）
--   ③ 最后插入「未知」='0'（此时 '0' 已被②腾空）
--   顺序不能颠倒，否则会撞唯一键报 Duplicate entry。
--
-- 幂等：可重复执行（第二次执行时各 UPDATE 的 WHERE 已不匹配，INSERT 走 IGNORE）。
-- ============================================================

-- ① 女：'1' → '2'
UPDATE sys_dict_data
SET dict_value = '2', sort = 3
WHERE dict_code = 'gender' AND dict_label = '女' AND dict_value = '1';

-- ② 男：'0' → '1'
UPDATE sys_dict_data
SET dict_value = '1', sort = 2
WHERE dict_code = 'gender' AND dict_label = '男' AND dict_value = '0';

-- ③ 补「未知」='0'（与学生表 TINYINT DEFAULT 0 对应）
INSERT IGNORE INTO sys_dict_data (dict_code, dict_label, dict_value, sort)
VALUES ('gender', '未知', '0', 1);

-- 校验：应输出 3 行 —— 未知=0 / 男=1 / 女=2
SELECT dict_code, dict_label, dict_value, sort
FROM sys_dict_data
WHERE dict_code = 'gender'
ORDER BY sort;
