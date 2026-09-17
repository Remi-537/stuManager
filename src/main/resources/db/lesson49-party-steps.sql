-- ============================================================
-- 第 49 课：党团发展流程改造——五大阶段拆为 39 个材料步骤，材料图片审核制
-- 业务规则（与用户确认版）：
--   ① 阶段=PartyStage 1~5 五组流程，6=正式党员终态（存量 stage 4→5、5→6 迁移）；
--   ② 步骤字典 party_dev_step：required=0 可选（预备期/延长预备期/继续教育考察）；
--      only_league=1 仅团员必答（团组织推荐——群众自动跳过该步）；time_hint 只提醒不拦截；
--   ③ 材料 party_dev_material：一步多图（≤9），audit_status 0待审 1通过 2打回；
--      图片文件本身走第 44 课 /file/upload（local/OSS 双模式），这里只存 url；
--   ④ 推进闸：当前阶段"全部必答步骤各有 ≥1 张已审核通过(audit=1)材料"才允许进入下一阶段
--      （学生点"提交审核"置 stage_status=1，教师逐条审核，通过后由书记/院长推进）。
-- 幂等：CREATE IF NOT EXISTS + 显式 id INSERT IGNORE + 授权 NOT EXISTS + 迁移 UPDATE 条件天然幂等。
-- ⚠️ 必须带 --default-character-set=utf8mb4。
-- ============================================================

