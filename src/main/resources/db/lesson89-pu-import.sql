-- =============================================================================
-- 第 89 课：评奖与 PU/综测解耦 + PU 截图导入
--
-- 1) 评奖不再保存资格线与报名快照（老师人工审核，可另查综测参考）；
-- 2) ai_provider 增加视觉模型配置；
-- 3) 新增 PU 截图导入批次与分类明细（综测唯一 PU 来源）；
-- 4) 新增“PU识别审核”权限点（教师）。
--
-- 脚本可重复执行：列变更均先查 information_schema，授权先查后插。
-- =============================================================================

USE stuwork_manager_test;
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1. 评奖解耦：删除不再使用的资格线 / 快照列
-- ---------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS `sp_drop_column_if_exists`;

DELIMITER $$
CREATE PROCEDURE `sp_drop_column_if_exists`(IN p_table VARCHAR(64), IN p_column VARCHAR(64))
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.COLUMNS
               WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = p_column) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` DROP COLUMN `', p_column, '`');
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL sp_drop_column_if_exists('award_item', 'min_pu');
CALL sp_drop_column_if_exists('award_item', 'require_activity_category');
CALL sp_drop_column_if_exists('award_item', 'require_activity_count');
CALL sp_drop_column_if_exists('award_item', 'require_org_role');
CALL sp_drop_column_if_exists('award_item', 'require_assess_rank_type');
CALL sp_drop_column_if_exists('award_item', 'require_assess_rank');
CALL sp_drop_column_if_exists('award_item', 'require_difficulty_level');
CALL sp_drop_column_if_exists('award_item', 'require_no_discipline');

CALL sp_drop_column_if_exists('award_application', 'pu_snapshot');
CALL sp_drop_column_if_exists('award_application', 'activity_count_snapshot');
CALL sp_drop_column_if_exists('award_application', 'org_role_snapshot');
CALL sp_drop_column_if_exists('award_application', 'assess_class_rank_snapshot');
CALL sp_drop_column_if_exists('award_application', 'assess_college_rank_snapshot');
CALL sp_drop_column_if_exists('award_application', 'difficulty_snapshot');
CALL sp_drop_column_if_exists('award_application', 'discipline_snapshot');

DROP PROCEDURE IF EXISTS `sp_drop_column_if_exists`;

-- ---------------------------------------------------------------------------
-- 2. AI 视觉模型配置
-- ---------------------------------------------------------------------------
SET @has_vision_model = (SELECT COUNT(*) FROM information_schema.COLUMNS
                         WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ai_provider'
                           AND COLUMN_NAME = 'vision_model');
SET @ddl = IF(@has_vision_model = 0,
    'ALTER TABLE `ai_provider` ADD COLUMN `vision_model` varchar(100) DEFAULT NULL COMMENT ''视觉识别模型名（如 deepseek-flash；留空则不支持截图识别）'' AFTER `chat_model`',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------------------------
-- 3. PU 截图导入
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `pu_import` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案 ID（stu_student.id）',
  `user_id` bigint NOT NULL COMMENT '上传人（sys_user.id，学生本人）',
  `academic_year` varchar(20) NOT NULL COMMENT '归属学年（学生选择，识别结果必须与之一致）',
  `file_url` varchar(500) NOT NULL COMMENT '截图访问地址',
  `file_name` varchar(255) DEFAULT NULL COMMENT '原始文件名',
  `file_size` int NOT NULL DEFAULT 0 COMMENT '文件字节数',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0待识别 1识别中 2待审核 3已生效 4已驳回 5识别失败 6已被替换',
  `total_pu` decimal(7,1) NOT NULL DEFAULT '0.0' COMMENT '识别出的 PU 总分',
  `detected_year` varchar(20) DEFAULT NULL COMMENT '识别出的截图学年（ALL=全部）',
  `detected_name` varchar(50) DEFAULT NULL COMMENT '识别出的学生姓名',
  `detected_no` varchar(50) DEFAULT NULL COMMENT '识别出的学号',
  `identity_status` tinyint NOT NULL DEFAULT '0' COMMENT '身份核对：0未校验 1通过 2不通过',
  `identity_message` varchar(255) DEFAULT NULL COMMENT '身份核对说明',
  `raw_result` text COMMENT 'AI 原始 JSON（便于排查）',
  `error_message` varchar(500) DEFAULT NULL COMMENT '识别失败原因',
  `review_remark` varchar(500) DEFAULT NULL COMMENT '审核意见',
  `reviewer_id` bigint DEFAULT NULL COMMENT '审核人（sys_user.id）',
  `review_time` datetime DEFAULT NULL COMMENT '审核时间',
  `attempt_count` int NOT NULL DEFAULT 0 COMMENT '识别尝试次数',
  `pending_key` varchar(80) GENERATED ALWAYS AS (IF(`status` IN (0,1,2), CONCAT(`student_id`, '-', `academic_year`), NULL)) VIRTUAL COMMENT '每生每学年仅一个待处理任务',
  `active_key` varchar(80) GENERATED ALWAYS AS (IF(`status` = 3, CONCAT(`student_id`, '-', `academic_year`), NULL)) VIRTUAL COMMENT '每生每学年仅一个生效记录',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY `uk_pending` (`pending_key`),
  UNIQUE KEY `uk_active` (`active_key`),
  PRIMARY KEY (`id`),
  KEY `idx_student_year` (`student_id`, `academic_year`),
  KEY `idx_status_time` (`status`, `create_time`),
  KEY `idx_user_time` (`user_id`, `create_time`),
  CONSTRAINT `fk_pu_import_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_pu_import_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='PU 截图导入批次';

