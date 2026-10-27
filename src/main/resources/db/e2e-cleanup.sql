
-- ── 8) 党团发展（第 49 课）：张三流程"硬复位" + E2E 群众学生连坐清理 ─────────
-- 张三档案会被 E2E 推进/半途失败留脏，这里整链物理复位到种子态（阶段1 进行中 0 材料），
-- 保证 10-party T4 每轮从同一起点起跑。顺序：材料→流程→档案→重播种子。
SET @zs := (SELECT id FROM stu_student WHERE name = '张三' AND deleted = 0 ORDER BY id LIMIT 1);

DELETE mt FROM party_dev_material mt
JOIN party_profile pp ON pp.id = mt.profile_id
WHERE pp.student_id = @zs OR pp.student_id IN (SELECT id FROM stu_student WHERE name LIKE 'E2E群众-%');

DELETE FROM party_process WHERE student_id = @zs
   OR student_id IN (SELECT id FROM stu_student WHERE name LIKE 'E2E群众-%');

DELETE FROM party_profile WHERE student_id = @zs
   OR student_id IN (SELECT id FROM stu_student WHERE name LIKE 'E2E群众-%');

-- 重播 lesson49 张三种子（档案 + 阶段1 进行中；学号=登录账号 user_no 主权在 sys_user）
INSERT INTO party_profile (student_id, person_type, user_id, profile_type, branch_name, remark, deleted)
SELECT @zs, 2, (SELECT user_id FROM stu_student WHERE id = @zs), 1, '计算机学生第一党支部', '第49课E2E种子：入党流程档案', 0 FROM DUAL WHERE @zs IS NOT NULL;

INSERT INTO party_process (student_id, stage, stage_status, enter_date)
SELECT @zs, 1, 0, CURDATE() - INTERVAL 20 DAY FROM DUAL WHERE @zs IS NOT NULL;

-- E2E 群众线自建账号（EM 学号）连坐：档案/学生/角色绑定/账号
DELETE FROM stu_student WHERE name LIKE 'E2E群众-%';

DELETE ur FROM sys_user_role ur
JOIN sys_user u ON u.id = ur.user_id
WHERE u.username REGEXP '^EM[0-9]{8}$';

DELETE FROM sys_user WHERE username REGEXP '^EM[0-9]{8}$';


-- ── 8) 党团发展（第 49 课）：张三流程复位 + E2E 群众学生整体清理 ─────────────
-- 张三档案（lesson49 种子）保留、但材料与推进记录清零复位到"阶段1 进行中"——
-- 10-party T4 每轮都从阶段1起步（否则 5 轮后到终态断言崩塌）。
DELETE m FROM party_dev_material m
JOIN party_profile p ON p.id = m.profile_id
JOIN stu_student s ON s.id = p.student_id
WHERE s.name = '张三';

DELETE FROM party_process WHERE student_id = (SELECT id FROM stu_student WHERE name = '张三' LIMIT 1);

INSERT INTO party_process (student_id, stage, stage_status, enter_date)
SELECT id, 1, 0, CURDATE() - INTERVAL 20 DAY FROM stu_student WHERE name = '张三' LIMIT 1;

-- E2E 群众线自建学生（学号 EM+8位，见 10-party.spec.js P3）：档案/流程/材料/账号连坐清理
DELETE mt FROM party_dev_material mt
JOIN party_profile pp ON pp.id = mt.profile_id
JOIN stu_student ss ON ss.id = pp.student_id
WHERE ss.name LIKE 'E2E群众-%';

DELETE pr FROM party_process pr
JOIN stu_student ss ON ss.id = pr.student_id
WHERE ss.name LIKE 'E2E群众-%';

DELETE pp FROM party_profile pp
JOIN stu_student ss ON ss.id = pp.student_id
WHERE ss.name LIKE 'E2E群众-%';

DELETE FROM stu_student WHERE name LIKE 'E2E群众-%';

DELETE ur FROM sys_user_role ur
JOIN sys_user u ON u.id = ur.user_id
WHERE u.username REGEXP '^EM[0-9]{8}$';

DELETE FROM sys_user WHERE username REGEXP '^EM[0-9]{8}$';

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

DELETE a FROM crisis_incident_attachment a
JOIN crisis_incident i ON i.id = a.incident_id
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