-- ---------- ① 步骤字典 ----------
CREATE TABLE IF NOT EXISTS party_dev_step (
    id          INT          NOT NULL COMMENT '显式 id：101 起按阶段分段',
    stage       TINYINT      NOT NULL COMMENT '所属大阶段：1~5（PartyStage 码）',
    step_name   VARCHAR(50)  NOT NULL COMMENT '步骤名称',
    sort_order  INT          NOT NULL DEFAULT 0 COMMENT '阶段内排序',
    required    TINYINT      NOT NULL DEFAULT 1 COMMENT '1 必答（进门闸计入） 0 可选（记录性）',
    only_league TINYINT      NOT NULL DEFAULT 0 COMMENT '1=仅团员身份必答（群众自动跳过，如团组织推荐）',
    time_hint   VARCHAR(100) DEFAULT NULL COMMENT '时限提示文案（仅提醒，不做硬校验）',
    deleted     TINYINT      NOT NULL DEFAULT 0,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_stage (stage, sort_order)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '入党发展步骤字典（第 49 课）';

-- 阶段1 入党申请（101~103）
INSERT IGNORE INTO party_dev_step (id, stage, step_name, sort_order, required, only_league, time_hint) VALUES
(101, 1, '入党申请书',           1, 1, 0, NULL),
(102, 1, '谈话',                 2, 1, 0, '递交入党申请书后一个月内完成谈话'),
(103, 1, '入党申请人公示',       3, 1, 0, NULL);

-- 阶段2 入党积极分子的确定和培养教育（110~118）
INSERT IGNORE INTO party_dev_step (id, stage, step_name, sort_order, required, only_league, time_hint) VALUES
(110, 2, '团组织推荐表',                 1, 1, 1, '仅团员必答；递交入党申请书满6个月后方可确定积极分子'),
(111, 2, '双推会（党员推荐+群众推优）',   2, 1, 0, NULL),
(112, 2, '群众推优报告单',               3, 1, 0, NULL),
(113, 2, '拟吸收入党积极分子公示',       4, 1, 0, NULL),
(114, 2, '支委会研究确定入党积极分子',   5, 1, 0, '支委会召开时间即确定积极分子时间'),
(115, 2, '积极分子备案报告',             6, 1, 0, NULL),
(116, 2, '积极分子备案批复',             7, 1, 0, NULL),
(117, 2, '指定培养联系人',               8, 1, 0, NULL),
(118, 2, '入党积极分子的培养考察',       9, 1, 0, '含参加基层党校培训等；培养考察满1年后方可确定发展对象');

-- 阶段3 发展对象的确定和考察（120~129）
INSERT IGNORE INTO party_dev_step (id, stage, step_name, sort_order, required, only_league, time_hint) VALUES
(120, 3, '发展对象座谈会',         1, 1, 0, NULL),
(121, 3, '支委会讨论确定发展对象', 2, 1, 0, NULL),
(122, 3, '发展对象备案',           3, 1, 0, NULL),
(123, 3, '发展对象党委批复',       4, 1, 0, '批复时间即确定发展对象时间'),
(124, 3, '确定入党介绍人',         5, 1, 0, NULL),
(125, 3, '写自传',                 6, 1, 0, '确定发展对象之后、政审之前'),
(126, 3, '函调政审',               7, 1, 0, NULL),
(127, 3, '发展对象公示',           8, 1, 0, NULL),
(128, 3, '政审综合报告',           9, 1, 0, NULL),
(129, 3, '集中培训',              10, 1, 0, NULL);

-- 阶段4 预备党员的接收（130~137）
INSERT IGNORE INTO party_dev_step (id, stage, step_name, sort_order, required, only_league, time_hint) VALUES
(130, 4, '支委会审查',             1, 1, 0, NULL),
(131, 4, '拟吸收预备党员的公示',   2, 1, 0, NULL),
(132, 4, '公示结果报告单',         3, 1, 0, NULL),
(133, 4, '预备预审请示',           4, 1, 0, NULL),
(134, 4, '预备预审意见',           5, 1, 0, NULL),
(135, 4, '写入党志愿书',           6, 1, 0, NULL),
(136, 4, '吸收预备党员支部党员大会', 7, 1, 0, NULL),
(137, 4, '宣誓',                   8, 1, 0, NULL);

-- 阶段5 预备党员的教育考察和转正（140~148）
INSERT IGNORE INTO party_dev_step (id, stage, step_name, sort_order, required, only_league, time_hint) VALUES
(140, 5, '预备期',                       1, 0, 0, '预备期一年，期满方可申请转正'),
(141, 5, '延长预备期',                   2, 0, 0, '可选：发生延长情况时上传决议材料'),
(142, 5, '继续教育考察',                 3, 0, 0, '可选：有继续考察安排时上传'),
(143, 5, '转正申请书',                   4, 1, 0, NULL),
(144, 5, '政审考察期内预备党员的情况',   5, 1, 0, NULL),
(145, 5, '支委会提前讨论党员转正情况',   6, 1, 0, NULL),
(146, 5, '转正公示',                     7, 1, 0, NULL),
(147, 5, '预备党员转正支部党员大会',     8, 1, 0, NULL),
(148, 5, '党委审批',                     9, 1, 0, '批复日期即转正为正式党员日期');

-- ---------- ② 材料表 ----------
CREATE TABLE IF NOT EXISTS party_dev_material (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    profile_id   BIGINT       NOT NULL COMMENT '党团档案 ID（party_profile.id，入党类档案）',
    step_id      INT          NOT NULL COMMENT '步骤 ID → party_dev_step.id',
    step_name    VARCHAR(50)  NOT NULL COMMENT '步骤名快照（字典改名不篡改历史材料）',
    title        VARCHAR(100) DEFAULT NULL COMMENT '材料标题（可空默认取步骤名）',
    image_url    VARCHAR(500) NOT NULL COMMENT '图片地址（/file/upload 返回的 url，支持一步多图）',
    audit_status TINYINT      NOT NULL DEFAULT 0 COMMENT '0待审核 1已通过 2已打回（打回后学生可改）',
    audit_by     BIGINT       DEFAULT NULL COMMENT '审核人',
    audit_time   DATETIME     DEFAULT NULL COMMENT '最近审核时间',
    audit_opinion VARCHAR(200) DEFAULT NULL COMMENT '审核意见/打回原因',
    uploader_id  BIGINT       NOT NULL COMMENT '上传人（学生本人或教师代传）',
    deleted      TINYINT      NOT NULL DEFAULT 0,
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_profile_step (profile_id, step_id),
    KEY idx_audit (audit_status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '入党发展材料（图片登记，第 49 课）';

-- ---------- ③ 阶段语义迁移（一次性，用标记表守卫——重跑绝不二次搬运） ----------
-- 旧 4=预备党员 → 新 5=预备教育考察转正；旧 5=正式党员 → 新 6=终态。
-- 【为什么用标记表】"UPDATE stage=6 WHERE stage=5" 第一次跑对，迁移完成后库里合法的"新5(转正考察)"
-- 行会在第二次重跑时被同一条语句误搬——条件迁移并非天然幂等的场景，必须显式记账（第 49 课 G 工包教训）。
CREATE TABLE IF NOT EXISTS ddl_migration_done (
    name      VARCHAR(64) NOT NULL COMMENT '迁移标识',
    done_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '执行时间',
    PRIMARY KEY (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '一次性迁移执行标记（第 49 课引入）';

DROP PROCEDURE IF EXISTS migrate49_stage;
DELIMITER $$
CREATE PROCEDURE migrate49_stage()
BEGIN
    IF NOT EXISTS (SELECT 1 FROM ddl_migration_done WHERE name = 'lesson49_stage_migrate') THEN
        UPDATE party_process SET stage = 6 WHERE stage = 5;   -- 先 5→6 再 4→5，顺序反了会二次搬家
        UPDATE party_process SET stage = 5 WHERE stage = 4;
        INSERT INTO ddl_migration_done (name) VALUES ('lesson49_stage_migrate');
    END IF;
END$$
DELIMITER ;
CALL migrate49_stage();
DROP PROCEDURE IF EXISTS migrate49_stage;
-- 存量 stage_status 归一为 0（进行中）：新语义 0进行/1已提交待审/2已过审推进，旧值仅 0/1 两种，1 视为进行中重走提交
-- 【整改 H-08】必须带独立标记守卫：新语义下 stage_status=1 即「已提交待审」，其 complete_date 必为 NULL，
-- 与谓词完全重合——无守卫重放会把在途待审悄悄打回「进行中」（待审队列清空、学生端解锁）。
DROP PROCEDURE IF EXISTS migrate49_status_normalize;
DELIMITER $
CREATE PROCEDURE migrate49_status_normalize()
BEGIN
    IF NOT EXISTS (SELECT 1 FROM ddl_migration_done WHERE name = 'lesson49_status_normalize') THEN
        UPDATE party_process SET stage_status = 0 WHERE stage_status = 1 AND complete_date IS NULL;
        INSERT INTO ddl_migration_done (name) VALUES ('lesson49_status_normalize');
    END IF;
END$
DELIMITER ;
CALL migrate49_status_normalize();
DROP PROCEDURE IF EXISTS migrate49_status_normalize;

-- ---------- ④ 菜单与权限点 ----------
-- 56 党团管理 → 党员管理（教师页只出入党流程档案）
UPDATE sys_menu SET menu_name = '党员管理' WHERE id = 56;
-- 新菜单：118 团员管理（教师）、119 我的入党、120 我的团员（学生）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
(118, 0, '团员管理',   'C', '/league',    'party:league:list',   6),
(119, 0, '我的入党',   'C', '/my-party',  'party:my:develop',    6),
(120, 0, '我的团员',   'C', '/my-league', 'party:my:league',     6),
(121, 56, '材料上传', 'F', NULL, 'party:material:add',    10),
(122, 56, '材料编辑', 'F', NULL, 'party:material:edit',   11),
(123, 56, '材料删除', 'F', NULL, 'party:material:delete', 12),
(124, 56, '材料审核', 'F', NULL, 'party:material:audit',  13),
(125, 119, '提交阶段审核', 'F', NULL, 'party:process:apply', 1),
(126, 119, '递交入党申请书', 'F', NULL, 'party:apply:submit', 2);

-- 授权矩阵：教师（管理+审核）、学生（本人材料+提交+申请入党）
-- 【整改 M-30】原为无条件 DELETE：重放会清掉此后新建角色的授权且不恢复。
-- 改为「只删本授权矩阵内角色的行」，其他角色的授权一律保留（对齐 lesson20 的自愈式写法）。
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
WHERE rm.menu_id BETWEEN 118 AND 126
  AND r.role_code IN ('admin', 'dean', 'secretary', 'counselor', 'student', 'student_admin');
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r
JOIN sys_menu m ON m.id BETWEEN 118 AND 126
WHERE r.deleted = 0 AND (
      r.role_code = 'admin'
   OR (r.role_code IN ('dean', 'secretary', 'counselor')
       AND m.id IN (118, 121, 122, 123, 124))                       -- 团员管理页 + 材料增删改审
   OR (r.role_code IN ('student', 'student_admin')
       AND m.id IN (119, 120, 121, 122, 123, 125, 126))             -- 我的入党/团员 + 本人材料 + 提交审核 + 申请入党
)
AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);

-- ---------- ⑥ E2E 种子（第 49 课）：张三=入党申请人·阶段1·无材料（两库幂等补齐） ----------
INSERT INTO party_profile (student_id, person_type, profile_type, branch_name, remark, deleted)
SELECT s.id, 2, 1, '计算机学生第一党支部', '第49课E2E种子：入党流程档案', 0
FROM stu_student s
WHERE s.name = '张三' AND s.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM party_profile pp WHERE pp.student_id = s.id AND pp.deleted = 0);

INSERT INTO party_process (student_id, stage, stage_status, enter_date)
SELECT pp.student_id, 1, 0, CURDATE() - INTERVAL 20 DAY
FROM party_profile pp JOIN stu_student s ON s.id = pp.student_id
WHERE s.name = '张三' AND pp.profile_type = 1 AND pp.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM party_process pr2 WHERE pr2.student_id = pp.student_id AND pr2.stage = 1);

	-- ---------- ⑥b 唯一键改造（G 工包前置阻塞修复）：团员档案与入党流程档案并存 ----------
-- 旧 uk_student(student_id) 一学生一行，与"type=1 流程档案 + type=3 团员档案"双档案语义冲突；
-- 升级为按身份类型的复合唯一键（服务层查重随之按类型分口径）。
DROP PROCEDURE IF EXISTS fix49_profile_uk;
DELIMITER $$
BEGIN
    -- 【整改 F2/M-09】旧复合唯一键不含 deleted：软删档案后查询过滤 deleted=0 查不到，
    -- 但唯一键仍占位 → 重新申请必然撞键 400，列表里又看不到档案、无法定位 → 学生永久死锁。
    -- 改为「活跃行唯一」：生成列仅在 deleted=0 时有值，deleted=1 的行生成 NULL（NULL 不参与唯一约束）。
    IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
               AND table_name = 'party_profile' AND index_name = 'uk_student') THEN
        ALTER TABLE party_profile DROP INDEX uk_student;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
               AND table_name = 'party_profile' AND index_name = 'uk_student_type') THEN
        ALTER TABLE party_profile DROP INDEX uk_student_type;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
               AND table_name = 'party_profile' AND index_name = 'uk_user') THEN
        ALTER TABLE party_profile DROP INDEX uk_user;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
               AND table_name = 'party_profile' AND index_name = 'uk_user_type') THEN
        ALTER TABLE party_profile DROP INDEX uk_user_type;
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE()
        AND table_name = 'party_profile' AND column_name = 'uk_student_active') = 0 THEN
        ALTER TABLE party_profile
            ADD COLUMN uk_student_active VARCHAR(64) GENERATED ALWAYS AS
                (IF(deleted = 0 AND student_id IS NOT NULL, CONCAT(student_id, '-', profile_type), NULL)) VIRTUAL,
            ADD UNIQUE KEY uk_student_active (uk_student_active);
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE()
        AND table_name = 'party_profile' AND column_name = 'uk_user_active') = 0 THEN
        ALTER TABLE party_profile
            ADD COLUMN uk_user_active BIGINT GENERATED ALWAYS AS (IF(deleted = 0, user_id, NULL)) VIRTUAL,
            ADD UNIQUE KEY uk_user_active (uk_user_active);
    END IF;
