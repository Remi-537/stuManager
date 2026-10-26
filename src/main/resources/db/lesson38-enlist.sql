-- 第 38 课：征兵入伍（学生申请型模块）—— 1 张核心表 + 登记种子 + 权限点（菜单 99~103，衔接重点关注 98）
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课曾因 GBK 通道把中文二次编码成乱码）：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < 本文件
-- ============================================================
-- 【设计总纲】一条应征记录的一生（学生申请 → 教师审核的完整闭环）：
--   学生登记（本人，一人一年一条；驳回后可重新登记 = 新记录）
--     → 辅导员初审（本班；0→1）
--     → 书记/院长终审（本院；1→2，站内通知学生）
--     → 标记入伍（2→3，站内通知学生）
--   驳回旁路：0/1 → 9（写明原因 + 通知学生；驳回为终态）
-- 关键设计：
--   ① 分支状态机（主干线性 + 驳回旁路）用转移表表达（与 LeaveStatus 同族）；
--   ② 状态流转全 CAS（WHERE status=期望状态，第 36 课口径）；
--   ③ 三列冗余同源（classId/collegeId 从学生档案带出）。
-- ============================================================

CREATE TABLE IF NOT EXISTS enlist_record (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id      BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    class_id        BIGINT       DEFAULT NULL            COMMENT '班级ID（冗余：辅导员本班范围）',
    college_id      BIGINT       DEFAULT NULL            COMMENT '学院ID（冗余：书记/院长本院范围）',
    apply_year      VARCHAR(4)   NOT NULL                COMMENT '应征年份（yyyy，一人一年一条在途）',
    branch          TINYINT      NOT NULL                COMMENT '军种意向：1陆军 2海军 3空军 4火箭军 5武警 6其他',
    contact_phone   VARCHAR(20)  DEFAULT NULL            COMMENT '联系电话',
    remark          VARCHAR(500) DEFAULT NULL            COMMENT '备注',
    status          TINYINT      NOT NULL DEFAULT 0      COMMENT '状态机：0已登记 1初审通过 2终审通过 3已入伍 9已驳回',
    confirm_by      BIGINT       DEFAULT NULL            COMMENT '初审人用户ID（→sys_user.id）',
    confirm_time    DATETIME     DEFAULT NULL            COMMENT '初审时间',
    confirm_opinion VARCHAR(500) DEFAULT NULL            COMMENT '初审意见',
    audit_by        BIGINT       DEFAULT NULL            COMMENT '终审人用户ID（→sys_user.id）',
    audit_time      DATETIME     DEFAULT NULL            COMMENT '终审时间',
    audit_opinion   VARCHAR(500) DEFAULT NULL            COMMENT '终审意见',
    reject_by       BIGINT       DEFAULT NULL            COMMENT '驳回人用户ID（→sys_user.id）',
    reject_time     DATETIME     DEFAULT NULL            COMMENT '驳回时间',
    reject_reason   VARCHAR(500) DEFAULT NULL            COMMENT '驳回原因（驳回时必填）',
    enlist_time     DATETIME     DEFAULT NULL            COMMENT '入伍时间',
    deleted         TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_student_year (student_id, apply_year),
    KEY idx_status (status),
    KEY idx_college (college_id),
    KEY idx_class (class_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='应征登记表';

-- ============================================================
-- 登记种子：2 条（student_id=1 一条已入伍走完全程、一条驳回历史）
-- ============================================================
INSERT IGNORE INTO enlist_record
    (id, student_id, class_id, college_id, apply_year, branch, contact_phone, status,
     confirm_by, confirm_time, confirm_opinion, audit_by, audit_time, audit_opinion, enlist_time)
VALUES
    (1, 1, 1, 1, '2025', 3, '13800000001', 3, 3, '2025-06-10 10:00:00', '视力与体能达标，同意推荐',
     2, '2025-06-15 14:00:00', '符合应征条件，同意', '2025-09-01 09:00:00'),
    (2, 1, 1, 1, '2026', 1, '13800000001', 0, NULL, NULL, NULL, NULL, NULL, NULL, NULL);

INSERT IGNORE INTO enlist_record
    (id, student_id, class_id, college_id, apply_year, branch, contact_phone, status,
     reject_by, reject_time, reject_reason)
VALUES
    (3, 1, 1, 1, '2024', 2, '13800000001', 9, 3, '2024-07-01 10:00:00', '年龄不符合当年征集要求');

-- ============================================================
-- 权限点种子（显式 id 99~103，衔接重点关注 98）
-- 99 我的应征（学生登记/查看入口） 100 应征管理（列表入口）
-- 101 初审 102 终审/驳回 103 标记入伍
-- 角色口径：学生=登记/查看本人；辅导员=本班列表+初审+驳回；
--           书记=本院列表+终审/驳回+标记入伍；dean 全量；admin 全量。
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (99, 0, '征兵入伍', 'C', '/enlist', 'enlist:apply', 11),
    (100, 0, '征兵管理', 'C', '/enlist-admin', 'enlist:record:list', 12),
    (101, 100, '初审', 'F', NULL, 'enlist:record:confirm', 1),
    (102, 100, '终审/驳回', 'F', NULL, 'enlist:record:audit', 2),
    (103, 100, '标记入伍', 'F', NULL, 'enlist:record:complete', 3);

-- 自愈式授权（先删范围内不合规则的旧授权，再按规则重建）
-- 注意：菜单 99 与 100 共用一个页面路由（/enlist，学生看"我的应征"、教师看管理视图），
-- 但权限点分开：学生只授 99；教师不授 99（教师的"我的应征"不存在——教师无档案不能登记）。
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 99 AND 103
  AND NOT (
       (r.role_code = 'dean'       AND m.id IN (100, 101, 102, 103))
    OR (r.role_code = 'secretary'  AND m.id IN (100, 102, 103))
    OR (r.role_code = 'counselor'  AND m.id IN (100, 101, 102))
    OR (r.role_code = 'student'    AND m.id = 99)
    OR (r.role_code = 'student_admin' AND m.id = 99)
    OR (r.role_code = 'admin'      AND m.id BETWEEN 99 AND 103)
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 99 AND 103
  AND (
       (r.role_code = 'dean'       AND m.id IN (100, 101, 102, 103))
    OR (r.role_code = 'secretary'  AND m.id IN (100, 102, 103))
    OR (r.role_code = 'counselor'  AND m.id IN (100, 101, 102))
    OR (r.role_code = 'student'    AND m.id = 99)
    OR (r.role_code = 'student_admin' AND m.id = 99)
    OR (r.role_code = 'admin'      AND m.id BETWEEN 99 AND 103)
  );

-- ============================================================
-- 末尾自检
-- ============================================================
SELECT 'enlist_record' AS item, COUNT(*) AS cnt FROM enlist_record
UNION ALL SELECT 'menu_99_103', COUNT(*) FROM sys_menu WHERE id BETWEEN 99 AND 103;