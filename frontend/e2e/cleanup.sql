-- =============================================================================
-- E2E 测试数据清理脚本（第 34 课）
--
-- 为什么需要它：
--   用例只"新增"不"删除"，跑多了就会数据堆积；堆积本身不报错，但会让
--   "默认查全量 + LIMIT 分页"的列表把新数据挤到第 2 页，导致断言偶发红。
--   所以：① 用例内部先按唯一关键字过滤再断言（见 docs/10 第六节）；
--         ② 定期用本脚本把 E2E 造的数据物理清掉。
--
-- 用法（Windows 命令行，注意 --default-character-set=utf8mb4，否则中文前缀匹配不上）：
--   "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" --default-character-set=utf8mb4 ^
--       -uroot -p123456 stuwork_manager < frontend/e2e/cleanup.sql
--
-- 清理口径：所有由 e2e/helpers.js 的 uniq() 造出来的数据，前缀固定为 E2E / e2euser / E2EROLE。
-- 顺序：先子表后主表（本项目没建物理外键，但保持这个顺序更安全、也便于以后加外键）。
-- =============================================================================

SET FOREIGN_KEY_CHECKS = 0;

-- ── 1) 综合素质测评：方案 → 指标权重 / 打分记录 / 结果 ───────────────────────
DELETE FROM assess_record
 WHERE scheme_id IN (SELECT id FROM (SELECT id FROM assess_scheme WHERE name LIKE 'E2E%') t);

DELETE FROM assess_result
 WHERE scheme_id IN (SELECT id FROM (SELECT id FROM assess_scheme WHERE name LIKE 'E2E%') t);

DELETE FROM assess_scheme_indicator
 WHERE scheme_id IN (SELECT id FROM (SELECT id FROM assess_scheme WHERE name LIKE 'E2E%') t);

DELETE FROM assess_scheme WHERE name LIKE 'E2E%';

-- ── 2) 评奖评优：奖项 → 申请 / 审核 / 获奖结果 ───────────────────────────────
DELETE FROM award_review
 WHERE application_id IN (
        SELECT id FROM (SELECT a.id FROM award_application a
                          JOIN award_item i ON i.id = a.item_id
                         WHERE i.item_name LIKE 'E2E%') t);

DELETE FROM award_result
 WHERE item_id IN (SELECT id FROM (SELECT id FROM award_item WHERE item_name LIKE 'E2E%') t);

DELETE FROM award_application
 WHERE item_id IN (SELECT id FROM (SELECT id FROM award_item WHERE item_name LIKE 'E2E%') t);

DELETE FROM award_item WHERE item_name LIKE 'E2E%';

-- ── 3) 危机处理：事件 → 处置记录 / 总结复盘 ─────────────────────────────────
DELETE FROM crisis_action
 WHERE incident_id IN (SELECT id FROM (SELECT id FROM crisis_incident WHERE title LIKE 'E2E%') t);

DELETE FROM crisis_summary
 WHERE incident_id IN (SELECT id FROM (SELECT id FROM crisis_incident WHERE title LIKE 'E2E%') t);

DELETE FROM crisis_incident WHERE title LIKE 'E2E%';

-- ── 4) 活动管理：活动 → 报名 ────────────────────────────────────────────────
-- 注意：act_activity 是逻辑删除，这里物理删除（测试数据不留痕）
DELETE FROM act_signup
 WHERE activity_id IN (SELECT id FROM (SELECT id FROM act_activity WHERE title LIKE 'E2E%') t);

DELETE FROM act_activity WHERE title LIKE 'E2E%';

-- ── 5) 请假：申请 → 审批记录 ────────────────────────────────────────────────
DELETE FROM leave_approve
 WHERE apply_id IN (SELECT id FROM (SELECT id FROM leave_apply WHERE reason LIKE 'E2E%') t);

DELETE FROM leave_apply WHERE reason LIKE 'E2E%';

-- ── 6) 系统维护：E2E 用户 / 角色（含旧版本遗留的 e2euser82321461）────────────
DELETE FROM sys_user_role
 WHERE user_id IN (SELECT id FROM (SELECT id FROM sys_user WHERE username LIKE 'e2euser%') t)
    OR role_id IN (SELECT id FROM (SELECT id FROM sys_role WHERE role_code LIKE 'E2EROLE%') t);

DELETE FROM sys_role_menu
 WHERE role_id IN (SELECT id FROM (SELECT id FROM sys_role WHERE role_code LIKE 'E2EROLE%') t);

DELETE FROM sys_user WHERE username LIKE 'e2euser%';
DELETE FROM sys_role WHERE role_code LIKE 'E2EROLE%';

-- ── 7) 组织（第 35 课）：入社/任职申请 → 成立/解散申请 → 成员 → 组织 ────────
-- 顺序：先子后主（E2E 用例造的组织都用 E2E 前缀命名，见 e2e/09-org.spec.js）
DELETE FROM org_member_apply
 WHERE unit_id IN (SELECT id FROM (SELECT id FROM org_unit WHERE unit_name LIKE 'E2E%') t);

DELETE FROM org_apply WHERE unit_name LIKE 'E2E%';

DELETE FROM org_member
 WHERE unit_id IN (SELECT id FROM (SELECT id FROM org_unit WHERE unit_name LIKE 'E2E%') t);

DELETE FROM org_unit WHERE unit_name LIKE 'E2E%';

SET FOREIGN_KEY_CHECKS = 1;

-- ── 8) 清理结果自检（正常应全为 0）──────────────────────────────────────────
SELECT 'assess_scheme' AS tbl, COUNT(*) AS left_rows FROM assess_scheme WHERE name LIKE 'E2E%'
UNION ALL SELECT 'award_item',        COUNT(*) FROM award_item        WHERE item_name  LIKE 'E2E%'
UNION ALL SELECT 'award_application', COUNT(*) FROM award_application WHERE reason     LIKE 'E2E%'
UNION ALL SELECT 'award_result',      COUNT(*) FROM award_result r JOIN award_item i ON i.id = r.item_id WHERE i.item_name LIKE 'E2E%'
UNION ALL SELECT 'crisis_incident',   COUNT(*) FROM crisis_incident   WHERE title      LIKE 'E2E%'
UNION ALL SELECT 'act_activity',      COUNT(*) FROM act_activity      WHERE title      LIKE 'E2E%'
UNION ALL SELECT 'leave_apply',       COUNT(*) FROM leave_apply       WHERE reason     LIKE 'E2E%'
UNION ALL SELECT 'sys_user',          COUNT(*) FROM sys_user          WHERE username   LIKE 'e2euser%'
UNION ALL SELECT 'sys_role',          COUNT(*) FROM sys_role          WHERE role_code  LIKE 'E2EROLE%'
UNION ALL SELECT 'org_unit',          COUNT(*) FROM org_unit          WHERE unit_name  LIKE 'E2E%'
UNION ALL SELECT 'org_member',        COUNT(*) FROM org_member m JOIN org_unit t ON t.id = m.unit_id WHERE t.unit_name LIKE 'E2E%';
