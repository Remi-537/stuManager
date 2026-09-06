-- 第 11 课：请假管理 —— leave_apply（申请表）+ leave_approve（审批记录）
-- 本课新知识点：
-- ① 状态机建模：status 一个列承载 8 个状态，合法流转由 Java 枚举 LeaveStatus 的转移表保证；
-- ② 审批留痕：leave_approve 一条记录 = 一次审批动作（谁、何时、什么级别、什么结果、什么意见），只增不改不删；
-- ③ 逻辑删除 deleted，与既有模块口径一致。

CREATE TABLE IF NOT EXISTS leave_apply (
    id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id   BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    leave_type   VARCHAR(50)   NOT NULL                COMMENT '请假类型（字典 leave_type：sick病假/personal事假/official公假）',
    start_time   DATETIME      NOT NULL                COMMENT '请假开始时间',
    end_time     DATETIME      NOT NULL                COMMENT '请假结束时间',
    days         DECIMAL(4,1)  NOT NULL                COMMENT '请假天数（提交时计算，0.5 天步进）',
    reason       VARCHAR(500)  NOT NULL                COMMENT '请假事由',
    status       TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0草稿 1待辅导员审批 2待书记审批 3已批准 4已驳回 5已销假 6超期未销假 7已撤销',
    return_time  DATETIME      DEFAULT NULL            COMMENT '销假时间',
    return_remark VARCHAR(500) DEFAULT NULL            COMMENT '销假备注',
    deleted      TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_student (student_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='请假申请表';

CREATE TABLE IF NOT EXISTS leave_approve (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    apply_id      BIGINT       NOT NULL                COMMENT '请假申请ID（→leave_apply.id）',
    approve_level TINYINT      NOT NULL                COMMENT '审批级别：1辅导员 2书记',
    approver_id   BIGINT       NOT NULL                COMMENT '审批人ID（→sys_user.id）',
    result        TINYINT      NOT NULL                COMMENT '审批结果：1同意 0驳回',
    opinion       VARCHAR(500) DEFAULT NULL            COMMENT '审批意见',
    approve_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审批时间',
    PRIMARY KEY (id),
    KEY idx_apply (apply_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='请假审批记录表';

-- ===== 种子数据（幂等：显式 id + INSERT IGNORE，可重复执行——踩坑 7）=====

-- A 参数种子：请假二级审批阈值（请假超过该天数需书记二级审批，第 12 课读取它）
INSERT IGNORE INTO sys_config (config_key, config_value, remark) VALUES
    ('leave.maxDays', '3', '请假二级审批阈值：超过该天数需书记审批');

-- B 权限点种子（显式 id 从 37 开始，衔接 lesson12 的 33~36）
-- 37：学生端入口（挂在根节点 0 下，sort=2 排在系统管理(1)之后）；perms=leave:apply = 提交申请 + 查自己的
-- 38：请假审批按钮（辅导员/书记，第 12 课用）；perms=leave:approve
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (37, 0, '请假管理', 'C', '/leave', 'leave:apply', 2),
    (38, 37, '请假审批', 'F', NULL, 'leave:approve', 1);

-- C 角色授权：按 role_code 关联（角色 id 会因测试回滚漂移，禁止写死——教训见踩坑 7）
--    admin 全要；counselor/secretary 只要审批；student 只要申请入口
--
-- C1 先自愈：删掉 37/38 范围内"与规则不符"的旧授权（种子脚本要能纠正历史脏数据，而不只是追加）
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id IN (37, 38)
  AND NOT (
       (r.role_code = 'admin'     AND m.id IN (37, 38))
    OR (r.role_code = 'secretary' AND m.id = 38)
    OR (r.role_code = 'counselor' AND m.id = 38)
    OR (r.role_code = 'student'   AND m.id = 37)
  );

-- C2 再按规则重建（INSERT IGNORE 幂等）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id IN (37, 38)
  AND (
       (r.role_code = 'admin'     AND m.id IN (37, 38))
    OR (r.role_code = 'secretary' AND m.id = 38)
    OR (r.role_code = 'counselor' AND m.id = 38)
    OR (r.role_code = 'student'   AND m.id = 37)
  );
