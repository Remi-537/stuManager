-- 第 58 课：整体下线"团员"业务（前后端 + 数据库）
-- ============================================================
-- 【为什么】团员档案（profileType=3）与"我的团员"页不再需要，系统只保留入党流程档案。
--   连带清掉"仅为团员存在"的东西：团组织推荐表（only_league 步骤）、
--   party_dev_step.only_league 列、团员管理/我的团员两个菜单与权限点。
--
-- 【保留（有意为之）】社团学生会模块里的「团委」组织类型与「团委副书记」职务是**组织架构**，
--   不是团员档案业务 —— 删掉会让组织树塌掉，故不动（org 模块的 OrgUnitType/OrgMemberRole）。
--
-- 【幂等】DELETE 带条件收敛；DROP COLUMN 用 information_schema 判存在的临时存储过程
--   （MySQL 8 的 DROP COLUMN 没有 IF EXISTS）。
-- ⚠️ 含 DELIMITER → 必须 CLI 执行：
--    mysql -uroot -p123456 --default-character-set=utf8mb4 stuwork_manager < lesson58-remove-league.sql
--
-- 【回滚要点（如需恢复）】被删的数据：
--   · party_profile(id=610, person_type=2, student_id=2964, profile_type=3, branch_name='计算机学院第一党支部', join_date='2026-09-16')
--   · party_dev_step(id=110, stage=2, step_name='团组织推荐表', required=1, only_league=1)
--   · sys_menu(118 '/league' party:league:list) / sys_menu(120 '/my-league' party:my:league)
--     及其 sys_role_menu 授权（118→admin/dean/secretary/counselor；120→admin/student/student_admin）

-- ---------------------------------------------------------------------------
-- 1. 团员档案数据（先清子表：材料 → 流程行 → 档案）
-- ---------------------------------------------------------------------------
DELETE m FROM party_dev_material m
    JOIN party_profile p ON p.id = m.profile_id AND p.profile_type = 3;
DELETE pr FROM party_process pr
    JOIN party_profile p ON p.student_id = pr.student_id AND p.profile_type = 3;
DELETE FROM party_profile WHERE profile_type = 3;

-- ---------------------------------------------------------------------------
-- 2. "仅团员"步骤（团组织推荐表）与其材料
-- ---------------------------------------------------------------------------
DELETE FROM party_dev_material WHERE step_id IN (SELECT id FROM party_dev_step WHERE only_league = 1);
DELETE FROM party_dev_step WHERE only_league = 1;

-- ---------------------------------------------------------------------------
-- 3. party_dev_step 去掉 only_league 列（团员耦合的唯一残留）
-- ---------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS drop_col_if_present58;
DELIMITER $$
CREATE PROCEDURE drop_col_if_present58(IN tbl VARCHAR(64), IN col VARCHAR(64))
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = col) > 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` DROP COLUMN `', col, '`');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
END IF;
END$$
DELIMITER ;

CALL drop_col_if_present58('party_dev_step', 'only_league');
DROP PROCEDURE IF EXISTS drop_col_if_present58;

-- ---------------------------------------------------------------------------
-- 4. 菜单与权限点（授权先删，再删菜单）
-- ---------------------------------------------------------------------------
DELETE rm FROM sys_role_menu rm
    JOIN sys_menu m ON m.id = rm.menu_id
    WHERE m.perms IN ('party:league:list', 'party:my:league')
       OR m.path IN ('/league', '/my-league');

DELETE FROM sys_menu
    WHERE perms IN ('party:league:list', 'party:my:league')
       OR path IN ('/league', '/my-league');
