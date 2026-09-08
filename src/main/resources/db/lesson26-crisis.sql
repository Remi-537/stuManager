-- 第 26 课：危机处理（突发事件）—— 3 张核心表 + 事件种子 + 权限点（菜单 71~76，衔接评奖 70）
-- ============================================================
-- 【设计总纲】一起突发事件的一生（事件类模块，强调时效性与留痕）：
--   上报（★上报即存，不允许草稿拖延；自动生成事件编号）
--     → 处置过程时间线（crisis_action：措施 + 执行人 + 效果，append-only）
--     → 标记已处置 → 总结复盘（crisis_summary：原因/经过/教训/改进）
-- 关键设计（架构文档 11.8）：
--   ① 上报即存——危机事件没有"草稿"这个状态，晚一分钟都是风险；
--   ② 重大事件（等级 ≥ 重大）自动站内通知书记/管理员（即时提醒）；
--   ③ 时间线数据组织——处置记录按时间正序排列，构成可追溯的处置过程；
--   ④ 分级分类统计——按类型/等级/学院 GROUP BY 聚合，支撑态势研判。
-- ============================================================

-- ── 表 1：crisis_incident 突发事件 ────────────────────────────
-- incident_no 是业务编号（CJ + 日期 + 3 位流水），对外展示与归档用；
-- student_id/class_id/college_id 三列冗余：student_id 是"主责学生"（可空，如公共卫生事件），
-- class_id/college_id 用于数据范围过滤（避免每次 JOIN 学生表算范围）。
CREATE TABLE IF NOT EXISTS crisis_incident (
    id                  BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    incident_no         VARCHAR(32)   NOT NULL                COMMENT '事件编号（CJ+日期+流水，唯一）',
    incident_type       TINYINT       NOT NULL                COMMENT '类型：1人身安全 2心理危机 3舆情 4公共卫生 5自然灾害 6其他',
    incident_level      TINYINT       NOT NULL                COMMENT '等级：1一般 2较大 3重大 4特别重大（≥3 触发通知）',
    title               VARCHAR(100)  NOT NULL                COMMENT '事件标题',
    occur_time          DATETIME      NOT NULL                COMMENT '发生时间',
    location            VARCHAR(200)  DEFAULT NULL            COMMENT '发生地点',
    description         VARCHAR(2000) NOT NULL                COMMENT '事件描述（必填，上报即存）',
    student_id          BIGINT        DEFAULT NULL            COMMENT '主责学生档案ID（→stu_student.id，可空）',
    class_id            BIGINT        DEFAULT NULL            COMMENT '班级ID（冗余：辅导员本班范围）',
    college_id          BIGINT        DEFAULT NULL            COMMENT '学院ID（冗余：书记/院长本院范围）',
    involve_student_ids VARCHAR(500)  DEFAULT NULL            COMMENT '涉及学生ID列表（逗号分隔，仅展示用）',
    reporter_id         BIGINT        NOT NULL                COMMENT '上报人用户ID（→sys_user.id）',
    report_time         DATETIME      NOT NULL                COMMENT '上报时间',
    status              TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0待处置 1处置中 2已处置 3已复盘',
    conclusion          VARCHAR(500)  DEFAULT NULL            COMMENT '处置结论（标记已处置时写入）',
    deleted             TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除（审计数据一般不允许删）',
    create_time         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_incident_no (incident_no),
    KEY idx_status (status),
    KEY idx_level (incident_level),
    KEY idx_college (college_id),
    KEY idx_class (class_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='突发事件表';

-- ── 表 2：crisis_action 处置过程记录（时间线，append-only）─────
-- 与 award_review 同源：只有 insert + 查询，没有 update/delete——
-- 处置过程是事后复盘的证据，改了就失去追溯价值。
CREATE TABLE IF NOT EXISTS crisis_action (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    incident_id BIGINT        NOT NULL                COMMENT '事件ID（→crisis_incident.id）',
    action_time DATETIME      NOT NULL                COMMENT '处置时间',
    measure     VARCHAR(1000) NOT NULL                COMMENT '处置措施',
    executor_id BIGINT        NOT NULL                COMMENT '执行人用户ID（→sys_user.id）',
    effect      VARCHAR(500)  DEFAULT NULL            COMMENT '处置效果',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_incident (incident_id, action_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='危机处置过程表（时间线）';

-- ── 表 3：crisis_summary 处置总结与复盘（与事件一对一）────────
-- 一对一关系用唯一键 uk_incident 表达：一个事件只能写一份总结（要改就覆盖，见 Service）。
CREATE TABLE IF NOT EXISTS crisis_summary (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    incident_id      BIGINT        NOT NULL                COMMENT '事件ID（→crisis_incident.id）',
    cause_analysis   VARCHAR(2000) DEFAULT NULL            COMMENT '原因分析',
    handling_process VARCHAR(2000) DEFAULT NULL            COMMENT '处置经过与结果',
    lesson           VARCHAR(2000) DEFAULT NULL            COMMENT '经验教训',
    improvement      VARCHAR(2000) DEFAULT NULL            COMMENT '改进措施',
    summary_by       BIGINT        NOT NULL                COMMENT '总结人用户ID',
    summary_time     DATETIME      NOT NULL                COMMENT '总结时间',
    create_time      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_incident (incident_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='危机处置总结表';

-- ============================================================
-- 事件种子：2 起典型事件（一起心理危机-较大、一起舆情-一般）
-- 便于前端列表/时间线/统计直接有数据可看；正式环境请清空。
-- ============================================================
INSERT IGNORE INTO crisis_incident
    (id, incident_no, incident_type, incident_level, title, occur_time, location, description,
     student_id, class_id, college_id, involve_student_ids, reporter_id, report_time, status)
VALUES
    (1, 'CJ20260901001', 2, 2, '某生情绪异常需心理干预', '2026-09-01 14:20:00', '学生宿舍 3 号楼',
     '辅导员走访时发现某生连续多日情绪低落、拒绝交流，初步判断存在心理危机风险，已第一时间联系心理咨询中心。',
     1, 1, 1, '1', 2, '2026-09-01 15:05:00', 1),
    (2, 'CJ20260903001', 3, 1, '班级群内出现不实信息传播', '2026-09-03 09:40:00', '线上（班级群）',
     '班级群内出现未经证实的校园管理传言，已由辅导员第一时间澄清并引导，未造成扩散。',
     NULL, 1, 1, NULL, 2, '2026-09-03 10:10:00', 2);

INSERT IGNORE INTO crisis_action (id, incident_id, action_time, measure, executor_id, effect) VALUES
    (1, 1, '2026-09-01 16:00:00', '陪同学生前往校心理咨询中心，安排每周一次面谈', 2, '学生情绪初步稳定，同意接受辅导'),
    (2, 1, '2026-09-02 10:00:00', '联系家长沟通情况，建立家校联动机制', 2, '家长知情并配合，约定每周反馈'),
    (3, 2, '2026-09-03 10:30:00', '在班级群发布澄清说明，并电话联系主要传播者', 2, '传言停止扩散，学生情绪平稳');

-- ============================================================
-- 权限点种子（显式 id 71~76，衔接评奖 70）
-- 71 事件列表（页面入口） 72 事件上报 73 处置记录 74 处置流转（标记已处置）
-- 75 总结复盘 76 统计分析
-- 角色口径（架构文档 8.2）：管理员●、书记◐本院处置、辅导员◐本班上报/处置、学生不可见。
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (71, 0, '危机处理', 'C', '/crisis', 'crisis:incident:list', 8),
    (72, 71, '事件上报', 'F', NULL, 'crisis:incident:add', 1),
    (73, 71, '处置记录', 'F', NULL, 'crisis:action:add', 2),
    (74, 71, '处置流转', 'F', NULL, 'crisis:incident:handle', 3),
    (75, 71, '总结复盘', 'F', NULL, 'crisis:summary:add', 4),
    (76, 71, '统计分析', 'F', NULL, 'crisis:incident:stats', 5);

-- 自愈式授权（先删范围内不合规则的旧授权，再按规则重建——第 21~22 课定稿口径）
-- dean 全量（业务第二高）；secretary 本院处置线（不含上报）；counselor 本班上报+处置；student 无权限。
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 71 AND 76
  AND NOT (
       (r.role_code = 'dean'      AND m.id BETWEEN 71 AND 76)
    OR (r.role_code = 'secretary' AND m.id IN (71, 73, 74, 75, 76))
    OR (r.role_code = 'counselor' AND m.id IN (71, 72, 73, 74))
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 71 AND 76
  AND (
       (r.role_code = 'dean'      AND m.id BETWEEN 71 AND 76)
    OR (r.role_code = 'secretary' AND m.id IN (71, 73, 74, 75, 76))
    OR (r.role_code = 'counselor' AND m.id IN (71, 72, 73, 74))
  );

-- admin 系统最高权限（第 24 课口径：新模块菜单发布后同步给 admin）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND m.id BETWEEN 71 AND 76;
