-- 第 35 课：社团与学生会（组织地基）
-- ============================================================
-- 需求口径（完整设计见 docs/13-社团与学生会模块设计方案.md）：
--   · 统一组织模型 org_unit（1社团 2学生会，parent_id 自关联表达"学生会→部门"）；
--   · 成员表 org_member：身份存业务表——绝不给每个社团建系统角色（100 个社团 = 100 个角色）；
--   · 身份只存"正/副"rank，不存称谓：部长 ≡ 负责人（同为正职），权限判定只认 1/2/3；
--     正职可多人（学生会主席团 3 人）；一人管几个部门 = 成员表多行；
--   · 除团委书记（老师）外全部是学生：团委书记 = secretary 角色账号（审批人）+ 学生会 advisor，
--     不进 org_member（成员表 student_id 指向 stu_student，教师没有学生档案）；
--   · 成立/解散走审批：org_apply 单级审批一张表，审批人 = 院团委（secretary），admin 系统兜底。
-- 本脚本五段（全部幂等，可重复执行）：
--   ① 建表  ② 菜单 86~92 + 角色 club_leader  ③ clubleader 账号/档案/负责人绑定
--   ④ 授权  ⑤ 业务种子  ⑥ 末尾校验
-- 说明：sys_role_menu 上有唯一键 uk_role_menu(role_id, menu_id)（见 init.sql 建表段），
--       所以 INSERT IGNORE 本身就能防重；下面的授权语句额外写了 NOT EXISTS，属显式防重（非必需，便于阅读）。
-- ============================================================

