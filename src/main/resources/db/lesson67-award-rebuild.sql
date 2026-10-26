-- 第 67 课：评奖评优重建（教师发布奖项 → 学生报名 → 辅导员一审 → 二级审核）
-- ============================================================
-- 【背景】第 59 课已整体删除旧 award 模块；本课按新口径重建：
--   · 奖项院级（不做校级），按学年配置 6 条资格线；
--   · 报名快照 PU/活动次数/任职/综测排名/困难认定/处分；
--   · 两级审核：一审=辅导员（award:review:level1），二审=权限点 award:review:level2（默认 dean，可自行改授）。
-- 【幂等】旧结构检测：award_item 若存在但没有 academic_year，说明是旧表 → 先删再建；
--   新结构已存在则只补菜单/授权，不删业务数据。
-- ============================================================

-- ---------------------------------------------------------------------------
-- 1. 清理旧 award 菜单与授权（随后重建 137~142）
-- ---------------------------------------------------------------------------

use stuwork_manager_test;

DELETE rm FROM sys_role_menu rm
    JOIN sys_menu m ON m.id = rm.menu_id
    WHERE m.perms LIKE 'award:%' OR m.path LIKE '/award%';

DELETE FROM sys_menu
    WHERE perms LIKE 'award:%'
       OR path LIKE '/award%'
       OR path LIKE '/my-award%';

-- ---------------------------------------------------------------------------
-- 2. 旧表检测（仅当 award_item 存在且没有 min_pu 时删三表）
-- ---------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS drop_old_award67;
DELIMITER $$
CREATE PROCEDURE drop_old_award67()
BEGIN
    DECLARE old_col INT DEFAULT 0;
    DECLARE has_tbl INT DEFAULT 0;
    SELECT COUNT(*) INTO has_tbl FROM information_schema.tables
        WHERE table_schema = DATABASE() AND table_name = 'award_item';
    IF has_tbl > 0 THEN
        SELECT COUNT(*) INTO old_col FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'award_item' AND column_name = 'min_pu';
        IF old_col = 0 THEN
            DROP TABLE IF EXISTS award_review;
            DROP TABLE IF EXISTS award_application;
            DROP TABLE IF EXISTS award_item;
        END IF;
    END IF;
END$$
DELIMITER ;
CALL drop_old_award67();
DROP PROCEDURE IF EXISTS drop_old_award67;

