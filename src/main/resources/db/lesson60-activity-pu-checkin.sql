-- ⚠️ 已废弃（第 78 课）：活动扫码签到/签退已整体移除；本文件仅作历史参考，请勿在新库执行。
--    现行库结构以 init-full.sql 为准；已有库执行 lesson78-remove-activity-checkin.sql。
-- ============================================================

-- 第 60 课：活动 PU 分（角色分档 + 待发放确认）+ 二维码签到/签退 数据库地基
-- ============================================================
-- 口径（用户确认）：
--   ① PU 档位由**管理员统一配置**，学生报名时**选角色**，按所选档位分值计分；
--   ② 活动发布可配 **是否签退**；开签退的活动**签退成功才计分**（只签到不计）；
--   ③ 签到/签退只产生**待发放**，必须由**主办组织管理员确认发放**后才到账（支持多选批量/一键全发）；
--   ④ 签到鉴权走 Sa-Token 登录态，二维码 token 只是"哪个活动 + 未过期"，不能替他人签到。
--
-- 幂等：建表 IF NOT EXISTS；加列用 information_schema 判存在的临时存储过程；授权 INSERT IGNORE。
-- ⚠️ 含 DELIMITER → 必须 CLI 执行：
--    mysql -uroot -p123456 --default-character-set=utf8mb4 stuwork_manager < lesson60-activity-pu-checkin.sql

-- ---------------------------------------------------------------------------
-- 1. PU 角色档位（管理员在系统管理里维护：观众/参赛者/组织者…）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS act_pu_role (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id BIGINT       DEFAULT NULL            COMMENT '归属活动：NULL=全局模板；非空=该活动自定义身份',
    role_code   VARCHAR(30)  NOT NULL                COMMENT '角色编码，如 audience/player/organizer',
    role_name   VARCHAR(30)  NOT NULL                COMMENT '角色名称：观众/参赛者/组织者',
    default_pu  DECIMAL(4,1) NOT NULL DEFAULT 0      COMMENT '默认 PU（活动未覆盖时用它）',
    sort        INT          NOT NULL DEFAULT 0      COMMENT '显示排序',
    status      TINYINT      NOT NULL DEFAULT 0      COMMENT '0启用 1停用',
    remark      VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code),
    KEY idx_pu_role_activity (activity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动 PU 角色档位（全局模板 + 活动专属身份）';

INSERT IGNORE INTO act_pu_role (role_code, role_name, default_pu, sort, status, remark) VALUES
    ('audience',    '观众',   0.5, 1, 0, '到场观赛/旁听'),
    ('player',      '参赛者', 1.0, 2, 0, '上场参赛/登台演出'),
    ('volunteer',   '志愿者', 1.0, 3, 0, '现场服务与保障'),
    ('organizer',   '组织者', 2.0, 4, 0, '策划与执行（含社团干事）');

-- ---------------------------------------------------------------------------
-- 2. 活动：主办组织 + 签到/签退开关与窗口 + PU 兜底单值
-- ---------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS add_col_if_absent60;
DELIMITER $$
CREATE PROCEDURE add_col_if_absent60(IN tbl VARCHAR(64), IN col VARCHAR(64), IN def TEXT)
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = col) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD COLUMN `', col, '` ', def);
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
END IF;
END$$
DELIMITER ;

CALL add_col_if_absent60('act_activity', 'org_unit_id',
    'BIGINT DEFAULT NULL COMMENT ''主办组织（→org_unit.id；NULL=学院/校级活动）''');
CALL add_col_if_absent60('act_activity', 'pu_score',
    'DECIMAL(4,1) NOT NULL DEFAULT 0 COMMENT ''兜底 PU 单值（未启用角色档位时使用；0=不计分）''');
CALL add_col_if_absent60('act_activity', 'need_checkout',
    'TINYINT NOT NULL DEFAULT 0 COMMENT ''是否需要签退：0否 1是（开签退的活动签退成功才计分）''');
CALL add_col_if_absent60('act_activity', 'checkin_advance_minutes',
    'INT NOT NULL DEFAULT 30 COMMENT ''可提前签到分钟（相对 start_time）''');
CALL add_col_if_absent60('act_activity', 'checkin_delay_minutes',
    'INT NOT NULL DEFAULT 30 COMMENT ''可延后签到分钟（相对 end_time）''');
CALL add_col_if_absent60('act_activity', 'checkout_advance_minutes',
    'INT NOT NULL DEFAULT 0 COMMENT ''可提前签退分钟（相对 end_time）''');
CALL add_col_if_absent60('act_activity', 'checkout_delay_minutes',
    'INT NOT NULL DEFAULT 30 COMMENT ''可延后签退分钟（相对 end_time）''');

