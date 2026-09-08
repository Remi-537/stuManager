-- 第 23 课：综合素质测评 —— 5 张核心表 + 指标种子 + 权限点（菜单 59~64，衔接党团 58）
-- ============================================================
-- 【设计总纲】综测的一生：
--   指标库（树形两层，全学年复用）
--     → 方案（选定叶子指标 + 配权重，多方案互不影响）
--     → 打分（自评/班评/辅导员评三类评分人，窗口期内可改）
--     → 计算（截止后：指标得分=三类平均；总分=Σ(得分×权重/100)；班/院排名同分并列）
--     → 发布/公示（结果对 学生 可见）
-- 关键设计（架构文档 11.3）：
--   权重放中间表带属性；计算全用 BigDecimal；锁定后禁止改分；
--   批量计算事务包裹，中途失败整体回滚。
-- ============================================================

-- ── 表 1：assess_indicator 测评指标（树形两层）─────────────────
-- 一级=维度（parent_id=0，仅分组展示）；二级=叶子（打分对象，max_score 生效）。
-- 多学年复用同一指标库；方案通过中间表"选指标+配权重"，与指标本身解耦。
CREATE TABLE IF NOT EXISTS assess_indicator (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    parent_id   BIGINT       NOT NULL DEFAULT 0      COMMENT '父指标ID（0=一级维度）',
    name        VARCHAR(100) NOT NULL                COMMENT '指标名称',
    code        VARCHAR(50)  NOT NULL                COMMENT '指标编码（唯一，如 IDEO-11）',
    level       TINYINT      NOT NULL                COMMENT '层级：1一级维度 2二级叶子（打分对象）',
    max_score   DECIMAL(5,2) NOT NULL DEFAULT 100.00 COMMENT '满分（仅叶子生效；统一 100 便于加权）',
    sort        INT          NOT NULL DEFAULT 0      COMMENT '显示排序',
    status      TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    deleted     TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_code (code),
    KEY idx_parent (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测评指标表（树形）';

-- ── 表 2：assess_scheme 测评方案 ──────────────────────────────
-- 一个方案 = 某学年某学期的一次综测；状态机 草稿(0)→启用(1)→锁定(2) 单向。
-- 草稿：配权重/日期；启用：窗口期内打分；锁定：结果冻结（计算完成后操作）。
CREATE TABLE IF NOT EXISTS assess_scheme (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    name          VARCHAR(100) NOT NULL                COMMENT '方案名称，如 2025-2026学年第一学期综测',
    academic_year VARCHAR(20) NOT NULL                 COMMENT '学年，如 2025-2026',
    term          TINYINT     NOT NULL DEFAULT 1       COMMENT '学期：1上 2下',
    status        TINYINT     NOT NULL DEFAULT 0       COMMENT '状态机：0草稿 1启用 2锁定',
    start_date    DATE        NOT NULL                 COMMENT '打分开放日期',
    end_date      DATE        NOT NULL                 COMMENT '打分截止日期（截止后才能计算）',
    deleted       TINYINT     NOT NULL DEFAULT 0       COMMENT '逻辑删除：0正常 1已删除',
    create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_year_term (academic_year, term)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测评方案表';

-- ── 表 3：assess_scheme_indicator 方案-指标-权重（中间表）─────
-- 多方案复用同一指标库互不影响——"选指标+配权重"是中间表带属性的标准建模。
-- weight 为百分数（如 12.50 = 12.5%）；启用方案时校验全部叶子权重之和=100。
CREATE TABLE IF NOT EXISTS assess_scheme_indicator (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    scheme_id    BIGINT       NOT NULL                COMMENT '方案ID（→assess_scheme.id）',
    indicator_id BIGINT       NOT NULL                COMMENT '叶子指标ID（→assess_indicator.id）',
    weight       DECIMAL(5,2) NOT NULL                COMMENT '权重（百分数，全部叶子之和须=100）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_scheme_indicator (scheme_id, indicator_id),
    KEY idx_scheme (scheme_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='方案-指标-权重表';

-- ── 表 4：assess_record 测评打分记录 ─────────────────────────
-- 打分与"评审留痕"不同：窗口期内允许改（upsert），锁定后冻结。
-- 唯一键 (scheme, student, indicator, scorer_type) 是 upsert 的判重依据；
-- 指标得分 = 该指标下三类评分的算术平均（缺的角色不计入平均）。
CREATE TABLE IF NOT EXISTS assess_record (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    scheme_id   BIGINT       NOT NULL                COMMENT '方案ID',
    student_id  BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    indicator_id BIGINT      NOT NULL                COMMENT '叶子指标ID（→assess_indicator.id）',
    scorer_type TINYINT      NOT NULL                COMMENT '评分人类型：1自评 2班评 3辅导员评',
    scorer_id   BIGINT       NOT NULL                COMMENT '评分人用户ID（→sys_user.id，审计）',
    score       DECIMAL(5,2) NOT NULL                COMMENT '分值（0~指标满分）',
    remark      VARCHAR(500) DEFAULT NULL            COMMENT '评分备注',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（upsert 时间戳）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_score (scheme_id, student_id, indicator_id, scorer_type),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测评打分记录表';

-- ── 表 5：assess_result 测评结果（含排名）─────────────────────
-- 一个方案一个学生一行；total_score 由计算任务生成（BigDecimal 定格）；
-- class_rank/college_rank 同分并列（1,1,3 式）；status 由发布动作推进。
CREATE TABLE IF NOT EXISTS assess_result (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    scheme_id    BIGINT       NOT NULL                COMMENT '方案ID',
    student_id   BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    total_score  DECIMAL(10,2) NOT NULL               COMMENT '总分（加权求和结果，计算时快照）',
    class_rank   INT          DEFAULT NULL            COMMENT '班级排名（同分并列）',
    college_rank INT          DEFAULT NULL            COMMENT '学院排名（同分并列）',
    status       TINYINT      NOT NULL DEFAULT 0      COMMENT '状态机：0草稿 1已发布 2已公示',
    deleted      TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_scheme_student (scheme_id, student_id),
    KEY idx_scheme (scheme_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测评结果表（含排名）';

-- ============================================================
-- 指标种子：4 个一级维度 + 10 个二级叶子指标（打分对象）
-- 叶子满分统一 100（0~100 打分），权重在方案里配——指标库本身"满分"只是打分上限。
-- ============================================================
INSERT IGNORE INTO assess_indicator (id, parent_id, name, code, level, max_score, sort) VALUES
    -- 一级维度（level=1，仅分组）
    (1, 0, '思想品德', 'IDEO',  1, 100.00, 1),
    (2, 0, '学业成绩', 'ACAD',  1, 100.00, 2),
    (3, 0, '身心素质', 'BODY',  1, 100.00, 3),
    (4, 0, '实践能力', 'PRAC',  1, 100.00, 4),
    -- 二级叶子（level=2，打分对象）
    (11, 1, '政治表现', 'IDEO-11', 2, 100.00, 1),
    (12, 1, '道德修养', 'IDEO-12', 2, 100.00, 2),
    (13, 1, '集体观念', 'IDEO-13', 2, 100.00, 3),
    (21, 2, '课程成绩', 'ACAD-21', 2, 100.00, 1),
    (22, 2, '学习态度', 'ACAD-22', 2, 100.00, 2),
    (31, 3, '体质健康', 'BODY-31', 2, 100.00, 1),
    (32, 3, '心理素质', 'BODY-32', 2, 100.00, 2),
    (41, 4, '社会实践', 'PRAC-41', 2, 100.00, 1),
    (42, 4, '创新创业', 'PRAC-42', 2, 100.00, 2);

-- ============================================================
-- 权限点种子（显式 id 59~64，衔接党团 56~58）
-- 59 方案列表（页面入口） 60 方案管理（dean：建/配权重/启用/锁定/计算）
-- 61 指标维护（dean）     62 打分录入（counselor 班评/辅导员评、student 自评、student_admin 协助）
-- 63 结果查看（按数据范围）64 发布公示（dean/secretary）
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (59, 0, '综合素质测评', 'C', '/assess', 'assess:scheme:list', 6),
    (60, 59, '方案管理', 'F', NULL, 'assess:scheme:manage', 1),
    (61, 59, '指标维护', 'F', NULL, 'assess:indicator:manage', 2),
    (62, 59, '打分录入', 'F', NULL, 'assess:record:add', 3),
    (63, 59, '结果查询', 'F', NULL, 'assess:result:list', 4),
    (64, 59, '结果发布', 'F', NULL, 'assess:result:publish', 5);

-- 自愈式授权（先删范围内不合规则的旧授权，再按规则重建——第 21~22 课定稿口径）
-- admin 不参与业务；dean 全量；secretary 本院结果线；counselor 本班打分+查结果；
-- student_admin 协助录入；student 自评+查本人结果
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 59 AND 64
  AND NOT (
       (r.role_code = 'dean'         AND m.id BETWEEN 59 AND 64)
    OR (r.role_code = 'secretary'    AND m.id IN (59, 63, 64))
    OR (r.role_code = 'counselor'    AND m.id IN (59, 62, 63))
    OR (r.role_code = 'student_admin' AND m.id IN (59, 62))
    OR (r.role_code = 'student'      AND m.id IN (59, 62, 63))
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 59 AND 64
  AND (
       (r.role_code = 'dean'         AND m.id BETWEEN 59 AND 64)
    OR (r.role_code = 'secretary'    AND m.id IN (59, 63, 64))
    OR (r.role_code = 'counselor'    AND m.id IN (59, 62, 63))
    OR (r.role_code = 'student_admin' AND m.id IN (59, 62))
    OR (r.role_code = 'student'      AND m.id IN (59, 62, 63))
  );
