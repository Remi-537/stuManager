-- 第 37 课：重点建档（长期关注类模块）—— 2 张核心表 + 档案种子 + 权限点（菜单 93~98，衔接组织 92）
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课曾因 GBK 通道把中文二次编码成乱码）：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < 本文件
-- ============================================================
-- 【设计总纲】一份重点档案的一生（与危机模块分工：crisis 管突发事件，keyed 管长期关注）：
--   建档（辅导员为本班学生建立关注档案，类别/等级/原因）
--     → 跟踪帮扶时间线（keyed_record：帮扶时间 + 内容 + 帮扶人 + 效果，append-only）
--     → 解除（在档 → 已解除，写解除原因；终态不可回退）
-- 关键设计：
--   ① 一行 = 一个完整关注周期：同学生同类别在档不允许重复建档；
--      解除后再出现同类问题 → 新建档案（跟踪记录不跨周期混合）；
--   ② 解除用 CAS（WHERE status=0）防并发双击（第 36 课口径延续）；
--   ③ 学生角色对模块完全不可见（隐私红线，同危机模块）。
-- ============================================================

-- ── 表 1：keyed_student 重点学生档案 ──────────────────────────
-- student_id/class_id/college_id 三列冗余（与危机事件同款）：
-- class_id/college_id 用于数据范围过滤，建档时从学生档案同源带出。
CREATE TABLE IF NOT EXISTS keyed_student (
    id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id     BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    class_id       BIGINT        DEFAULT NULL            COMMENT '班级ID（冗余：辅导员本班范围）',
    college_id     BIGINT        DEFAULT NULL            COMMENT '学院ID（冗余：书记/院长本院范围）',
    category       TINYINT       NOT NULL                COMMENT '关注类别：1心理关注 2学业困难 3经济困难 4行为异常 5家庭变故 6其他',
    level          TINYINT       NOT NULL                COMMENT '关注等级：1一般 2重点 3紧急',
    reason         VARCHAR(1000) NOT NULL                COMMENT '建档原因',
    status         TINYINT       NOT NULL DEFAULT 0      COMMENT '状态：0在档 1已解除',
    resolve_reason VARCHAR(500)  DEFAULT NULL            COMMENT '解除原因（解除时必填）',
    resolve_by     BIGINT        DEFAULT NULL            COMMENT '解除人用户ID（→sys_user.id）',
    resolve_time   DATETIME      DEFAULT NULL            COMMENT '解除时间',
    creator_id     BIGINT        NOT NULL                COMMENT '建档人用户ID（→sys_user.id）',
    deleted        TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_student (student_id),
    KEY idx_status (status),
    KEY idx_category (category),
    KEY idx_college (college_id),
    KEY idx_class (class_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='重点建档学生表';

-- ── 表 2：keyed_record 跟踪帮扶记录（时间线，append-only）─────
-- 与 crisis_action 同源：只有 insert + 查询，没有 update/delete。
CREATE TABLE IF NOT EXISTS keyed_record (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    keyed_id    BIGINT        NOT NULL                COMMENT '重点档案ID（→keyed_student.id）',
    record_time DATETIME      NOT NULL                COMMENT '帮扶时间',
    content     VARCHAR(1000) NOT NULL                COMMENT '帮扶内容',
    helper_id   BIGINT        NOT NULL                COMMENT '帮扶人用户ID（→sys_user.id）',
    effect      VARCHAR(500)  DEFAULT NULL            COMMENT '帮扶效果',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_keyed (keyed_id, record_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='重点学生跟踪帮扶记录表';

-- ============================================================
-- 档案种子：2 份典型档案（心理关注-重点在档、学业困难-一般已解除）
-- 便于前端列表/详情/时间线直接有数据可看；正式环境请清空。
-- student_id=1（zhangsan，班级1/学院1）；reporter 用用户 2。
-- ============================================================
INSERT IGNORE INTO keyed_student
    (id, student_id, class_id, college_id, category, level, reason, status, creator_id)
VALUES
    (1, 1, 1, 1, 1, 2, '连续两周情绪低落、缺勤增多，已联系心理咨询中心介入，需持续跟踪观察。', 0, 2),
    (2, 1, 1, 1, 2, 1, '上学期两门课程不及格，已安排学习帮扶小组结对辅导，期末成绩回升后解除。', 1, 2);

UPDATE keyed_student SET resolve_reason = '期末两门课程全部通过，学业风险解除', resolve_by = 2, resolve_time = '2026-07-05 10:00:00'
WHERE id = 2 AND resolve_by IS NULL;

INSERT IGNORE INTO keyed_record (id, keyed_id, record_time, content, helper_id, effect) VALUES
    (1, 1, '2026-09-02 15:00:00', '与该生首次面谈，了解近期情绪状态与家庭情况', 2, '学生愿意表达，同意每周一次面谈'),
    (2, 1, '2026-09-09 14:30:00', '陪同学生前往校心理咨询中心，建立咨询档案', 2, '咨询中心安排每周固定咨询'),
    (3, 2, '2026-06-20 10:00:00', '组建学习帮扶小组，安排两门课程结对辅导', 2, '辅导计划已开始执行');

-- ============================================================
-- 权限点种子（显式 id 93~98，衔接组织 92）
-- 93 档案列表（页面入口） 94 建档 95 编辑 96 解除 97 跟踪记录 98 删除
-- 角色口径：管理员●、院长●全量、书记◐本院（无建档）、辅导员◐本班、学生不可见。
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (93, 0, '重点建档', 'C', '/keyed', 'keyed:case:list', 10),
    (94, 93, '建档', 'F', NULL, 'keyed:case:add', 1),
    (95, 93, '编辑', 'F', NULL, 'keyed:case:update', 2),
    (96, 93, '解除', 'F', NULL, 'keyed:case:resolve', 3),
    (97, 93, '跟踪记录', 'F', NULL, 'keyed:record:add', 4),
    (98, 93, '删除', 'F', NULL, 'keyed:case:delete', 5);

-- 自愈式授权（先删范围内不合规则的旧授权，再按规则重建——第 21~22 课定稿口径）
-- dean 本院（第 35 课口径：业务最高到院级，dean=书记同权）；secretary 本院列表/编辑/解除/跟踪（无建档/删除）；counselor 本班除删除外全操作；student 无权限。
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 93 AND 98
  AND NOT (
       (r.role_code = 'dean'       AND m.id BETWEEN 93 AND 98)
    OR (r.role_code = 'secretary'  AND m.id IN (93, 95, 96, 97))
    OR (r.role_code = 'counselor'  AND m.id IN (93, 94, 95, 96, 97))
    OR (r.role_code = 'admin'      AND m.id BETWEEN 93 AND 98)
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 93 AND 98
  AND (
       (r.role_code = 'dean'       AND m.id BETWEEN 93 AND 98)
    OR (r.role_code = 'secretary'  AND m.id IN (93, 95, 96, 97))
    OR (r.role_code = 'counselor'  AND m.id IN (93, 94, 95, 96, 97))
    OR (r.role_code = 'admin'      AND m.id BETWEEN 93 AND 98)
  );

-- ============================================================
-- 末尾自检（空库回放后人工核对）
-- ============================================================
SELECT 'keyed_student' AS item, COUNT(*) AS cnt FROM keyed_student
UNION ALL SELECT 'keyed_record', COUNT(*) FROM keyed_record
UNION ALL SELECT 'menu_93_98', COUNT(*) FROM sys_menu WHERE id BETWEEN 93 AND 98;