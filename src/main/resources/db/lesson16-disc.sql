-- 第 13 课：违纪处分模块 —— 违纪事件表 + 处分决定表（第一讲：登记 / 决定 / 状态机）
-- 表设计依据：docs/01 架构文档 11.7 节（阶段 4 审计类第一个模块）。
--
-- 【知识点①】审计类数据的建模原则（本课最重要的一条）：
--   处分记录涉及学生权益与法律责任，一旦写入就是"事实"，只能流转状态、不能改不能删。
--   落地方式：disc_case 只有 deleted 逻辑删除（回收站口径，与全项目一致）；
--   disc_decision 连 deleted 都没有——决定只有"解除"（第 14 课）没有"删除"。
--   对比：leave_approve（第 12 课）"只 insert 不改不删"是同一思想在审批记录上的应用。
--
-- 【知识点②】事件与决定分离（1:N 子表设计）：
--   一个违纪事件的生命周期可能很长：登记 → 决定 →（申诉）→（解除），
--   把"发生了什么"（disc_case）和"怎么处分"（disc_decision）分成两张表，
--   各自承担一段生命周期，避免一张大表既要改又要留痕的冲突。

CREATE TABLE IF NOT EXISTS disc_case (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id  BIGINT        NOT NULL                COMMENT '违纪学生档案ID（→stu_student.id）',
    occur_time  DATETIME      NOT NULL                COMMENT '违纪发生时间',
    location    VARCHAR(100)  DEFAULT NULL            COMMENT '违纪地点',
    description VARCHAR(1000) NOT NULL                COMMENT '违纪事实描述',
    reporter_id BIGINT        NOT NULL                COMMENT '登记人ID（→sys_user.id，谁登记的谁负责）',
    status      TINYINT       NOT NULL DEFAULT 0      COMMENT '事件状态：0待处理 1已处分 2已处理（无处分）',
    deleted     TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_student (student_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='违纪事件表';

CREATE TABLE IF NOT EXISTS disc_decision (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    case_id       BIGINT       NOT NULL                COMMENT '违纪事件ID（→disc_case.id）',
    student_id    BIGINT       NOT NULL                COMMENT '学生档案ID（冗余存储：查决定时不必回表事件表）',
    disc_level    TINYINT      NOT NULL                COMMENT '处分级别：0无 1警告 2严重警告 3记过 4留校察看 5开除学籍',
    decision_no   VARCHAR(50)  DEFAULT NULL            COMMENT '处分决定文号，如 校学字〔2026〕12号',
    decision_date DATE         DEFAULT NULL            COMMENT '决定日期',
    valid_period  INT          DEFAULT NULL            COMMENT '处分期限（月）；开除学籍无期限=NULL',
    status        TINYINT      NOT NULL DEFAULT 0      COMMENT '状态机：0决定中 1已生效 2已解除',
    remark        VARCHAR(500) DEFAULT NULL            COMMENT '备注',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_case (case_id),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='处分决定表';

-- ===== 权限点种子（显式 id 39~41，衔接请假模块 37/38；显式 id + IGNORE = 幂等，踩坑 #7）=====
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (39, 0, '违纪管理', 'C', '/disc', 'disc:case:list', 3),
    (40, 39, '事件登记', 'F', NULL, 'disc:case:add', 1),
    (41, 39, '处分决定', 'F', NULL, 'disc:decision:add', 2);

-- ===== 自愈式授权（先删范围内不合规则的旧授权，再按规则重建——第 11 课重点知识五的复用）=====
-- 规则：admin 全要；secretary 列表+决定（本院审核）；counselor 列表+登记（本班上报）；student 列表（查本人）
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id IN (39, 40, 41)
  AND NOT (
       (r.role_code = 'admin'     AND m.id IN (39, 40, 41))
    OR (r.role_code = 'secretary' AND m.id IN (39, 41))
    OR (r.role_code = 'counselor' AND m.id IN (39, 40))
    OR (r.role_code = 'student'   AND m.id = 39)
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id IN (39, 40, 41)
  AND (
       (r.role_code = 'admin'     AND m.id IN (39, 40, 41))
    OR (r.role_code = 'secretary' AND m.id IN (39, 41))
    OR (r.role_code = 'counselor' AND m.id IN (39, 40))
    OR (r.role_code = 'student'   AND m.id = 39)
  );
