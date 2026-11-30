-- 仅用于隔离测试库，为遗留事件查询用例提供明确的最小样例。
INSERT INTO crisis_incident
(id,incident_no,incident_type,incident_level,title,occur_time,description,student_id,class_id,college_id,reporter_id,report_time,status)
SELECT 1,'CJ20260901001',1,2,'回归测试事件甲',NOW(),'用于详情和数据范围测试',s.id,1,1,a.id,NOW(),1
FROM stu_student s JOIN sys_user u ON u.id=s.user_id AND u.username='zhangsan'
JOIN sys_user a ON a.username='admin'
WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM crisis_incident) q WHERE q.id=1);
INSERT INTO crisis_incident
(id,incident_no,incident_type,incident_level,title,occur_time,description,student_id,class_id,college_id,reporter_id,report_time,status)
SELECT 2,'CJ20260901002',2,1,'回归测试事件乙',NOW(),'用于列表和统计测试',s.id,1,1,a.id,NOW(),0
FROM stu_student s JOIN sys_user u ON u.id=s.user_id AND u.username='lisi'
JOIN sys_user a ON a.username='admin'
WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM crisis_incident) q WHERE q.id=2);
INSERT INTO crisis_action (incident_id,action_time,measure,executor_id,effect)
SELECT 1,NOW(),'首次联系并核查情况',u.id,'已取得联系' FROM sys_user u
WHERE u.username='admin' AND NOT EXISTS (SELECT 1 FROM (SELECT incident_id,measure FROM crisis_action) a WHERE a.incident_id=1 AND a.measure='首次联系并核查情况');
INSERT INTO crisis_action (incident_id,action_time,measure,executor_id,effect)
SELECT 1,NOW(),'持续跟踪并记录处理',u.id,'持续跟踪' FROM sys_user u
WHERE u.username='admin' AND NOT EXISTS (SELECT 1 FROM (SELECT incident_id,measure FROM crisis_action) a WHERE a.incident_id=1 AND a.measure='持续跟踪并记录处理');
