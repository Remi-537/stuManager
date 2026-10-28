-- ============================================================================
-- 第 81 课：征兵导入支持真实工作文件（退役复学汇总表 / 征兵工作资料）
--
-- 背景：真实下发文件与系统模板存在标题行偏移、列序差异与字段缺口：
--   ① 学费补偿汇总：与学生关系、持卡人手机号、联系人手机号、补偿明细无对应列；
--   ② 退役学生助学金汇总：在校就读时间、退役身份、参加何种考试、退役证书编号、
--      助学金档次/学年/学期无对应列；
--   ③ 信息采集表：父亲/母亲姓名与身份证、家庭优待金领取人称谓与姓名无对应列；
--   ④ 政审统计（政审表寄送记录）为独立数据，无学生主键，需独立表。
--
-- 本脚本：
--   ① enlist_record 扩展上述列（全部可空，幂等）；
--   ② 新增 enlist_political_review 政审统计表。
--
-- 目标库：stuwork_manager / stuwork_manager_test（由调用方选择，不写 USE）
-- ⚠️ 必须带 --default-character-set=utf8mb4 执行，否则中文注释会乱码：
--    mysql --default-character-set=utf8mb4 -uroot -p 库名 < 本文件
-- 幂等：扩展列先查 information_schema.COLUMNS，新表 CREATE TABLE IF NOT EXISTS，可重复执行。
-- ============================================================================

SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 一、enlist_record 扩展列
-- ---------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS add_enlist_column_81;

DELIMITER $$
CREATE PROCEDURE add_enlist_column_81(IN col_name VARCHAR(64), IN col_ddl TEXT)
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

-- ① 学费补偿汇总（应征入伍学费补偿）
CALL add_enlist_column_81('compensation_detail', '`compensation_detail` varchar(500) DEFAULT NULL COMMENT ''补偿明细'' AFTER `compensation_amount`');
CALL add_enlist_column_81('relationship', '`relationship` varchar(50) DEFAULT NULL COMMENT ''与学生关系（持卡人）'' AFTER `compensation_detail`');
CALL add_enlist_column_81('card_holder_phone', '`card_holder_phone` varchar(20) DEFAULT NULL COMMENT ''持卡人手机号'' AFTER `relationship`');
CALL add_enlist_column_81('contact_person_phone', '`contact_person_phone` varchar(20) DEFAULT NULL COMMENT ''联系人手机号'' AFTER `card_holder_phone`');

-- ② 退役学生助学金汇总
CALL add_enlist_column_81('study_duration', '`study_duration` varchar(50) DEFAULT NULL COMMENT ''在校就读时间（1个月/2个月等）'' AFTER `resume_education_level`');
CALL add_enlist_column_81('retire_identity', '`retire_identity` varchar(20) DEFAULT NULL COMMENT ''退役身份（士兵/士官/军官）'' AFTER `study_duration`');
CALL add_enlist_column_81('entrance_exam', '`entrance_exam` varchar(50) DEFAULT NULL COMMENT ''参加何种考试考入本校'' AFTER `retire_identity`');
CALL add_enlist_column_81('retire_cert_no', '`retire_cert_no` varchar(50) DEFAULT NULL COMMENT ''退役证书编号'' AFTER `entrance_exam`');
CALL add_enlist_column_81('grant_level', '`grant_level` varchar(20) DEFAULT NULL COMMENT ''助学金档次（一档/二档/三档）'' AFTER `grant_amount`');
CALL add_enlist_column_81('grant_year', '`grant_year` varchar(20) DEFAULT NULL COMMENT ''助学金学年（如 2025-2026）'' AFTER `grant_level`');
CALL add_enlist_column_81('grant_term', '`grant_term` varchar(20) DEFAULT NULL COMMENT ''助学金学期（秋季学期/春季学期）'' AFTER `grant_year`');

-- ③ 信息采集表（家长信息 / 家庭优待金）
CALL add_enlist_column_81('father_name', '`father_name` varchar(50) DEFAULT NULL COMMENT ''父亲姓名'' AFTER `father_phone`');
CALL add_enlist_column_81('father_id_card', '`father_id_card` varchar(18) DEFAULT NULL COMMENT ''父亲身份证号'' AFTER `father_name`');
CALL add_enlist_column_81('mother_name', '`mother_name` varchar(50) DEFAULT NULL COMMENT ''母亲姓名'' AFTER `mother_phone`');
CALL add_enlist_column_81('mother_id_card', '`mother_id_card` varchar(18) DEFAULT NULL COMMENT ''母亲身份证号'' AFTER `mother_name`');
CALL add_enlist_column_81('preferential_title', '`preferential_title` varchar(20) DEFAULT NULL COMMENT ''家庭优待金领取人称谓'' AFTER `mother_id_card`');
CALL add_enlist_column_81('preferential_name', '`preferential_name` varchar(50) DEFAULT NULL COMMENT ''家庭优待金领取人姓名'' AFTER `preferential_title`');

DROP PROCEDURE IF EXISTS add_enlist_column_81;

-- ---------------------------------------------------------------------------
-- 二、政审统计表（政审表寄送记录，无学生主键，按批次/学院/班级登记）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `enlist_political_review` (
    `id`               bigint       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `apply_year`       varchar(4)   NOT NULL COMMENT '应征年份（导入时选择）',
    `batch`            varchar(50)  DEFAULT NULL COMMENT '批次（春季/秋季）',
    `college_name`     varchar(100) DEFAULT NULL COMMENT '学院名称',
    `class_name`       varchar(100) DEFAULT NULL COMMENT '班级（专业全称）',
    `class_teacher`    varchar(50)  DEFAULT NULL COMMENT '班主任',
    `review_students`  varchar(500) DEFAULT NULL COMMENT '政审学生',
    `education_status` varchar(30)  DEFAULT NULL COMMENT '学历情况（毕业班/在校生/毕业生）',
    `schooling_years`  varchar(20)  DEFAULT NULL COMMENT '学制（专科二年/本科4年等）',
    `tracking_no`      varchar(50)  DEFAULT NULL COMMENT '邮政运单号',
    `receiver`         varchar(50)  DEFAULT NULL COMMENT '收件人',
    `receiver_address` varchar(200) DEFAULT NULL COMMENT '收件地址',
    `sender`           varchar(50)  DEFAULT NULL COMMENT '寄件人',
    `remark`           varchar(500) DEFAULT NULL COMMENT '备注',
    `deleted`          tinyint      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删除',
    `create_time`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`      datetime     DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_year` (`apply_year`),
    KEY `idx_tracking` (`tracking_no`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '征兵政审统计';

-- ---------------------------------------------------------------------------
-- 三、自检
-- ---------------------------------------------------------------------------
SELECT '征兵第81课扩展列' AS 指标, COUNT(*) AS 值
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME = 'enlist_record'
  AND COLUMN_NAME IN ('compensation_detail', 'relationship', 'card_holder_phone',
                      'contact_person_phone', 'study_duration', 'retire_identity',
                      'entrance_exam', 'retire_cert_no', 'grant_level', 'grant_year',
                      'grant_term', 'father_name', 'father_id_card', 'mother_name',
                      'mother_id_card', 'preferential_title', 'preferential_name')
UNION ALL
SELECT '政审统计表', COUNT(*)
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'enlist_political_review';