-- ---------------------------------------------------------------------------
-- ① 建表
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS org_unit (
    id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    unit_code         VARCHAR(50)  NOT NULL                COMMENT '组织编号（唯一，如 CLUB_CS/SU_ORG/SU_ORG_PROP）',
    unit_name         VARCHAR(100) NOT NULL                COMMENT '组织名称',
    unit_type         TINYINT      NOT NULL                COMMENT '类型：1社团 2学生会（含其部门）（OrgUnitType 枚举）',
    parent_id         BIGINT       NOT NULL DEFAULT 0      COMMENT '上级组织 ID，0=顶层；学生会部门指向所属学生会',
    college_id        BIGINT       NOT NULL                COMMENT '挂靠学院 ID（edu_college.id，院级口径下必填）',
    advisor           VARCHAR(50)  DEFAULT NULL            COMMENT '指导老师（团委书记/指导老师，教师，可空）',
    description       VARCHAR(500) DEFAULT NULL            COMMENT '组织简介',
    founded_date      DATE         DEFAULT NULL            COMMENT '成立日期',
    status            TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：1正常 2已解散（OrgUnitStatus 枚举）',
    sort              INT          NOT NULL DEFAULT 0      COMMENT '排序号',
    create_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted           TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_unit_code (unit_code),
    KEY idx_parent (parent_id),
    KEY idx_college (college_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生组织（社团/学生会）';
-- 注：负责人不设单列——学生会主席团 3 人（正职可多人），
--     负责人/团委副书记从 org_member（member_role IN (1,3)）推导，避免维护第二份事实。

-- 设计要点：uk_unit_student 是"防重复入社"的最后一道闸门——并发下 Service 的"先查后插"
-- 会双双通过，只有数据库唯一键能兜住（与 act_signup 的 uk_activity_student 同款套路）。
CREATE TABLE IF NOT EXISTS org_member (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    unit_id     BIGINT       NOT NULL                COMMENT '组织 ID（org_unit.id）',
    student_id  BIGINT       NOT NULL                COMMENT '学生档案 ID（stu_student.id，与全项目口径一致，不是 sys_user.id）',
    member_role TINYINT      NOT NULL DEFAULT 5      COMMENT '身份：1正职(主席/部长/负责人/社长,可多人) 2副职 3团委副书记 4干事 5成员（OrgMemberRole 枚举）',
    join_date   DATE         DEFAULT NULL            COMMENT '加入日期',
    quit_date   DATE         DEFAULT NULL            COMMENT '退出日期（在册时为空）',
    status      TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：1在册 2已退出（OrgMemberStatus 枚举）',
    remark      VARCHAR(255) DEFAULT NULL            COMMENT '备注（可记具体称谓，如"宣传部部长"）',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted     TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_unit_student (unit_id, student_id),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='组织成员';

-- 单级审批一张表：status + 审批人 + 意见直接放主表（对照 leave_apply+leave_approve 体会差异）
CREATE TABLE IF NOT EXISTS org_apply (
    id                   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    apply_type           TINYINT      NOT NULL                COMMENT '申请类型：1成立 2解散（OrgApplyType 枚举）',
    target_unit_id       BIGINT       DEFAULT NULL            COMMENT '解散时必填：要解散的组织 ID',
    applicant_student_id BIGINT       NOT NULL                COMMENT '申请人学生档案 ID（stu_student.id）',
    unit_type            TINYINT      DEFAULT NULL            COMMENT '成立时必填：1社团 2学生会',
    unit_name            VARCHAR(100) DEFAULT NULL            COMMENT '成立时的组织名称',
    parent_id            BIGINT       DEFAULT NULL            COMMENT '成立"部门"时指向所属学生会 ID',
    college_id           BIGINT       NOT NULL                COMMENT '归属学院 ID（由申请人档案推导，服务端落库，前端不传）',
    advisor              VARCHAR(50)  DEFAULT NULL            COMMENT '指导老师',
    reason               VARCHAR(500) DEFAULT NULL            COMMENT '申请理由',
    status               TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0待审批 1通过 2驳回 3撤回（OrgApplyStatus 枚举）',
    reviewer_id          BIGINT       DEFAULT NULL            COMMENT '审批人（sys_user.id，教师=团委书记口径）',
    review_opinion       VARCHAR(255) DEFAULT NULL            COMMENT '审批意见（驳回时必填）',
    review_time          DATETIME     DEFAULT NULL            COMMENT '审批时间',
    apply_time           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    create_time          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted              TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    KEY idx_status_college (status, college_id),
    KEY idx_applicant (applicant_student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='组织成立/解散申请';

-- 入社/任职申请（第 35 课补充口径）：
--   · 普通学生可报名加入组织（可选部门）→ 该组织管理身份（正职/副职/团委副书记）或院级审批；
--   · 在册成员可申请任职（正职/副职/团委副书记）→ 该组织正职/团委副书记或院级审批（人事是建制）。
--   两类申请共用一张表，apply_type 区分；审批 UPDATE 带 status=0 前置条件防并发双击。
CREATE TABLE IF NOT EXISTS org_member_apply (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    apply_type     TINYINT      NOT NULL                COMMENT '申请类型：1入社 2任职（OrgMemberApplyType 枚举）',
    unit_id        BIGINT       NOT NULL                COMMENT '目标组织 ID（org_unit.id）',
    student_id     BIGINT       NOT NULL                COMMENT '申请人学生档案 ID（stu_student.id）',
    target_role    TINYINT      DEFAULT NULL            COMMENT '任职申请必填：1正职 2副职 3团委副书记',
    reason         VARCHAR(500) DEFAULT NULL            COMMENT '申请理由',
    status         TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0待审批 1通过 2驳回（OrgApplyStatus 枚举）',
    reviewer_id    BIGINT       DEFAULT NULL            COMMENT '审批人（sys_user.id）',
    review_opinion VARCHAR(255) DEFAULT NULL            COMMENT '审批意见（驳回时必填）',
    review_time    DATETIME     DEFAULT NULL            COMMENT '审批时间',
    apply_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted        TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    KEY idx_unit_status (unit_id, status),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='入社/任职申请';

-- ---------------------------------------------------------------------------
-- ② 菜单 86~92（接现有 max=85；93 活动审批留给第 37 课）
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (86, 0,  '社团与学生会', 'C', '/org',    'org:list',           8),
    (87, 86, '组织维护',     'F', NULL,      'org:manage',         1),
    (88, 86, '成员名单',     'F', NULL,      'org:member:list',    2),
    (89, 86, '成员维护',     'F', NULL,      'org:member:manage',  3),
    (90, 0,  '我的组织',     'C', '/my-org', 'org:my',             9),
    (91, 86, '组织申请',     'F', NULL,      'org:apply',          4),
    (92, 86, '组织审批',     'F', NULL,      'org:approve',        5);

-- 新角色：社团负责人（功能权限由角色给，数据范围由 org_member 给——身份不是角色）
-- sys_role.role_code 有唯一键 → INSERT IGNORE 天然幂等；不写死 id（角色 id 可能漂移，教训见踩坑 7）
INSERT IGNORE INTO sys_role (role_code, role_name, sort, status, deleted, remark)
VALUES ('club_leader', '社团负责人', 5, 0, 0,
        '社团/学生会负责人：管本组织的事务；数据范围由 org_member.member_role 决定（第 35 课）');

-- ---------------------------------------------------------------------------
-- ③ clubleader 账号 / 学生档案 / 负责人绑定
--    ★ 关键集成点：组织数据范围解析链 = sys_user(登录) → stu_student(档案,按 user_id)
--      → org_member.student_id → unit_id。只建账号不建档案，findByUserId 返回 null，
--      负责人的"本组织"范围恒为空（管理端什么都看不到，E2E 会整片红）。
-- ---------------------------------------------------------------------------
-- 账号（复制 admin 的 BCrypt 密文，SQL 生成不了 BCrypt——lesson28 同款技巧；user_type=2 与 zhangsan 一致=学生账号）
INSERT IGNORE INTO sys_user (username, password, real_name, status, user_type, college_id, phone, create_time)
SELECT 'clubleader', password, '测试社团负责人', 0, 2, 1, '13800000004', NOW()
FROM sys_user WHERE username = 'admin';

-- 角色绑定（覆盖式：先删后插，保证脚本可重放）
DELETE ur FROM sys_user_role ur
JOIN sys_user u ON u.id = ur.user_id
WHERE u.username = 'clubleader';
INSERT INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM sys_user u, sys_role r
WHERE u.username = 'clubleader' AND r.role_code = 'club_leader';

-- 学生档案（uk_user_id 保证一个账号只有一条；class 1 = 计算机学院 软件工程1班；status 0=在读）
INSERT IGNORE INTO stu_student (user_id, name, gender, class_id, enroll_year, status, deleted)
SELECT u.id, '测试社团负责人', 1, 1, '2025', 0, 0
FROM sys_user u WHERE u.username = 'clubleader';

-- ---------------------------------------------------------------------------
-- ④ 授权（7 角色矩阵，见 docs/13 第 7.2 节）
--    sys_role_menu 没有唯一键 → 用 NOT EXISTS 防重，才能做到"脚本可重复执行"
-- ---------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id
FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 86 AND 92
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id)
  AND (
       (r.role_code = 'admin'         AND m.id IN (86, 87, 88, 89, 90, 91, 92))
    OR (r.role_code = 'dean'          AND m.id IN (86, 87, 88, 89, 92))
    OR (r.role_code = 'secretary'     AND m.id IN (86, 87, 88, 89, 92))
    OR (r.role_code = 'counselor'     AND m.id IN (86, 88))
    OR (r.role_code = 'student_admin' AND m.id IN (86, 87, 88, 89, 90, 91))
    OR (r.role_code = 'student'       AND m.id IN (86, 90, 91))
    OR (r.role_code = 'club_leader'   AND m.id IN (86, 87, 88, 89, 90, 91))
  );

-- ---------------------------------------------------------------------------
-- ⑤ 业务种子：1 个学生会（主席团 3 人 + 团委副书记）+ 2 个部门（部长+副部长 / 负责人）+ 2 个社团
--    现有学生：张三(zhangsan)、李四(lisi)；另种 4 个测试学生 stux1~stux4（学生账号 user_type=2）
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO org_unit (unit_code, unit_name, unit_type, parent_id, college_id, advisor, founded_date, status, sort)
VALUES ('SU_CS', '计算机学院学生会', 2, 0, 1, '周书记', '2024-09-01', 1, 1);

-- 自关联插入：MySQL 不允许 INSERT 的子查询直接引用同一张表，用派生表包一层
INSERT IGNORE INTO org_unit (unit_code, unit_name, unit_type, parent_id, college_id, advisor, founded_date, status, sort)
SELECT 'SU_CS_ORG', '组织部', 2,
       (SELECT p.id FROM (SELECT id FROM org_unit WHERE unit_code = 'SU_CS') p),
       1, '周书记', '2024-09-01', 1, 1;

INSERT IGNORE INTO org_unit (unit_code, unit_name, unit_type, parent_id, college_id, advisor, founded_date, status, sort)
SELECT 'SU_CS_PUB', '宣传部', 2,
       (SELECT p.id FROM (SELECT id FROM org_unit WHERE unit_code = 'SU_CS') p),
       1, '周书记', '2024-09-01', 1, 2;

INSERT IGNORE INTO org_unit (unit_code, unit_name, unit_type, parent_id, college_id, advisor, founded_date, status, sort)
VALUES ('CLUB_CS', '计算机协会', 1, 0, 1, '张老师', '2023-09-01', 1, 3);

INSERT IGNORE INTO org_unit (unit_code, unit_name, unit_type, parent_id, college_id, advisor, founded_date, status, sort)
VALUES ('CLUB_BASKETBALL', '篮球社', 1, 0, 1, '赵老师', '2024-03-01', 1, 4);

-- 4 个种子学生（主席团/部长/副部长用；学生账号 user_type=2，档案挂班 1）
INSERT IGNORE INTO sys_user (username, password, real_name, status, user_type, college_id, phone, create_time)
SELECT 'stux1', password, '王小明', 0, 2, 1, '13800000101', NOW() FROM sys_user WHERE username = 'admin';
INSERT IGNORE INTO sys_user (username, password, real_name, status, user_type, college_id, phone, create_time)
SELECT 'stux2', password, '刘洋', 0, 2, 1, '13800000102', NOW() FROM sys_user WHERE username = 'admin';
INSERT IGNORE INTO sys_user (username, password, real_name, status, user_type, college_id, phone, create_time)
SELECT 'stux3', password, '陈静', 0, 2, 1, '13800000103', NOW() FROM sys_user WHERE username = 'admin';
INSERT IGNORE INTO sys_user (username, password, real_name, status, user_type, college_id, phone, create_time)
SELECT 'stux4', password, '赵蕾', 0, 2, 1, '13800000104', NOW() FROM sys_user WHERE username = 'admin';

INSERT IGNORE INTO stu_student (user_id, name, gender, class_id, enroll_year, status, deleted)
SELECT u.id, u.real_name, 1, 1, '2024', 0, 0
FROM sys_user u WHERE u.username IN ('stux1', 'stux2', 'stux3', 'stux4');

-- 【第 36 课补】zhangsan / lisi 的学生档案：
--   init.sql 只建了登录账号、没建 stu_student 档案行（历史缺口），
--   而下面的成员种子是按 user_id JOIN 档案表的 —— 档案缺失会让成员种子**静默少插几行**
--   （全新库上表现为"计算机协会只有社长、学生会主席团少一人、宣传部没有负责人"）。
--   这里补上，保证空库种子完整；开发库已有档案时 INSERT IGNORE 自动跳过（uk_user_id）。
INSERT IGNORE INTO stu_student (user_id, name, gender, class_id, enroll_year, status, deleted)
SELECT u.id, u.real_name, 1, 1, '2024', 0, 0
FROM sys_user u WHERE u.username = 'zhangsan';

INSERT IGNORE INTO stu_student (user_id, name, gender, class_id, enroll_year, status, deleted)
SELECT u.id, u.real_name, 2, 2, '2024', 0, 0
FROM sys_user u WHERE u.username = 'lisi';

-- 种子学生补学号（user_no 可空是合法状态，但导出/列表展示需要；uk_user_no 幂等）
UPDATE sys_user SET user_no = 'STUX000' WHERE username = 'clubleader' AND (user_no IS NULL OR user_no = '');
UPDATE sys_user SET user_no = 'STUX001' WHERE username = 'stux1' AND (user_no IS NULL OR user_no = '');
UPDATE sys_user SET user_no = 'STUX002' WHERE username = 'stux2' AND (user_no IS NULL OR user_no = '');
UPDATE sys_user SET user_no = 'STUX003' WHERE username = 'stux3' AND (user_no IS NULL OR user_no = '');
UPDATE sys_user SET user_no = 'STUX004' WHERE username = 'stux4' AND (user_no IS NULL OR user_no = '');

-- 成员（uk_unit_student 幂等；身份 1正职 2副职 3团委副书记 4干事 5成员）
-- 学生会主席团 3 人（正职可多人——用户口径"三个主席"）
INSERT IGNORE INTO org_member (unit_id, student_id, member_role, join_date, status)
SELECT t.id, s.id, 1, '2024-09-01', 1
FROM org_unit t JOIN stu_student s ON s.user_id = (SELECT id FROM sys_user WHERE username = 'zhangsan')
WHERE t.unit_code = 'SU_CS';
INSERT IGNORE INTO org_member (unit_id, student_id, member_role, join_date, status)
SELECT t.id, s.id, 1, '2024-09-01', 1
FROM org_unit t JOIN stu_student s ON s.user_id = (SELECT id FROM sys_user WHERE username = 'stux1')
WHERE t.unit_code = 'SU_CS';
INSERT IGNORE INTO org_member (unit_id, student_id, member_role, join_date, status)
SELECT t.id, s.id, 1, '2024-09-01', 1
FROM org_unit t JOIN stu_student s ON s.user_id = (SELECT id FROM sys_user WHERE username = 'stux2')
WHERE t.unit_code = 'SU_CS';

-- 团委副书记（学生，仅学生会用；按正职级对待）
INSERT IGNORE INTO org_member (unit_id, student_id, member_role, join_date, status)
SELECT t.id, s.id, 3, '2024-09-01', 1
FROM org_unit t JOIN stu_student s ON s.user_id = (SELECT id FROM sys_user WHERE username = 'lisi')
WHERE t.unit_code = 'SU_CS';

-- 组织部：部长（正职）+ 副部长（副职）——演示"权限分正副"
INSERT IGNORE INTO org_member (unit_id, student_id, member_role, join_date, status)
SELECT t.id, s.id, 1, '2024-10-01', 1
FROM org_unit t JOIN stu_student s ON s.user_id = (SELECT id FROM sys_user WHERE username = 'stux3')
WHERE t.unit_code = 'SU_CS_ORG';
INSERT IGNORE INTO org_member (unit_id, student_id, member_role, join_date, status)
SELECT t.id, s.id, 2, '2024-10-01', 1
FROM org_unit t JOIN stu_student s ON s.user_id = (SELECT id FROM sys_user WHERE username = 'stux4')
WHERE t.unit_code = 'SU_CS_ORG';

-- 宣传部：只有"负责人"（称谓不同、rank 相同）——由团委副书记兼任，演示"一人管几个部门 = 成员表多行"
INSERT IGNORE INTO org_member (unit_id, student_id, member_role, join_date, status)
SELECT t.id, s.id, 1, '2024-10-01', 1
FROM org_unit t JOIN stu_student s ON s.user_id = (SELECT id FROM sys_user WHERE username = 'lisi')
WHERE t.unit_code = 'SU_CS_PUB';

-- 计算机协会：社长 = clubleader（先删后插，可重放）+ 成员 = 张三
DELETE m FROM org_member m
JOIN org_unit t ON t.id = m.unit_id
WHERE t.unit_code = 'CLUB_CS' AND m.member_role = 1;
INSERT INTO org_member (unit_id, student_id, member_role, join_date, status)
SELECT t.id, s.id, 1, '2026-09-01', 1
FROM org_unit t
JOIN stu_student s ON s.user_id = (SELECT id FROM sys_user WHERE username = 'clubleader')
WHERE t.unit_code = 'CLUB_CS';

INSERT IGNORE INTO org_member (unit_id, student_id, member_role, join_date, status)
SELECT t.id, s.id, 5, '2026-09-01', 1
FROM org_unit t JOIN stu_student s ON s.user_id = (SELECT id FROM sys_user WHERE username = 'zhangsan')
WHERE t.unit_code = 'CLUB_CS';
-- 篮球社：故意留空（演示"无成员组织"的界面与接口表现）

-- 为所有担任正职/副职/团委副书记的学生账号补绑 club_leader 系统角色（功能权限由角色给；
-- 一人任多个管理身份时 JOIN 会产生重复行 → 必须 DISTINCT；
-- sys_user_role 有 uk_user_role 唯一键，NOT EXISTS + DISTINCT 双保险）
INSERT INTO sys_user_role (user_id, role_id)
SELECT DISTINCT u.id, r.id
FROM sys_user u
JOIN stu_student s ON s.user_id = u.id
JOIN org_member m ON m.student_id = s.id AND m.status = 1 AND m.deleted = 0 AND m.member_role IN (1, 2, 3)
JOIN sys_role r ON r.role_code = 'club_leader'
WHERE NOT EXISTS (SELECT 1 FROM sys_user_role ur WHERE ur.user_id = u.id AND ur.role_id = r.id);

-- ---------------------------------------------------------------------------
-- ⑥ 校验（执行后逐条核对）
-- ---------------------------------------------------------------------------
-- 6.1 各角色的组织权限点
SELECT r.role_code, GROUP_CONCAT(m.perms ORDER BY m.id) org_perms
FROM sys_role r
JOIN sys_role_menu rm ON rm.role_id = r.id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.perms LIKE 'org:%'
GROUP BY r.role_code;

-- 6.2 菜单 id 已推进到 92
SELECT MAX(id) AS max_menu_id FROM sys_menu;

-- 6.3 组织总览（leaders = 正职 + 团委副书记，从成员表推导，GROUP_CONCAT 拼接）
SELECT t.id, t.unit_code, t.unit_name, t.unit_type, p.unit_name AS parent_name,
       GROUP_CONCAT(DISTINCT CASE WHEN m.member_role IN (1, 3) THEN s.name END ORDER BY s.id) AS leaders,
       COUNT(m.id) AS active_members
FROM org_unit t
LEFT JOIN org_member m ON m.unit_id = t.id AND m.status = 1 AND m.deleted = 0
LEFT JOIN stu_student s ON s.id = m.student_id
LEFT JOIN org_unit p ON p.id = t.parent_id
WHERE t.deleted = 0
GROUP BY t.id, t.unit_code, t.unit_name, t.unit_type, p.unit_name
ORDER BY t.sort, t.id;

-- 6.4 在册成员明细（role_text 人工核对身份分布）
SELECT t.unit_code, t.unit_name, s.name AS student_name, m.member_role,
       CASE m.member_role WHEN 1 THEN '正职' WHEN 2 THEN '副职' WHEN 3 THEN '团委副书记'
                          WHEN 4 THEN '干事' WHEN 5 THEN '成员' END AS role_text
FROM org_member m
JOIN org_unit t ON t.id = m.unit_id
JOIN stu_student s ON s.id = m.student_id
WHERE m.deleted = 0 AND m.status = 1
ORDER BY t.sort, t.id, m.member_role;

-- 6.5 clubleader 的登录链路（档案必须存在，否则数据范围解析断链）
SELECT u.username, u.user_type, s.id AS student_id, s.class_id, GROUP_CONCAT(r.role_code) roles
FROM sys_user u
LEFT JOIN stu_student s ON s.user_id = u.id
LEFT JOIN sys_user_role ur ON ur.user_id = u.id
LEFT JOIN sys_role r ON r.id = ur.role_id
WHERE u.username = 'clubleader'
GROUP BY u.id, u.username, u.user_type, s.id, s.class_id;

-- 6.6 各学生账号的系统角色（担任正职/副职/团委副书记的都应有 club_leader）
SELECT u.username, s.name, GROUP_CONCAT(r.role_code) roles
FROM sys_user u
JOIN stu_student s ON s.user_id = u.id
LEFT JOIN sys_user_role ur ON ur.user_id = u.id
LEFT JOIN sys_role r ON r.id = ur.role_id
WHERE u.username IN ('zhangsan', 'lisi', 'clubleader', 'stux1', 'stux2', 'stux3', 'stux4')
GROUP BY u.id, u.username, s.name;
