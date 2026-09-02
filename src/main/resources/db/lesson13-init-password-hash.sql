-- 第 13 课（整改 #5）：密码格式迁移脚本——明文 123456 → BCrypt 哈希（幂等）
-- 适用对象：按旧版 lesson2 种子建库、密码仍是明文的【存量环境】。
-- 空库不需要执行本脚本（lesson2 已直接存哈希）。
-- 幂等性：WHERE password = '123456' 精确匹配，执行过的行不会被二次处理。
UPDATE sys_user
SET password = '$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu'
WHERE password = '123456';
