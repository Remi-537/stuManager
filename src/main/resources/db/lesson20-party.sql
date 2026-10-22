-- 第 17 课：党团管理 —— 党团员档案表 + 入党流程表（第一讲）
-- ============================================================
-- 【设计总纲】党团模块的两张表各管一段生命周期：
--   party_profile（档案）：一个人的政治身份"静态档案"（党员/预备党员/团员、支部、入团入党日期）；
--   party_process（流程）：入党五阶段【推进记录】，一阶段一行，形成时间线。
--   关键设计：入党流程用"一阶段一行"记录式，而不是一行上原地改 stage——
--     ① 历史各阶段（谁、何时、什么意见）完整留痕（审计）；
--     ② 推进 = 完成当前行 + 插入下一行，两步写操作包在一个事务里。
-- ============================================================

-- 档案表：一名学生一条（UNIQUE），建档时同时插入其流程第 1 阶段行（Service 同事务做）
CREATE TABLE IF NOT EXISTS party_profile (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id   BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id，唯一）',
    profile_type TINYINT      NOT NULL DEFAULT 3      COMMENT '档案身份：1党员 2预备党员 3团员（ProfileType 枚举）',
    current_stage TINYINT     DEFAULT NULL            COMMENT '教师档案起始/当前阶段（1~6；学生走 party_process）',
    branch_name  VARCHAR(100) DEFAULT NULL            COMMENT '所在支部，如 计算机学院学生第一党支部',
    join_date    DATE         DEFAULT NULL            COMMENT '入团/入党日期',
    remark       VARCHAR(500) DEFAULT NULL            COMMENT '备注',
    deleted      TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    -- 一学生一档案：唯一键兜底重复建档（数据层最后一道防线）
    UNIQUE KEY uk_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='党团员档案表';

-- 流程表：一阶段一行；同一学生同一阶段理论上一行（防重推进也靠它查当前行）
CREATE TABLE IF NOT EXISTS party_process (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id    BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    stage         TINYINT      NOT NULL                COMMENT '阶段：1入党申请人 2积极分子 3发展对象 4预备党员 5正式党员',
    stage_status  TINYINT      NOT NULL DEFAULT 0      COMMENT '阶段状态：0进行中 1已完成',
    enter_date    DATE         DEFAULT NULL            COMMENT '进入本阶段的日期',
    complete_date DATE         DEFAULT NULL            COMMENT '完成日期（完成时回填）',
    approver_id   BIGINT       DEFAULT NULL            COMMENT '操作人ID（→sys_user.id）',
    opinion       VARCHAR(500) DEFAULT NULL            COMMENT '阶段意见',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    -- 找"某人当前进行中的阶段行"的索引
    KEY idx_student_status (student_id, stage_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='入党流程推进记录表';

-- ===== 权限点（显式 id 56~58，衔接资助模块 55）=====
-- 56 党团管理 C（perms party:profile:list，查看档案/流程）
-- 57 档案管理 F（party:profile:add，建档；辅导员本班/书记本院可建）
-- 58 流程推进 F（party:process:advance，完成当前阶段并进入下一阶段；书记本院操作）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (56, 0, '党团管理', 'C', '/party', 'party:profile:list', 5),
    (57, 56, '档案管理', 'F', NULL, 'party:profile:add', 1),
    (58, 56, '流程推进', 'F', NULL, 'party:process:advance', 2);

-- 自愈式授权（admin 全要；secretary 全要；counselor 查看+建档；student 仅查看本人）
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 56 AND 58
  AND NOT (
       (r.role_code = 'admin'     AND m.id BETWEEN 56 AND 58)
    OR (r.role_code = 'secretary' AND m.id BETWEEN 56 AND 58)
    OR (r.role_code = 'counselor' AND m.id IN (56, 57))
    OR (r.role_code = 'student'   AND m.id = 56)
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 56 AND 58
  AND (
       (r.role_code = 'admin'     AND m.id BETWEEN 56 AND 58)
    OR (r.role_code = 'secretary' AND m.id BETWEEN 56 AND 58)
    OR (r.role_code = 'counselor' AND m.id IN (56, 57))
    OR (r.role_code = 'student'   AND m.id = 56)
  );
