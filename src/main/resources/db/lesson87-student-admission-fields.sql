-- =============================================================================
-- 第 87 课：新生录取字段扩展
-- 目标：stu_student 承接录取表格的全部字段；出生日期保持可空。
-- 说明：本脚本作用于当前开发库 stuwork_manager_test；生产执行前请改库名。
-- =============================================================================

USE stuwork_manager_test;
SET NAMES utf8mb4;

SET @db := DATABASE();

-- 出生日期保持可空（原始 DDL 已可空时，本句无副作用）
ALTER TABLE `stu_student` MODIFY COLUMN `birth_date` date DEFAULT NULL COMMENT '出生日期';

-- 录取相关扩展字段：一次判重后批量 ADD，避免重复执行报错
SET @sql := IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = @db AND table_name = 'stu_student'
                  AND column_name = 'admission_notice_no') = 0,
    'ALTER TABLE `stu_student`
        ADD COLUMN `admission_notice_no` varchar(50) DEFAULT NULL COMMENT ''录取通知书编号'' AFTER `candidate_no`,
        ADD COLUMN `foreign_language` varchar(50) DEFAULT NULL COMMENT ''外语语种'' AFTER `admission_notice_no`,
        ADD COLUMN `specialty` varchar(500) DEFAULT NULL COMMENT ''考生特长'' AFTER `foreign_language`,
        ADD COLUMN `volunteer_no` int DEFAULT NULL COMMENT ''志愿号'' AFTER `specialty`,
        ADD COLUMN `admission_score` decimal(10,2) DEFAULT NULL COMMENT ''投档成绩'' AFTER `volunteer_no`,
        ADD COLUMN `candidate_type` varchar(50) DEFAULT NULL COMMENT ''考生类型'' AFTER `admission_score`,
        ADD COLUMN `exam_category` varchar(100) DEFAULT NULL COMMENT ''报考科类'' AFTER `candidate_type`,
        ADD COLUMN `candidate_category` varchar(50) DEFAULT NULL COMMENT ''考生类别'' AFTER `exam_category`,
        ADD COLUMN `graduation_category` varchar(50) DEFAULT NULL COMMENT ''毕业类别'' AFTER `candidate_category`,
        ADD COLUMN `high_school_code` varchar(50) DEFAULT NULL COMMENT ''毕业中学代码'' AFTER `graduation_category`,
        ADD COLUMN `nationality_1` varchar(30) DEFAULT NULL COMMENT ''民族1'' AFTER `high_school_code`,
        ADD COLUMN `id_type` varchar(50) DEFAULT NULL COMMENT ''证件类别'' AFTER `nationality_1`,
        ADD COLUMN `phone2` varchar(20) DEFAULT NULL COMMENT ''联系手机2'' AFTER `id_type`,
        ADD COLUMN `recipient` varchar(50) DEFAULT NULL COMMENT ''收件人'' AFTER `phone2`,
        ADD COLUMN `rewards_punishments` varchar(1000) DEFAULT NULL COMMENT ''考生奖励和处分'' AFTER `recipient`,
        ADD COLUMN `total_score` decimal(10,2) DEFAULT NULL COMMENT ''总分'' AFTER `rewards_punishments`,
        ADD COLUMN `information_technology_score` decimal(10,2) DEFAULT NULL COMMENT ''信息技术'' AFTER `total_score`,
        ADD COLUMN `bonus_score` decimal(10,2) DEFAULT NULL COMMENT ''照顾分'' AFTER `information_technology_score`,
        ADD COLUMN `culture_total_score` decimal(10,2) DEFAULT NULL COMMENT ''文化总分'' AFTER `bonus_score`,
        ADD COLUMN `culture_admission_score` decimal(10,2) DEFAULT NULL COMMENT ''文化投档分'' AFTER `culture_total_score`,
        ADD COLUMN `major_base_score` decimal(10,2) DEFAULT NULL COMMENT ''专业基准分'' AFTER `culture_admission_score`',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SELECT '录取扩展列' AS 指标, COUNT(*) AS 值 FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'stu_student'
  AND column_name IN ('admission_notice_no','foreign_language','specialty','volunteer_no','admission_score',
                      'candidate_type','exam_category','candidate_category','graduation_category','high_school_code',
                      'nationality_1','id_type','phone2','recipient','rewards_punishments','total_score',
                      'information_technology_score','bonus_score','culture_total_score','culture_admission_score','major_base_score');
