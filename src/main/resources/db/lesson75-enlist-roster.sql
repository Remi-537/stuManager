-- ============================================================================
-- 第 75 课：征兵花名册与学费资助
--
-- 背景（docs/需求对接.md「5、征兵」）：
--   征兵分地方入伍和学校入伍；需要维护入伍通知书、学费减免表格（是否寄送）、
--   助学金是否发放及金额、学费是否补偿及金额；学生可查看本人记录并上传材料。
--
-- 本脚本：
--   ① enlist_record 扩展花名册 / 资助 / 汇总字段（source 区分地方/学校入伍）；
--   ② 新增 enlist_attachment 附件表（材料元数据，文件本体仍走 /file/upload）；
--   ③ 新增权限：enlist:record:import / export / edit，授权 admin/书记/辅导员/院长。
--
-- 目标库：stuwork_manager / stuwork_manager_test（由调用方选择，不写 USE）
-- ⚠️ 必须带 --default-character-set=utf8mb4 执行，否则中文注释会乱码：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager_test < 本文件
-- 幂等：扩展列先查 information_schema.COLUMNS，附件表 CREATE TABLE IF NOT EXISTS，
--       菜单/授权 INSERT IGNORE，可重复执行。
-- ============================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 一、enlist_record 扩展列
-- ---------------------------------------------------------------------------
use stuwork_manager_test

DROP PROCEDURE IF EXISTS add_enlist_column;

DELIMITER $$
CREATE PROCEDURE add_enlist_column(IN col_name VARCHAR(64), IN col_ddl TEXT)
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'enlist_record'
          AND COLUMN_NAME = col_name
    ) THEN
        SET @ddl = CONCAT('ALTER TABLE `enlist_record` ADD COLUMN ', col_ddl);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL add_enlist_column('source', '`source` tinyint NOT NULL DEFAULT 1 COMMENT ''入伍来源：1地方入伍 2学校入伍'' AFTER `branch`');
CALL add_enlist_column('batch', '`batch` varchar(50) DEFAULT NULL COMMENT ''批次'' AFTER `source`');
CALL add_enlist_column('native_place', '`native_place` varchar(100) DEFAULT NULL COMMENT ''籍贯（县级市）'' AFTER `batch`');
CALL add_enlist_column('mother_phone', '`mother_phone` varchar(20) DEFAULT NULL COMMENT ''母亲号码'' AFTER `contact_phone`');
CALL add_enlist_column('father_phone', '`father_phone` varchar(20) DEFAULT NULL COMMENT ''父亲电话'' AFTER `mother_phone`');
CALL add_enlist_column('home_address', '`home_address` varchar(200) DEFAULT NULL COMMENT ''家庭详细地址'' AFTER `father_phone`');
CALL add_enlist_column('enroll_date', '`enroll_date` date DEFAULT NULL COMMENT ''入学时间'' AFTER `home_address`');
CALL add_enlist_column('expected_graduate_date', '`expected_graduate_date` date DEFAULT NULL COMMENT ''拟毕业时间'' AFTER `enroll_date`');
CALL add_enlist_column('education_level', '`education_level` varchar(30) DEFAULT NULL COMMENT ''学历层次'' AFTER `expected_graduate_date`');
CALL add_enlist_column('suspended', '`suspended` tinyint DEFAULT NULL COMMENT ''是否休学：0否 1是'' AFTER `education_level`');
CALL add_enlist_column('enlist_place', '`enlist_place` varchar(100) DEFAULT NULL COMMENT ''应征地（县级市）'' AFTER `suspended`');
CALL add_enlist_column('notice_no', '`notice_no` varchar(50) DEFAULT NULL COMMENT ''入伍通知书编号'' AFTER `enlist_place`');
CALL add_enlist_column('material_status', '`material_status` varchar(200) DEFAULT NULL COMMENT ''材料收缴情况'' AFTER `notice_no`');
CALL add_enlist_column('schooling_years', '`schooling_years` varchar(10) DEFAULT NULL COMMENT ''学制（2/3/4 等）'' AFTER `material_status`');
CALL add_enlist_column('retire_time', '`retire_time` date DEFAULT NULL COMMENT ''退役时间'' AFTER `enlist_time`');
CALL add_enlist_column('resume_time', '`resume_time` date DEFAULT NULL COMMENT ''复学时间'' AFTER `retire_time`');
CALL add_enlist_column('graduate_time', '`graduate_time` date DEFAULT NULL COMMENT ''毕业时间'' AFTER `resume_time`');
CALL add_enlist_column('resume_years', '`resume_years` varchar(10) DEFAULT NULL COMMENT ''复学就读年限'' AFTER `graduate_time`');
CALL add_enlist_column('resume_education_level', '`resume_education_level` varchar(30) DEFAULT NULL COMMENT ''复学就读学历层次'' AFTER `resume_years`');
CALL add_enlist_column('retire_tuition_due', '`retire_tuition_due` decimal(10,2) DEFAULT NULL COMMENT ''退役复学应缴学费'' AFTER `resume_education_level`');
CALL add_enlist_column('tuition_aid_amount', '`tuition_aid_amount` decimal(10,2) DEFAULT NULL COMMENT ''学费资助金额'' AFTER `retire_tuition_due`');
CALL add_enlist_column('tuition_reduce_detail', '`tuition_reduce_detail` varchar(500) DEFAULT NULL COMMENT ''减免明细'' AFTER `tuition_aid_amount`');
CALL add_enlist_column('tuition_reduce_form_sent', '`tuition_reduce_form_sent` tinyint DEFAULT NULL COMMENT ''学费减免表格是否寄送：0否 1是'' AFTER `tuition_reduce_detail`');
CALL add_enlist_column('grant_paid', '`grant_paid` tinyint DEFAULT NULL COMMENT ''助学金是否发放：0否 1是'' AFTER `tuition_reduce_form_sent`');
CALL add_enlist_column('grant_amount', '`grant_amount` decimal(10,2) DEFAULT NULL COMMENT ''助学金金额'' AFTER `grant_paid`');
CALL add_enlist_column('tuition_compensated', '`tuition_compensated` tinyint DEFAULT NULL COMMENT ''学费是否补偿：0否 1是'' AFTER `grant_amount`');
CALL add_enlist_column('compensation_amount', '`compensation_amount` decimal(10,2) DEFAULT NULL COMMENT ''学费补偿金额'' AFTER `tuition_compensated`');
CALL add_enlist_column('card_holder', '`card_holder` varchar(50) DEFAULT NULL COMMENT ''持卡人姓名'' AFTER `compensation_amount`');
CALL add_enlist_column('bank_card_no', '`bank_card_no` varchar(50) DEFAULT NULL COMMENT ''银行卡号'' AFTER `card_holder`');
CALL add_enlist_column('bank_branch', '`bank_branch` varchar(200) DEFAULT NULL COMMENT ''开户行（支行）'' AFTER `bank_card_no`');
CALL add_enlist_column('update_time', '`update_time` datetime DEFAULT NULL COMMENT ''更新时间'' AFTER `create_time`');