-- ---------------------------------------------------------------------------
-- 3. 奖项
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS award_item (
    id                       BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    item_name                VARCHAR(100) NOT NULL                COMMENT '奖项名称',
    item_type                TINYINT      NOT NULL DEFAULT 1      COMMENT '类型：1奖学金 2荣誉称号 3其他',
    academic_year            VARCHAR(20)  NOT NULL                COMMENT '所属学年（如 2026-2027）',
    quota                    INT          NOT NULL DEFAULT 0      COMMENT '名额，0=不限',
    amount                   DECIMAL(10,2) DEFAULT NULL           COMMENT '金额（荣誉称号可空）',
    apply_start              DATETIME     NOT NULL                COMMENT '申报开始时间',
    apply_end                DATETIME     NOT NULL                COMMENT '申报截止时间',
    min_pu                   DECIMAL(6,1) DEFAULT NULL             COMMENT '最低已到账 PU（NULL=不限）',
    require_activity_category TINYINT     DEFAULT NULL             COMMENT '要求参与的活动类别（ActCategory；NULL=不限）',
    require_activity_count   INT          DEFAULT NULL             COMMENT '要求签到活动次数下限（NULL=不限）',
    require_org_role         TINYINT      DEFAULT NULL             COMMENT '要求组织职务上限码（1负责人…5成员；NULL=不限）',
    require_assess_rank_type TINYINT      DEFAULT NULL             COMMENT '综测排名口径：1班排 2院排（NULL=不限）',
    require_assess_rank      INT          DEFAULT NULL             COMMENT '综测名次上限（NULL=不限）',
    require_difficulty_level VARCHAR(10)  DEFAULT NULL             COMMENT '要求困难认定等级（NULL=不限）',
    require_no_discipline    TINYINT      NOT NULL DEFAULT 0      COMMENT '是否把“无未解除处分”设为硬门槛：0否 1是',
    college_id               BIGINT       NOT NULL                COMMENT '主办学院（院级奖项）',
    publisher_id             BIGINT       NOT NULL                COMMENT '发布人（sys_user.id）',
    status                   TINYINT      NOT NULL DEFAULT 0      COMMENT '0草稿 1申报中 2审核中 3已结束 9已取消',
    remark                   VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted                  TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    KEY idx_year_status (academic_year, status),
    KEY idx_college (college_id),
    KEY idx_publisher (publisher_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优奖项（院级）';

-- ---------------------------------------------------------------------------
-- 4. 报名申请（含资格快照）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS award_application (
    id                          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    item_id                     BIGINT       NOT NULL                COMMENT '奖项 ID',
    student_id                  BIGINT       NOT NULL                COMMENT '学生档案 ID',
    apply_reason                VARCHAR(1000) DEFAULT NULL            COMMENT '申请理由',
    pu_snapshot                 DECIMAL(6,1) NOT NULL DEFAULT 0      COMMENT '报名时已到账 PU 快照',
    activity_count_snapshot     INT          NOT NULL DEFAULT 0      COMMENT '报名时签到活动次数快照',
    org_role_snapshot           TINYINT      DEFAULT NULL            COMMENT '报名时最高组织职务快照',
    assess_class_rank_snapshot  INT          DEFAULT NULL            COMMENT '报名时班排快照',
    assess_college_rank_snapshot INT         DEFAULT NULL            COMMENT '报名时院排快照',
    difficulty_snapshot         VARCHAR(10)  DEFAULT NULL            COMMENT '报名时困难认定等级快照',
    discipline_snapshot         TINYINT      NOT NULL DEFAULT 0      COMMENT '报名时是否存在未解除处分：0否 1是',
    status                      TINYINT      NOT NULL DEFAULT 0      COMMENT '0待一审 1一审通过待二审 2二审通过 3一审驳回 4二审驳回',
    review_remark               VARCHAR(500) DEFAULT NULL            COMMENT '最近一次审核意见',
    apply_time                  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报名时间',
    update_time                 DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted                     TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_student (item_id, student_id),
    KEY idx_item_status (item_id, status),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优报名申请';

-- ---------------------------------------------------------------------------
-- 5. 审核留痕（append-only，level 1=辅导员 / 2=二级审核）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS award_review (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    application_id BIGINT       NOT NULL                COMMENT '报名申请 ID',
    level          TINYINT      NOT NULL                COMMENT '审核层级：1一审（辅导员） 2二审（可配置教师）',
    reviewer_id    BIGINT       NOT NULL                COMMENT '审核人（sys_user.id）',
    conclusion     TINYINT      NOT NULL                COMMENT '结论：1通过 0驳回',
    opinion        VARCHAR(500) DEFAULT NULL            COMMENT '审核意见',
    review_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审核时间',
    PRIMARY KEY (id),
    KEY idx_application (application_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优审核留痕';

-- ---------------------------------------------------------------------------
-- 6. 菜单与授权
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (137, 1, '评奖评优', 'C', '/award', 'award:item:list', 21),
    (143, 137, '奖项配置', 'F', NULL, 'award:item:manage', 1),
    (139, 137, '一级审核', 'F', NULL, 'award:review:level1', 2),
    (140, 137, '二级审核', 'F', NULL, 'award:review:level2', 3),
    (141, 1, '我的评奖', 'C', '/my-award', 'award:my:list', 22),
    (142, 141, '报名', 'F', NULL, 'award:apply:add', 1);

-- 默认授权：
--   137 列表：dean / secretary / counselor / admin
--   138 配置：dean / admin
--   139 一审：counselor / admin
--   140 二审：dean / admin（后续可在菜单权限中改授其他教师角色）
--   141/142 学生：student / student_admin
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m ON m.perms = 'award:item:list'
WHERE r.role_code IN ('dean', 'secretary', 'counselor', 'admin');

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m ON m.perms = 'award:item:manage'
WHERE r.role_code IN ('dean', 'admin');

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m ON m.perms = 'award:review:level1'
WHERE r.role_code IN ('counselor', 'admin');

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m ON m.perms = 'award:review:level2'
WHERE r.role_code IN ('dean', 'admin');

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m ON m.perms IN ('award:my:list', 'award:apply:add')
WHERE r.role_code IN ('student', 'student_admin');
