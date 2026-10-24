-- 第 32 课：活动管理模块（学生管理员的第一个"管理权限"）
-- ============================================================
-- 需求（用户口径，见 docs/03 后续计划）：
--   学生可浏览并报名活动；学生管理员在"与学生完全同权"的基线上，
--   额外获得活动管理权限（创建/发布/编辑/取消/名单）。
--
-- 本脚本做三件事：
--   ① 建两张表：act_activity（活动）、act_signup（报名）
--   ② 种 4 个菜单权限点（82~85，接着现有最大 id=81 往下编）
--   ③ 授权：student 只看+报名；student_admin 追加管理权；admin 全通
--
-- 幂等：建表用 IF NOT EXISTS，菜单/授权用 INSERT IGNORE，可重复执行。
-- ============================================================

-- ---------------------------------------------------------------------------
-- ① 活动主表
-- ---------------------------------------------------------------------------
-- 设计要点（对照 AidFundItem 那张表体会差异）：
--   · status 是状态机（0草稿 1报名中 2报名结束 3进行中 4已结束 5已取消），
--     合法流转由 Java 枚举 ActActivityStatus 的转移表声明，SQL 不参与判断；
--   · signup_count 是"冗余计数"：报名/取消时在同一事务里 +1 / -1。
--     为什么不每次 COUNT(*)？——列表页要显示"已报 12/50"，逐行 COUNT 会 N+1；
--     冗余计数的代价是必须保证一致性（本课的重点之一）；
--   · capacity = 0 表示不限名额（与 AidFundItem.quota 同口径）。
CREATE TABLE IF NOT EXISTS act_activity (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    title           VARCHAR(100) NOT NULL                COMMENT '活动标题',
    category        TINYINT      NOT NULL DEFAULT 1      COMMENT '活动类别：1文体艺术 2学术创新 3实习创业 4道德修养 5技能培训 6身心发展 7社会工作 8志愿服务 9其它（ActCategory 枚举）',
    content         TEXT         DEFAULT NULL            COMMENT '活动详情',
    location        VARCHAR(100) DEFAULT NULL            COMMENT '活动地点',
    start_time      DATETIME     NOT NULL                COMMENT '活动开始时间',
    end_time        DATETIME     NOT NULL                COMMENT '活动结束时间',
    signup_deadline DATETIME     NOT NULL                COMMENT '报名截止时间（须早于开始时间）',
    capacity        INT          NOT NULL DEFAULT 0      COMMENT '名额上限，0=不限',
    signup_count    INT          NOT NULL DEFAULT 0      COMMENT '已报名人数（冗余计数，事务内维护）',
    status          TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0草稿 1报名中 2报名结束 3进行中 4已结束 5已取消（ActActivityStatus 枚举）',
    publisher_id    BIGINT       NOT NULL                COMMENT '发布人（sys_user.id）',
    remark          VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted         TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    KEY idx_status_start (status, start_time),
    KEY idx_publisher (publisher_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生活动';

-- ---------------------------------------------------------------------------
-- ② 报名表
-- ---------------------------------------------------------------------------
-- 设计要点：
--   · UNIQUE KEY uk_activity_student：同一活动同一学生只能有一条记录。
--     这是"防重复报名"的**最后一道闸门**——并发下 Service 的"先查后插"会双双通过，
--     只有数据库唯一键能兜住（第 10 课建档撞 uk_username 的同款套路）；
--   · status：1已报名 2已取消 3已签到（取消不删行，保留痕迹，方便统计与恢复）；
--   · student_id 指向 stu_student.id（学生档案），不是 sys_user.id —— 与全项目口径一致。
CREATE TABLE IF NOT EXISTS act_signup (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id  BIGINT       NOT NULL                COMMENT '活动 ID',
    student_id   BIGINT       NOT NULL                COMMENT '学生档案 ID（stu_student.id）',
    status       TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：1已报名 2已取消 3已签到（ActSignupStatus 枚举）',
    remark       VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    signup_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报名时间',
    cancel_time  DATETIME     DEFAULT NULL            COMMENT '取消时间',
    deleted      TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_activity_student (activity_id, student_id),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动报名';

-- ---------------------------------------------------------------------------
-- ③ 菜单权限点（82~85）
-- ---------------------------------------------------------------------------
-- 82 活动管理（C 菜单）：进列表页；学生/学生管理员/管理岗都能看
-- 83 活动维护（F 按钮）：创建/发布/编辑/取消/删除——只有学生管理员 + admin
-- 84 报名名单（F 按钮）：看某活动的报名名单——只有学生管理员 + admin
-- 85 我的活动（C 菜单）：学生侧入口（我的报名/取消报名）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (82, 0,  '活动管理', 'C', '/activity',    'activity:list',        6),
    (83, 82, '活动维护', 'F', NULL,           'activity:manage',      1),
    (84, 82, '报名名单', 'F', NULL,           'activity:signup:list', 2),
    (85, 0,  '我的活动', 'C', '/my-activity', 'activity:signup',      7);

-- ---------------------------------------------------------------------------
-- ④ 授权
-- ---------------------------------------------------------------------------
-- student：活动列表 + 我的活动（报名/取消/查看本人报名）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND r.role_code = 'student' AND m.id IN (82, 85);

-- student_admin：在"与学生同权"的基线上，追加 83（维护）与 84（名单）
--   ⚠️ 注意：student_admin 的基线菜单由 lesson29-stuadmin-as-student.sql 复制自 student，
--   本脚本只追加"多出来的"两个按钮权限，不动基线（用户口径：不动基线）。
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND r.role_code = 'student_admin' AND m.id IN (82, 83, 84, 85);

-- 管理岗（dean/secretary/counselor）：只读浏览活动列表
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND r.role_code IN ('dean', 'secretary', 'counselor') AND m.id = 82;

-- admin：系统最高权限，四个都拿
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND m.id IN (82, 83, 84, 85);

-- ---------------------------------------------------------------------------
-- ⑤ 校验（执行后应看到各角色的活动权限点）
-- ---------------------------------------------------------------------------
SELECT r.role_code, GROUP_CONCAT(m.perms ORDER BY m.id) activity_perms
FROM sys_role r
JOIN sys_role_menu rm ON rm.role_id = r.id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.perms LIKE 'activity:%'
GROUP BY r.role_code;