DROP PROCEDURE IF EXISTS add_enlist_column;

-- 批次筛选索引（同样幂等）
SET @has_batch_index := (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'enlist_record' AND INDEX_NAME = 'idx_batch'
);
SET @ddl := IF(@has_batch_index = 0,
    'ALTER TABLE `enlist_record` ADD KEY `idx_batch` (`batch`)',
    'DO 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------------------------
-- 二、征兵附件表（入伍通知书、学费减免表格等材料的元数据）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `enlist_attachment` (
    `id`          bigint       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `enlist_id`   bigint       NOT NULL COMMENT '征兵记录ID（→enlist_record.id）',
    `file_name`   varchar(200) NOT NULL COMMENT '原始文件名（仅展示与下载名）',
    `file_url`    varchar(500) NOT NULL COMMENT '访问地址（/file/view/... 或 OSS 公网地址）',
    `file_size`   bigint       NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
    `sort_no`     int          NOT NULL DEFAULT 0 COMMENT '展示顺序',
    `create_time` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_enlist` (`enlist_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '征兵材料附件';

-- ---------------------------------------------------------------------------
-- 三、权限：导入 / 导出 / 信息维护
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`)
VALUES (144, 100, '征兵导入', 'F', NULL, 'enlist:record:import', 4, 0, '2026-10-27 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`)
VALUES (145, 100, '征兵导出', 'F', NULL, 'enlist:record:export', 5, 0, '2026-10-27 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`)
VALUES (146, 100, '信息维护', 'F', NULL, 'enlist:record:edit', 6, 0, '2026-10-27 10:00:00');

-- 角色授权：1 admin、2 书记、3 辅导员、11 院长
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1500, 1, 144);
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1501, 1, 145);
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1502, 1, 146);
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1503, 2, 144);
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1504, 2, 145);
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1505, 2, 146);
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1506, 3, 144);
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1507, 3, 145);
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1508, 3, 146);
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1509, 11, 144);
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1510, 11, 145);
INSERT IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1511, 11, 146);

-- ---------------------------------------------------------------------------
-- 四、自检
-- ---------------------------------------------------------------------------
SELECT '征兵扩展列' AS 指标, COUNT(*) AS 值
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'enlist_record'
  AND COLUMN_NAME IN ('source', 'batch', 'native_place', 'mother_phone', 'father_phone',
                      'home_address', 'enroll_date', 'expected_graduate_date', 'education_level',
                      'suspended', 'enlist_place', 'notice_no', 'material_status', 'schooling_years',
                      'retire_time', 'resume_time', 'graduate_time', 'resume_years',
                      'resume_education_level', 'retire_tuition_due', 'tuition_aid_amount',
                      'tuition_reduce_detail', 'tuition_reduce_form_sent', 'grant_paid', 'grant_amount',
                      'tuition_compensated', 'compensation_amount', 'card_holder', 'bank_card_no',
                      'bank_branch', 'update_time')
UNION ALL
SELECT '征兵附件表', COUNT(*)
FROM information_schema.tables
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'enlist_attachment'
UNION ALL
SELECT '征兵新权限', COUNT(*)
FROM sys_menu
WHERE id IN (144, 145, 146);