-- ---------------------------------------------------------------------------
-- 3. 活动开放的 PU 档位（发布者勾选并可按活动覆盖分值）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS act_activity_pu_role (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id BIGINT       NOT NULL                COMMENT '活动 ID（→act_activity.id）',
    pu_role_id  BIGINT       NOT NULL                COMMENT '档位 ID（→act_pu_role.id）',
    pu_score    DECIMAL(4,1) DEFAULT NULL            COMMENT '本活动该档位分值（NULL=取档位默认值）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_activity_role (activity_id, pu_role_id),
    KEY idx_activity (activity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动开放的 PU 角色档位';

-- ---------------------------------------------------------------------------
-- 4. 报名：所选角色 + 签到/签退 + PU 快照
-- ---------------------------------------------------------------------------
CALL add_col_if_absent60('act_signup', 'pu_role_id',
    'BIGINT DEFAULT NULL COMMENT ''报名时选择的 PU 角色档位（→act_pu_role.id）''');
CALL add_col_if_absent60('act_signup', 'checkin_time',
    'DATETIME DEFAULT NULL COMMENT ''签到时间''');
CALL add_col_if_absent60('act_signup', 'checkin_type',
    'TINYINT DEFAULT NULL COMMENT ''签到方式：1扫码 2教师补签''');
CALL add_col_if_absent60('act_signup', 'checkout_time',
    'DATETIME DEFAULT NULL COMMENT ''签退时间''');
CALL add_col_if_absent60('act_signup', 'checkout_type',
    'TINYINT DEFAULT NULL COMMENT ''签退方式：1扫码 2教师补签''');
CALL add_col_if_absent60('act_signup', 'pu_score',
    'DECIMAL(4,1) DEFAULT NULL COMMENT ''计分快照（按所选档位定格；NULL=未计分）''');

DROP PROCEDURE IF EXISTS add_col_if_absent60;

-- ---------------------------------------------------------------------------
-- 5. PU 流水（唯一事实源；发放需确认 → status）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS act_pu_ledger (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id   BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    source_type  TINYINT      NOT NULL                COMMENT '来源：1活动 2组织任职 3其他',
    source_id    BIGINT       DEFAULT NULL            COMMENT '来源业务ID（活动ID / org_member.id…）',
    pu_role_id   BIGINT       DEFAULT NULL            COMMENT '活动来源时的角色档位（→act_pu_role.id）',
    pu_score     DECIMAL(4,1) NOT NULL                COMMENT '分值，可正可负（负=冲正）',
    status       TINYINT      NOT NULL DEFAULT 0      COMMENT '发放状态：0待发放 1已到账 2已撤销',
    occur_date   DATE         NOT NULL                COMMENT '发生日期（学年窗口按它过滤）',
    academic_year VARCHAR(20) NOT NULL                COMMENT '学年，如 2026-2027（入库定格）',
    reverse_of   BIGINT       DEFAULT NULL            COMMENT '冲正指向的原流水ID',
    issue_by     BIGINT       DEFAULT NULL            COMMENT '确认发放人（组织管理员/教师兜底）',
    issue_time   DATETIME     DEFAULT NULL            COMMENT '发放时间',
    issue_remark VARCHAR(255) DEFAULT NULL            COMMENT '发放备注',
    remark       VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_source (source_type, source_id, student_id),
    KEY idx_student_year (student_id, academic_year, status),
    KEY idx_source_status (source_type, source_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='PU 流水（待发放→已到账；撤销用负值冲正）';

-- ---------------------------------------------------------------------------
-- 6. 签到二维码 token（短时效；鉴权仍走 Sa-Token 登录态）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS act_checkin_token (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id BIGINT      NOT NULL                COMMENT '活动 ID',
    token       VARCHAR(64) NOT NULL                COMMENT '随机 token（二维码内容，非鉴权凭证）',
    purpose     TINYINT     NOT NULL DEFAULT 1      COMMENT '用途：1签到 2签退',
    expire_time DATETIME    NOT NULL                COMMENT '过期时间',
    status      TINYINT     NOT NULL DEFAULT 1      COMMENT '1有效 2已失效（刷新/手动作废）',
    created_by  BIGINT      NOT NULL                COMMENT '生成人（sys_user.id）',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_token (token),
    KEY idx_activity_status (activity_id, purpose, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动签到/签退二维码 token';

-- ---------------------------------------------------------------------------
-- 7. 权限：club_leader 可办活动（限本组织由 Service 复核）；PU 档位配置菜单给 admin
-- ---------------------------------------------------------------------------
-- ① 复用既有 activity:manage 权限点，追加 club_leader
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'club_leader' AND m.perms = 'activity:manage';

-- ② 新增「活动 PU 档位」菜单（系统管理 → M2；admin 专属）
--    ⚠️ id 取 136：130~135 已被教师/学生相关菜单占用（曾用 130 被 INSERT IGNORE 静默跳过，实测踩到）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (136, 1, '活动PU档位', 'C', '/pu-role', 'activity:pu:role', 20);

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND m.perms = 'activity:pu:role';