CREATE TABLE IF NOT EXISTS `pu_import_category` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `import_id` bigint NOT NULL COMMENT '导入批次 ID（pu_import.id）',
  `pu_category` tinyint NOT NULL COMMENT 'PU 类别 1~9',
  `category_name` varchar(50) NOT NULL COMMENT '识别出的类别名称',
  `pu_score` decimal(7,1) NOT NULL DEFAULT '0.0' COMMENT '该类别 PU 分值',
  `dimension_code` varchar(20) DEFAULT NULL COMMENT '识别时映射到的综测维度（9 类为 NULL）',
  `mapping_version` varchar(20) NOT NULL DEFAULT 'V2' COMMENT '映射版本快照',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  UNIQUE KEY `uk_import_category` (`import_id`, `pu_category`),
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_pu_import_category_import_id` FOREIGN KEY (`import_id`) REFERENCES `pu_import` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='PU 截图分类明细';
-- ---------------------------------------------------------------------------
-- 4. 权限点：PU 识别审核（admin / 院长 / 书记 / 辅导员）
--    学生不需要该权限：上传/查看本人记录只校验登录态。
--    菜单 id 必须动态分配：写死 id 会与其它课次的菜单（如 ai:model:list）冲突，
--    INSERT IGNORE 会静默跳过插菜单、却把该 id 授给角色 —— 等于误授别人的菜单。
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`)
SELECT COALESCE(
           (SELECT `id` FROM `sys_menu` WHERE `perms` = 'assess:pu:review' LIMIT 1),
           (SELECT MAX(`id`) + 1 FROM `sys_menu`),
           1
       ),
       59, 'PU识别审核', 'F', NULL, 'assess:pu:review', 7, 0, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `perms` = 'assess:pu:review');

INSERT INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.id, m.id
FROM `sys_role` r
JOIN `sys_menu` m ON m.`perms` = 'assess:pu:review'
WHERE r.deleted = 0
  AND r.role_code IN ('admin', 'dean', 'secretary', 'counselor')
  AND NOT EXISTS (
      SELECT 1 FROM `sys_role_menu` rm WHERE rm.role_id = r.id AND rm.menu_id = m.id
  );

-- ============================================================
-- 校验 SQL（执行后人工核对）
-- ============================================================
-- V1 权限点存在且仅教师角色可见
-- SELECT m.id, r.role_code FROM sys_role_menu rm
-- JOIN sys_role r ON r.id=rm.role_id JOIN sys_menu m ON m.id=rm.menu_id
-- WHERE m.perms='assess:pu:review' ORDER BY r.role_code;  -- 期望 admin/counselor/dean/secretary
--
-- V2 每生每学年最多一条待处理 / 一条生效（唯一键保证，插入冲突即失败）
-- SELECT student_id, academic_year, COUNT(*) FROM pu_import
-- WHERE status IN (0,1,2) GROUP BY student_id, academic_year HAVING COUNT(*)>1;  -- 期望 0 行
--
-- V3 已生效记录必须恰有 9 行分类明细
-- SELECT i.id, COUNT(c.id) FROM pu_import i LEFT JOIN pu_import_category c ON c.import_id=i.id
-- WHERE i.status=3 GROUP BY i.id HAVING COUNT(c.id)<>9;  -- 期望 0 行
--
-- V4 类别 9 不计入五维
-- SELECT COUNT(*) FROM pu_import_category WHERE pu_category=9 AND dimension_code IS NOT NULL;  -- 期望 0
