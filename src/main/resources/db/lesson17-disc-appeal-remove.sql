-- 第 14 课：违纪处分第二讲 —— 处分申诉表 + 解除处分申请表（状态机闭环）
-- 【知识点】申诉/解除为什么单独建表而不是给 disc_decision 加列？
--   决定表存"事实"（谁、何时、什么处分），申诉/解除是"针对事实发起的流程"——
--   一个决定可能被多次申诉（驳回后重提）、一次解除申请（驳回后重提），
--   用独立表承载流程数据，决定表永远干净不变。审计系统的通用姿势：事实表 + 流程表分离。
CREATE TABLE IF NOT EXISTS disc_appeal (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    decision_id BIGINT        NOT NULL                COMMENT '被申诉的处分决定ID（→disc_decision.id）',
    student_id  BIGINT        NOT NULL                COMMENT '申诉学生档案ID（→stu_student.id）',
    reason      VARCHAR(1000) NOT NULL                COMMENT '申诉理由',
    status      TINYINT       NOT NULL DEFAULT 0      COMMENT '状态：0待处理 1已处理',
    handle_by   BIGINT        DEFAULT NULL            COMMENT '处理人ID（→sys_user.id）',
    handle_time DATETIME      DEFAULT NULL            COMMENT '处理时间',
    remark      VARCHAR(500)  DEFAULT NULL            COMMENT '处理意见',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_decision (decision_id),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='处分申诉表';

CREATE TABLE IF NOT EXISTS disc_remove (
    id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    decision_id  BIGINT        NOT NULL                COMMENT '处分决定ID（→disc_decision.id）',
    student_id   BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    reason       VARCHAR(1000) NOT NULL                COMMENT '表现总结/解除理由',
    status       TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0待审批 1已批准 2已驳回',
    approve_by   BIGINT        DEFAULT NULL            COMMENT '审批人ID（→sys_user.id）',
    approve_time DATETIME      DEFAULT NULL            COMMENT '审批时间',
    remark       VARCHAR(500)  DEFAULT NULL            COMMENT '审批意见',
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_decision (decision_id),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='解除处分申请表';

-- 权限点（显式 id 42~44，衔接违纪模块 39~41；显式 id + IGNORE = 幂等，踩坑 #7）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (42, 39, '申诉提交', 'F', NULL, 'disc:appeal:add', 3),
    (43, 39, '解除审批', 'F', NULL, 'disc:remove:approve', 4),
    (44, 39, '解除申请', 'F', NULL, 'disc:remove:add', 5);

-- 自愈式授权（先删范围内不合规则的旧授权，再按规则重建——第 11 课重点知识五）
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id IN (42, 43, 44)
  AND NOT (
       (r.role_code = 'admin'     AND m.id IN (42, 43, 44))
    OR (r.role_code = 'secretary' AND m.id = 43)
    OR (r.role_code = 'student'   AND m.id IN (42, 44))
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id IN (42, 43, 44)
  AND (
       (r.role_code = 'admin'     AND m.id IN (42, 43, 44))
    OR (r.role_code = 'secretary' AND m.id = 43)
    OR (r.role_code = 'student'   AND m.id IN (42, 44))
  );