END$$
DELIMITER ;
CALL fix49_profile_uk();
DROP PROCEDURE IF EXISTS fix49_profile_uk;

-- 订正第 49 课初版种子的笔误：person_type 字典是 1教师/2学生（见 lesson34 DDL 注释），
-- 初版把张三写成 1（教师）→ 教师列表身份列显示错乱。凡挂 student_id 的档案一律学生(2)。
UPDATE party_profile SET person_type = 2 WHERE student_id IS NOT NULL AND person_type = 1;
-- 学生档案的 user_id 回填：历史种子/person 改造前数据只挂 student_id，
-- 学生端 my/develop 按登录用户推导必须双挂（先经 stu_student.user_id 桥接）
UPDATE party_profile pp
JOIN stu_student s ON s.id = pp.student_id AND s.deleted = 0 AND s.user_id IS NOT NULL
SET pp.user_id = s.user_id
WHERE pp.user_id IS NULL;

-- ---------- ⑥c 学生侧权限收紧（第 49 课）----------
-- 旧版学生借 menu56(party:profile:list) 复用教师列表接口显示"我的党团"；新语义学生一律走
-- /party/my/develop、/party/my/league（party:my:* 两点已授），列表口只留教师——堵住学生直访 /#/party。
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
WHERE rm.menu_id = 56 AND r.role_code IN ('student', 'student_admin');

-- ---------- ⑦ 自检 ----------
SELECT '步骤总数(期望39)' AS 指标, COUNT(*) AS 值 FROM party_dev_step WHERE deleted = 0
UNION ALL SELECT '阶段分布', GROUP_CONCAT(CONCAT(stage, ':', cnt) ORDER BY stage)
  FROM (SELECT stage, COUNT(*) cnt FROM party_dev_step WHERE deleted = 0 GROUP BY stage) x
UNION ALL SELECT '存量stage=6(正式党员迁移)', COUNT(*) FROM party_process WHERE stage = 6
UNION ALL SELECT '新菜单(118~126)', COUNT(*) FROM sys_menu WHERE id BETWEEN 118 AND 126
UNION ALL SELECT '新授权行(期望38=9+5*3+7*2)', COUNT(*) FROM sys_role_menu WHERE menu_id BETWEEN 118 AND 126;