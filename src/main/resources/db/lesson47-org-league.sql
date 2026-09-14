-- ============================================================
-- 第 47 课：学院团委组织种子（配合 OrgUnitType 新增 LEAGUE(3)）
-- 侧栏「社团学生会管理」改版为 团委/学生会/社团 三入口下钻，团委此前没有数据，这里补齐：
--   校团委根节点 + 组织部/志愿者工作部 两个部门（parent 用派生表取，同 lesson35 风格）。
-- 幂等：INSERT IGNORE + uk_unit_code 唯一键；status=1 正常（对齐既有种子）。
-- ⚠️ 执行必须带 --default-character-set=utf8mb4。
-- ============================================================

INSERT IGNORE INTO org_unit (unit_code, unit_name, unit_type, parent_id, college_id, advisor, description, founded_date, status, sort)
VALUES ('LEAGUE_CS', '计算机学院团委', 3, 0, 1, '周书记', '党委领导下的青年群团组织，统领学生会与社团工作，负责团员发展、推优入党。', '2024-09-01', 1, 0);

INSERT IGNORE INTO org_unit (unit_code, unit_name, unit_type, parent_id, college_id, advisor, description, founded_date, status, sort)
SELECT 'LEAGUE_CS_ORG', '团委组织部', 3,
       (SELECT p.id FROM (SELECT id FROM org_unit WHERE unit_code = 'LEAGUE_CS') p),
       1, NULL, '团员发展、团籍团费与推优入党材料初审。', '2024-09-15', 1, 1
FROM DUAL
WHERE EXISTS (SELECT 1 FROM (SELECT id FROM org_unit WHERE unit_code = 'LEAGUE_CS') guard);

INSERT IGNORE INTO org_unit (unit_code, unit_name, unit_type, parent_id, college_id, advisor, description, founded_date, status, sort)
SELECT 'LEAGUE_CS_VOL', '志愿者工作部', 3,
       (SELECT p.id FROM (SELECT id FROM org_unit WHERE unit_code = 'LEAGUE_CS') p),
       1, NULL, '志愿服务组织与工时认定，承接公益类实践活动。', '2024-09-15', 1, 2
FROM DUAL
WHERE EXISTS (SELECT 1 FROM (SELECT id FROM org_unit WHERE unit_code = 'LEAGUE_CS') guard);

-- 自检：应见 1 根 + 2 部门
SELECT CONCAT('LEAGUE rows=', COUNT(*), ' root=', IFNULL(MAX(CASE WHEN parent_id = 0 THEN id END), 0))
FROM org_unit WHERE unit_code LIKE 'LEAGUE_CS%';