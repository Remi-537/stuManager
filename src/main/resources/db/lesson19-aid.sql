-- 第 16 课：资助工作模块 —— 核心四表（第一讲：建表 + 字典种子）
-- ============================================================
-- 【本文件的设计总纲】资助业务有两条主线，先记住再逐段看表：
--   主线一：困难认定 —— 学生先申请认定困难等级，认定通过才有资格申请资助。
--           表：aid_difficulty_apply（申请，结果等级回填到 level 列）
--   主线二：项目与申请 —— 学校发布资助项目 → 学生申请 → 多级评审 → 发放。
--           表：aid_fund_item（项目）→ aid_application（申请）→ aid_review（评审）
--   两条线共用一张评审表 aid_review（通用审批记录模式，用 biz_type 区分业务）。
-- ============================================================

-- ── 表 1：aid_fund_item 资助项目 ──────────────────────────
-- 【为什么先建这张表】它是资助业务的"字典 + 规则"：名额、金额、期限都定义在这里，
--   申请与评审都围着它转——先有项目，后有申请（与违纪模块"先有事件后有决定"同理）。
CREATE TABLE IF NOT EXISTS aid_fund_item (
    -- 主键：BIGINT 自增，业务引用一律用数字 id（架构文档 ID 约定）
    id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    -- 项目名称：给人看的，如"国家助学金一等"、"临时困难补助"
    item_name     VARCHAR(100)  NOT NULL                COMMENT '项目名称',
    -- 项目类型：存字典编码（fund_type），展示时前端按字典翻译——编码入库、文案出库
    fund_type     VARCHAR(50)   NOT NULL                COMMENT '项目类型（字典 fund_type：grant/inspire/subsidy/reduction/loan）',
    -- 学年：项目按学年发布，如"2025-2026"；年度数据隔离的维度
    academic_year VARCHAR(20)   NOT NULL                COMMENT '学年，如 2025-2026',
    -- 名额：计划资助人数。发放/通过评审时要校验"通过数不超名额"（第 17 课业务规则）
    quota         INT           NOT NULL DEFAULT 0      COMMENT '名额（人），0=不限',
    -- 人均金额：DECIMAL(10,2) 精确到分——金额绝不用 double（浮点误差，第 11 课 BigDecimal 知识点）
    amount        DECIMAL(10,2) NOT NULL                COMMENT '人均金额（元）',
    -- 困难等级要求：本项目需要什么等级的困难认定（NULL=不限）——申请时的资格校验依据
    difficulty_level VARCHAR(50) DEFAULT NULL           COMMENT '所需困难等级（字典 difficulty_level；NULL=不限）',
    -- 申请窗口：起止日期，申请时校验"当前在窗口期内"
    start_date    DATE          NOT NULL                COMMENT '申请开始日期',
    end_date      DATE          NOT NULL                COMMENT '申请截止日期',
    -- 项目状态机：0草稿 1报名中 2评审中 3已结束（第 16 课写枚举 AidFundStatus）
    status        TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0草稿 1报名中 2评审中 3已结束',
    -- 备注
    remark        VARCHAR(500)  DEFAULT NULL            COMMENT '备注',
    -- 逻辑删除：0正常 1已删除（学工数据一律软删，回收站口径）
    deleted       TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    -- 创建时间：审计字段（谁在什么时候发布的）
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    -- 主键索引
    PRIMARY KEY (id),
    -- 学年 + 类型 + 状态：列表页最常用的过滤组合
    KEY idx_year_type (academic_year, fund_type),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资助项目表';
-- 【本表设计小结】"字典 + 规则"表：quota/amount/difficulty_level 是规则，
--   start_date/end_date 是时间窗，status 是状态机——业务规则全部落在数据上，代码只管执行。

-- ── 表 2：aid_difficulty_apply 困难认定申请 ─────────────────
-- 【为什么单独一张表】困难认定是资助的前置资格，且一个学生可能多次认定（按学年），
--   所以独立成表、独立状态机，不与具体资助项目耦合。
CREATE TABLE IF NOT EXISTS aid_difficulty_apply (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    -- 学生档案ID（→stu_student.id）：数据权限"学生本人/辅导员本班/书记本院"的依据
    student_id  BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    -- 申请理由：家庭情况说明，学生自己填
    reason      VARCHAR(1000) NOT NULL                COMMENT '申请理由（家庭情况说明）',
    -- 认定结果等级：评审通过后回填（字典 difficulty_level）——申请时为空，通过后才有值
    level       VARCHAR(50)   DEFAULT NULL            COMMENT '认定结果等级（字典 difficulty_level；通过后回填）',
    -- 状态机：0待评议 1待学院审核 2已认定 3未通过（第 16 课写枚举 AidDifficultyStatus）
    status      TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0待评议 1待学院审核 2已认定 3未通过',
    -- 最终审核意见（评审历史明细在 aid_review 表，本列只存结论）
    remark      VARCHAR(500)  DEFAULT NULL            COMMENT '审核意见',
    -- 逻辑删除 + 审计字段（与全项目口径一致）
    deleted     TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    -- 按学生查自己的认定记录 + 按状态查待审列表
    KEY idx_student (student_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='困难认定申请表';
-- 【本表设计小结】"申请 + 结论"同表：level 与 remark 由评审通过后回填，
--   评审过程明细另存 aid_review（见下表）——结论与过程分离，过程留痕。

-- ── 表 3：aid_application 资助申请 ─────────────────────────
-- 【为什么与困难认定分开】认定是"资格"，申请是"用资格换资助"——两段生命周期，
--   分开建模才能各自独立流转（与违纪模块"事件/决定分表"同一思想）。
CREATE TABLE IF NOT EXISTS aid_application (
    id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    -- 学生档案ID：数据权限依据（同上表）
    student_id   BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    -- 申请的项目：逻辑外键（不建物理外键——架构文档 7.1 约定，靠 Service 校验存在性）
    fund_item_id BIGINT        NOT NULL                COMMENT '资助项目ID（→aid_fund_item.id）',
    -- 困难等级快照：提交申请那一刻学生的认定等级【复制】到这里——
    --   防止"申请后认定被撤销，历史申请反而失去依据"（快照设计，论文素材）
    difficulty_level VARCHAR(50) DEFAULT NULL          COMMENT '困难等级快照（提交时的认定结果）',
    -- 申请金额：默认取项目金额；快照思想同上——项目金额改了，历史申请金额不变
    amount       DECIMAL(10,2) NOT NULL                COMMENT '申请金额（元，提交时快照）',
    -- 申请理由
    reason       VARCHAR(1000) NOT NULL                COMMENT '申请理由',
    -- 状态机：0待评议 1待学院审核 2待学校审定 3已通过 4未通过（三级评审）
    status       TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0待评议 1待学院审核 2待学校审定 3已通过 4未通过',
    -- 结论备注
    remark       VARCHAR(500)  DEFAULT NULL            COMMENT '结论备注',
    -- 逻辑删除 + 审计字段
    deleted      TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    -- 按项目查"该项目下所有申请"（名额统计、同项目去重校验都用它）
    KEY idx_fund_item (fund_item_id),
    KEY idx_student (student_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资助申请表';
-- 【本表设计小结】两个"快照"列是本表精髓：amount 与 difficulty_level 提交时定格，
--   评审只依据快照，不回头看项目/认定当前值——历史记录自洽，不随源数据漂移。

-- ── 表 4：aid_review 评审记录（通用审批记录模式）───────────
-- 【为什么用一张表装两种业务的评审】困难认定（班级评议+学院审核）与资助申请
--   （班级+学院+学校三级）都是"谁在什么级别给了什么结论"——结构完全一样。
--   用 biz_type 区分业务、biz_id 定位对象，一张表服务两条线（通用化设计）。
--   对比：请假模块 leave_approve 只服务请假一个业务，故不需要 biz_type——
--   "一个业务用专用表，多个同类业务用通用表"，按需选择。
CREATE TABLE IF NOT EXISTS aid_review (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    -- 业务类型：difficulty=困难认定评审，aid=资助申请评审
    biz_type       VARCHAR(20)  NOT NULL                COMMENT '业务类型：difficulty/aid',
    -- 业务对象ID：biz_type=difficulty 时指 aid_difficulty_apply.id，=aid 时指 aid_application.id
    biz_id         BIGINT       NOT NULL                COMMENT '业务对象ID',
    -- 评审级别：1班级评议 2学院审核 3学校审定（多级审批的"级"）
    review_level   TINYINT      NOT NULL                COMMENT '评审级别：1班级评议 2学院审核 3学校审定',
    -- 评审人ID（→sys_user.id）：谁评的——审计留痕
    reviewer_id    BIGINT       NOT NULL                COMMENT '评审人ID（→sys_user.id）',
    -- 评审结论：1通过 0不通过
    result         TINYINT      NOT NULL                COMMENT '结论：1通过 0不通过',
    -- 评审意见
    opinion        VARCHAR(500) DEFAULT NULL            COMMENT '评审意见',
    -- 评审时间：审计留痕
    review_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评审时间',
    PRIMARY KEY (id),
    -- 查"某个对象的所有评审记录"（时间线展示），复合索引覆盖最常见查询
    KEY idx_biz (biz_type, biz_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资助评审记录表（通用审批记录）';
-- 【本表设计小结】只 insert 不改不删（与 leave_approve 同铁律）；
--   多级评审 = 同一对象多行记录，review_level 区分级别——评审历史天然成时间线。

-- ============================================================
-- 字典种子：项目类型 + 困难等级（两个下拉框的数据源）
-- 【为什么用字典不用枚举】项目类型和困难等级是"业务上可能要调整"的选项
--   （比如新增"绿色通道补助"类型），改数据即生效、不发版；
--   对比违纪模块的处分级别（法定五级、要参与逻辑判断）选枚举——选择标准见第 13 课。
-- ============================================================
-- 类型编码：先在 sys_dict_type 建两个类型（INSERT IGNORE 幂等，踩坑 #7）
INSERT IGNORE INTO sys_dict_type (dict_code, dict_name, remark) VALUES
    ('fund_type',        '资助项目类型', '资助工作模块'),
    ('difficulty_level', '困难等级',     '困难认定结果等级');

-- 类型数据：dict_value 是入库编码，dict_label 是展示文案
INSERT IGNORE INTO sys_dict_data (dict_code, dict_label, dict_value, sort) VALUES
    -- 资助项目类型（fund_type）
    ('fund_type',        '助学金',     'grant',    1),
    ('fund_type',        '励志奖学金', 'inspire',  2),
    ('fund_type',        '困难补助',   'subsidy',  3),
    ('fund_type',        '学费减免',   'reduction', 4),
    ('fund_type',        '助学贷款',   'loan',     5),
    -- 困难等级（difficulty_level）
    ('difficulty_level', '特别困难',   'special',    1),
    ('difficulty_level', '比较困难',   'comparative', 2),
    ('difficulty_level', '一般困难',   'general',    3);

-- ============================================================
-- 本文件到此为止：4 张表 + 2 个字典。
-- 下一个文件：权限点种子（aid:* 权限标识 + 自愈式授权）——
--   沿用第 11 课的两段式写法，规则：admin 全部 / secretary 学院审核 /
--   counselor 班级评议 / student 申请与查进度。
-- ============================================================
