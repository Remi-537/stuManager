-- 第 25 课：评奖评优 —— 4 张核心表 + 奖项种子 + 权限点（菜单 65~70，衔接综测 64）
-- ============================================================
-- 【设计总纲】一个奖项的一生（业务规则类模块）：
--   建奖项（名额/金额/评选条件）
--     → 发布申报（0草稿→1申报中，窗口期开放）
--     → 学生自荐 / 辅导员推荐（★资格自动校验：跨模块查综测排名、违纪、困难认定）
--     → 学院审核（1/2）→ 学校审定（3/4）
--     → 定名单（★名额竞争：按综测排名取前 N）→ 公示 → 发文生效
-- 关键设计（架构文档 11.6）：
--   ① 资格自动校验——本模块最大亮点：调 assess 查综测排名、调 disc 查未解除处分、
--      调 aid 查困难认定，任一不满足自动拦截（跨模块 Service 协作的典型实战）；
--   ② 名额竞争——按排名取前 quota，落选者状态自动置"未获奖"；
--   ③ 审核记录 insert-only——评奖是审计数据，只增不改不删。
-- ============================================================

-- ── 表 1：award_item 奖项（评优项目）──────────────────────────
-- 一个奖项 = 一次评选活动：名额、金额、学年、申报窗口 + 评选条件（综测/违纪/困难）。
-- 评选条件直接落在奖项行上（而不是另开"条件表"）：条件数量固定且与奖项一对一，
-- 单独建表只会多一次 JOIN——"一对一不必拆表"是建模常识（对比：指标库多对多才拆）。
CREATE TABLE IF NOT EXISTS award_item (
    id                    BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    item_name             VARCHAR(100)  NOT NULL                COMMENT '奖项名称，如 2025-2026学年国家奖学金',
    item_type             TINYINT       NOT NULL                COMMENT '奖项类型：1奖学金 2荣誉称号 3单项奖',
    award_level           TINYINT       NOT NULL                COMMENT '奖项级别：1国家级 2省级 3校级 4院级',
    amount                DECIMAL(10,2) NOT NULL DEFAULT 0.00   COMMENT '奖金金额（荣誉称号=0.00）',
    quota                 INT           NOT NULL                COMMENT '名额（获奖人数上限）',
    academic_year         VARCHAR(20)   NOT NULL                COMMENT '评选学年，如 2025-2026',
    apply_start           DATE          NOT NULL                COMMENT '申报开始日期',
    apply_end             DATE          NOT NULL                COMMENT '申报截止日期',
    assess_scheme_id      BIGINT        DEFAULT NULL            COMMENT '综测方案ID（→assess_scheme.id；NULL=不要求综测排名）',
    max_class_rank        INT           DEFAULT NULL            COMMENT '班级排名要求（≤该值，NULL=不限）',
    max_college_rank      INT           DEFAULT NULL            COMMENT '学院排名要求（≤该值，NULL=不限）',
    require_no_discipline TINYINT       NOT NULL DEFAULT 0      COMMENT '是否要求无未解除处分：0否 1是',
    require_difficulty    TINYINT       NOT NULL DEFAULT 0      COMMENT '是否要求已通过困难认定：0否 1是',
    status                TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0草稿 1申报中 2学院审核中 3学校审定中 4公示中 5已结束 6已取消',
    remark                VARCHAR(500)  DEFAULT NULL            COMMENT '评选说明',
    deleted               TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_year (academic_year),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优奖项表';

-- ── 表 2：award_application 申请/推荐 ─────────────────────────
-- 唯一键 (item_id, student_id)：同一奖项一人只能申请一次（重复申请靠数据库兜底，
-- Service 先查一次给出友好提示，唯一键是最后防线——"先查后插 + 唯一键"双保险）。
CREATE TABLE IF NOT EXISTS award_application (
    id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    item_id      BIGINT        NOT NULL                COMMENT '奖项ID（→award_item.id）',
    student_id   BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    apply_type   TINYINT       NOT NULL DEFAULT 1      COMMENT '申请方式：1自荐 2辅导员推荐',
    reason       VARCHAR(1000) NOT NULL                COMMENT '申请理由 / 推荐意见',
    materials    VARCHAR(500)  DEFAULT NULL            COMMENT '证明材料说明（附件清单/路径）',
    status       TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0待审核 1学院通过 2学院驳回 3学校通过 4学校驳回 5已获奖 6未获奖',
    recommend_by BIGINT        DEFAULT NULL            COMMENT '推荐人用户ID（apply_type=2 时必填）',
    deleted      TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_student (item_id, student_id),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优申请表';

-- ── 表 3：award_review 审核记录（insert-only）─────────────────
-- 通用评审表模式（与 aid_review 同源）：只插入、不更新、不删除——审核意见是审计证据。
-- review_level 区分学院/学校两级；同一申请最多两条（每级一条，由 Service 状态机保证）。
CREATE TABLE IF NOT EXISTS award_review (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    application_id BIGINT       NOT NULL                COMMENT '申请ID（→award_application.id）',
    review_level   TINYINT      NOT NULL                COMMENT '审核层级：1学院 2学校',
    reviewer_id    BIGINT       NOT NULL                COMMENT '审核人用户ID（→sys_user.id，审计）',
    result         TINYINT      NOT NULL                COMMENT '审核结论：1通过 2驳回',
    opinion        VARCHAR(500) DEFAULT NULL            COMMENT '审核意见',
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_application (application_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优审核记录表';

-- ── 表 4：award_result 获奖结果（含公示/发文）─────────────────
-- rank_no = 项目内名次（名额竞争的产物，1~quota）；status 由公示/发文动作推进。
-- 落选者不写本表——结果表只记"获奖者"，落选在申请状态里体现（5已获奖/6未获奖）。
CREATE TABLE IF NOT EXISTS award_result (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    item_id         BIGINT       NOT NULL                COMMENT '奖项ID（→award_item.id）',
    application_id  BIGINT       NOT NULL                COMMENT '申请ID（→award_application.id）',
    student_id      BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id，冗余便于查询）',
    rank_no         INT          NOT NULL                COMMENT '项目内获奖名次（1~名额，名额竞争的排序键）',
    status          TINYINT      NOT NULL DEFAULT 0      COMMENT '状态机：0待公示 1公示中 2已生效',
    publicize_start DATE         DEFAULT NULL            COMMENT '公示开始日期',
    publicize_end   DATE         DEFAULT NULL            COMMENT '公示结束日期',
    doc_no          VARCHAR(100) DEFAULT NULL            COMMENT '发文号（生效时回填，如 校学字〔2026〕8号）',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_student (item_id, student_id),
    KEY idx_item (item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优结果表';

-- ============================================================
-- 奖项种子：3 个典型奖项，覆盖三条资格校验线
--   1 国家奖学金   → 要求无未解除处分（违纪线）
--   2 校级三好学生 → 要求无未解除处分（荣誉称号，金额 0）
--   3 国家励志奖学金 → 要求无处分 + 已通过困难认定（困难认定线）
-- 综测排名线（assess_scheme_id/max_*_rank）留空，由老师按当年方案在界面配置——
-- 种子写死方案 id 会引用不存在的方案，导致所有申请被"无综测结果"拦截。
-- ============================================================
INSERT IGNORE INTO award_item
    (id, item_name, item_type, award_level, amount, quota, academic_year, apply_start, apply_end,
     assess_scheme_id, max_class_rank, max_college_rank, require_no_discipline, require_difficulty,
     status, remark)
VALUES
    (1, '2025-2026学年国家奖学金', 1, 1, 8000.00, 2, '2025-2026', '2026-09-01', '2026-10-31',
     NULL, NULL, NULL, 1, 0, 1, '要求学年内无未解除处分；综测排名要求由学院按当年方案配置'),
    (2, '2025-2026学年校级三好学生', 2, 3, 0.00, 5, '2025-2026', '2026-09-01', '2026-10-31',
     NULL, NULL, NULL, 1, 0, 1, '德智体美劳全面发展，无未解除处分'),
    (3, '2025-2026学年国家励志奖学金', 1, 1, 5000.00, 3, '2025-2026', '2026-09-01', '2026-10-31',
     NULL, NULL, NULL, 1, 1, 1, '品学兼优且家庭经济困难（需已通过困难认定）');

-- ============================================================
-- 权限点种子（显式 id 65~70，衔接综测 59~64）
-- 65 奖项列表（页面入口） 66 奖项管理（建/编辑/发布/流转）
-- 67 申请推荐（学生自荐 / 辅导员推荐） 68 审核（学院/学校两级）
-- 69 结果查看（按数据范围） 70 结果发布（定名单/公示/发文）
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (65, 0, '评奖评优', 'C', '/award', 'award:item:list', 7),
    (66, 65, '奖项管理', 'F', NULL, 'award:item:manage', 1),
    (67, 65, '申请推荐', 'F', NULL, 'award:apply:add', 2),
    (68, 65, '审核', 'F', NULL, 'award:review:handle', 3),
    (69, 65, '结果查询', 'F', NULL, 'award:result:list', 4),
    (70, 65, '结果发布', 'F', NULL, 'award:result:publish', 5);

-- 自愈式授权（先删范围内不合规则的旧授权，再按规则重建——第 21~22 课定稿口径）
-- dean 全量（业务第二高）；secretary 本院审核线；counselor 推荐+查结果；student 自荐+查本人结果。
-- admin 由第 24 课"系统最高权限"口径统一授权（本文件末尾单独补一条，避免依赖执行顺序）。
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 65 AND 70
  AND NOT (
       (r.role_code = 'dean'      AND m.id BETWEEN 65 AND 70)
    OR (r.role_code = 'secretary' AND m.id IN (65, 68, 69, 70))
    OR (r.role_code = 'counselor' AND m.id IN (65, 67, 69))
    OR (r.role_code = 'student'   AND m.id IN (65, 67, 69))
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 65 AND 70
  AND (
       (r.role_code = 'dean'      AND m.id BETWEEN 65 AND 70)
    OR (r.role_code = 'secretary' AND m.id IN (65, 68, 69, 70))
    OR (r.role_code = 'counselor' AND m.id IN (65, 67, 69))
    OR (r.role_code = 'student'   AND m.id IN (65, 67, 69))
  );

-- admin 系统最高权限（第 24 课口径的增量补齐：新模块菜单发布后必须同步给 admin）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND m.id BETWEEN 65 AND 70;
