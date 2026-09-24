-- 第 59 课：整体下线旧「评奖评优」模块（按需求：先删干净，再按"活动/PU/处分挂钩"重建）
-- ============================================================
-- 【为什么】旧 award 模块（奖项 6 态机 + 申请 7 态机 + 名额竞争 + 两级审核）不满足新需求：
--   PU 分（角色分档 + 管理员配置 + 待发放/已到账）、活动经历资格线、处分提醒。
--   经确认：**先删干净再重建**，不保留旧状态机。
--
-- 【删除范围】4 张表 + `award:*` 菜单与权限点 + 角色授权。
--   跨模块耦合已核对为 0（其他模块没有任何 AwardService 引用），删除不会打穿别的模块。
--
-- 【被删数据快照（回滚要点）】删除时实际行数：
--   award_item 12 行 / award_application 5 行 / award_review 3 行 / award_result 1 行；
--   菜单 6 个（含按钮）、角色授权 25 条。
--   如需恢复旧模块：先执行 git 历史中的 lesson25-award.sql 重建结构，再按上一句的行数核对数据。
--
-- 【幂等】DROP TABLE IF EXISTS + 按 perms/path 条件删除；可重复执行。
-- ⚠️ 本脚本**不可回滚**（表结构被删），执行前请确认已备份。

-- ---------------------------------------------------------------------------
-- 1. 菜单与授权（先删授权，再删菜单，避免孤儿行）
-- ---------------------------------------------------------------------------
DELETE rm FROM sys_role_menu rm
    JOIN sys_menu m ON m.id = rm.menu_id
    WHERE m.perms LIKE 'award:%' OR m.path LIKE '/award%';

DELETE FROM sys_menu WHERE perms LIKE 'award:%' OR path LIKE '/award%';

-- ---------------------------------------------------------------------------
-- 2. 四张业务表（顺序无关：无外键约束，仅逻辑外键）
-- ---------------------------------------------------------------------------
DROP TABLE IF EXISTS award_review;
DROP TABLE IF EXISTS award_result;
DROP TABLE IF EXISTS award_application;
DROP TABLE IF EXISTS award_item;
