-- 第 57 课：请假审批"多层级"可配置（级别数不限，每级可配角色与天数上限）
-- ============================================================
-- 【为什么改】第 56 课用三个 sys_config 键固定了"一级/二级 + 一个阈值"，层级数量写死为 2。
--   实际学工流程常常是"辅导员 → 学工书记 → 院长（按天数往上走）"，层级数应可自配。
--
-- 【新模型】
--   leave_flow_level（审批层级表）：
--     level_no   级别序号 1..N（连续）
--     role_codes 本级审批角色（逗号分隔角色编码，如 counselor / secretary）
--     max_days   本级负责的请假天数上限；超过则进入下一级；NULL = 不设上限（必须是最后一级）
--   leave_apply.current_level：该单当前停在第几级（状态机不变，级别是独立维度）
--
-- 【状态机口径变化（第 57 课）】
--   status=1 由"待辅导员审批"改为**"审批中"**（走到第几级看 current_level）；
--   status=2（旧"待书记审批"）退役：存量 status=2 的数据迁移为 status=1 + current_level=2。
--   已批准 3 / 已驳回 4 / 已撤销 7 语义不变，仍是终态。
--
-- 【幂等】建表 IF NOT EXISTS；加列用 information_schema 判存在的临时存储过程
--   （MySQL 8 的 ADD COLUMN 没有 IF NOT EXISTS）；数据迁移用 UPDATE 的 WHERE 条件收敛。
-- ⚠️ 本文件含 DELIMITER（mysql 客户端指令）→ 必须用 CLI 执行，不能用 MCP 单语句执行：
--    mysql -uroot -p123456 --default-character-set=utf8mb4 stuwork_manager < lesson57-leave-flow-levels.sql

-- ---------------------------------------------------------------------------
-- 1. 审批层级表
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS leave_flow_level (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    level_no    INT          NOT NULL                COMMENT '级别序号 1..N（连续，越小越先审批）',
    role_codes  VARCHAR(200) NOT NULL                COMMENT '本级审批角色编码（逗号分隔，如 counselor,dean）',
    max_days    DECIMAL(4,1) DEFAULT NULL            COMMENT '本级负责的天数上限；超过转下一级；NULL=不限（仅最后一级）',
    remark      VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_level_no (level_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='请假审批层级配置（管理员可配，管理员在系统管理页面维护）';

-- 从第 56 课的旧配置迁移出默认两级（键不存在时回落默认值；已存在层级则跳过）
INSERT IGNORE INTO leave_flow_level (level_no, role_codes, max_days, remark)
SELECT 1,
       COALESCE((SELECT config_value FROM sys_config WHERE config_key = 'leave.approval.level1.roles'), 'counselor'),
       COALESCE((SELECT CAST(config_value AS DECIMAL(4,1)) FROM sys_config WHERE config_key = 'leave.maxDays'), 3.0),
       '第 57 课从旧配置迁移：一级审批'
WHERE NOT EXISTS (SELECT 1 FROM leave_flow_level WHERE level_no = 1);

INSERT IGNORE INTO leave_flow_level (level_no, role_codes, max_days, remark)
SELECT 2,
       COALESCE((SELECT config_value FROM sys_config WHERE config_key = 'leave.approval.level2.roles'), 'secretary'),
       NULL,
       '第 57 课从旧配置迁移：二级审批（不设上限）'
WHERE NOT EXISTS (SELECT 1 FROM leave_flow_level WHERE level_no = 2);

-- ---------------------------------------------------------------------------
-- 2. leave_apply 增加 current_level（当前审批级别）
-- ---------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS add_col_if_absent57;
DELIMITER $$
CREATE PROCEDURE add_col_if_absent57(IN tbl VARCHAR(64), IN col VARCHAR(64), IN def TEXT)
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = col) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD COLUMN `', col, '` ', def);
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
END IF;
END$$
DELIMITER ;

CALL add_col_if_absent57('leave_apply', 'current_level',
    'INT NOT NULL DEFAULT 1 COMMENT ''当前审批级别（第 57 课：多层级流程；status=1 时有效）''');
DROP PROCEDURE IF EXISTS add_col_if_absent57;

-- ---------------------------------------------------------------------------
-- 3. 存量数据迁移（幂等：条件收敛，重复执行不再命中）
--    status=2（旧"待书记审批"）→ status=1（审批中）+ current_level=2
-- ---------------------------------------------------------------------------
UPDATE leave_apply SET current_level = 2 WHERE status = 2;
UPDATE leave_apply SET status = 1 WHERE status = 2;

-- ---------------------------------------------------------------------------
-- 4. 退役第 56 课的 sys_config 键（配置已迁到 leave_flow_level，留着会与页面配置打架）
-- ---------------------------------------------------------------------------
DELETE FROM sys_config WHERE config_key IN (
    'leave.approval.level1.roles',
    'leave.approval.level2.roles',
    'leave.maxDays'
);
