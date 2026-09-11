-- 第 28 课：E2E 测试数据清理（可重复执行）
-- 清理 Playwright 用例产生的数据（统一前缀 E2E / e2e），避免测试数据累积。
-- 用法：cmd /c "mysql ... stuwork_manager < src\main\resources\db\e2e-cleanup.sql"

-- ===== 评奖评优 =====
DELETE r FROM award_review r
JOIN award_application a ON a.id = r.application_id
JOIN award_item i ON i.id = a.item_id
WHERE i.item_name LIKE 'E2E奖项-%';

DELETE r FROM award_result r
JOIN award_item i ON i.id = r.item_id
WHERE i.item_name LIKE 'E2E奖项-%';

DELETE a FROM award_application a
JOIN award_item i ON i.id = a.item_id
WHERE i.item_name LIKE 'E2E%奖项-%';

DELETE FROM award_item WHERE item_name LIKE 'E2E%奖项-%';

-- ===== 违纪（第 44 课补段：03-disc spec 中途失败会留下"已生效未解除"的处分，
--       跨模块资格线会把 05-award 的学生申请拦死——链式污染的源头必须清） =====
DELETE ap FROM disc_appeal ap
JOIN disc_decision d ON d.id = ap.decision_id
WHERE d.decision_no LIKE '校学字E2E%' OR d.decision_no LIKE 'E2E%';

DELETE rm FROM disc_remove rm
JOIN disc_decision d ON d.id = rm.decision_id
WHERE d.decision_no LIKE '校学字E2E%' OR d.decision_no LIKE 'E2E%';

DELETE FROM disc_decision WHERE decision_no LIKE '校学字E2E%' OR decision_no LIKE 'E2E%';

DELETE FROM disc_case WHERE description LIKE 'E2E违纪事实-%';

DELETE FROM sys_message WHERE content LIKE '%E2E违纪%' OR content LIKE '%E2E申诉%' OR content LIKE '%E2E解除%';

-- ===== 危机处理（含站内通知） =====
DELETE a FROM crisis_action a
JOIN crisis_incident i ON i.id = a.incident_id
WHERE i.title LIKE 'E2E危机事件-%';

DELETE s FROM crisis_summary s
JOIN crisis_incident i ON i.id = s.incident_id
WHERE i.title LIKE 'E2E危机事件-%';

DELETE FROM sys_message WHERE content LIKE '%E2E危机事件-%';
DELETE FROM crisis_incident WHERE title LIKE 'E2E危机事件-%';

-- ===== 综合素质测评 =====
DELETE si FROM assess_scheme_indicator si
JOIN assess_scheme s ON s.id = si.scheme_id
WHERE s.name LIKE 'E2E综测方案-%';

DELETE FROM assess_scheme WHERE name LIKE 'E2E综测方案-%';

-- ===== 请假 =====
-- 注意：leave_approve 的外键列名是 apply_id（不是 leave_id），写错会让整个脚本中断
DELETE ap FROM leave_approve ap
JOIN leave_apply la ON la.id = ap.apply_id
WHERE la.reason LIKE 'E2E请假事由-%';

DELETE FROM leave_apply WHERE reason LIKE 'E2E请假事由-%';

-- ===== 系统管理（E2E 建的账号/角色） =====
DELETE ur FROM sys_user_role ur
JOIN sys_user u ON u.id = ur.user_id
WHERE u.username LIKE 'e2euser%';
DELETE FROM sys_user WHERE username LIKE 'e2euser%';

DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
WHERE r.role_code LIKE 'E2EROLE%';
DELETE ur FROM sys_user_role ur
JOIN sys_role r ON r.id = ur.role_id
WHERE r.role_code LIKE 'E2EROLE%';
DELETE FROM sys_role WHERE role_code LIKE 'E2EROLE%';

-- ===== 清理结果自检 =====
SELECT 'award_item' t, COUNT(*) cnt FROM award_item WHERE item_name LIKE 'E2E%'
UNION ALL SELECT 'crisis_incident', COUNT(*) FROM crisis_incident WHERE title LIKE 'E2E%'
UNION ALL SELECT 'assess_scheme', COUNT(*) FROM assess_scheme WHERE name LIKE 'E2E%'
UNION ALL SELECT 'leave_apply', COUNT(*) FROM leave_apply WHERE reason LIKE 'E2E%'
UNION ALL SELECT 'sys_user', COUNT(*) FROM sys_user WHERE username LIKE 'e2euser%'
UNION ALL SELECT 'sys_role', COUNT(*) FROM sys_role WHERE role_code LIKE 'E2EROLE%';
