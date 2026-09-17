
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


