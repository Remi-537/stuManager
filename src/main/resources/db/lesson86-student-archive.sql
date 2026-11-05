-- =============================================================================
-- 第 86 课：学生数据归档
-- 目标：学生状态为休学/退学/毕业时可归档；归档后默认不在常规列表显示，
--       数据仍可编辑、不可物理删除；毕业学生支持按班级整班归档；操作全量留痕。
-- 幂等：可重复执行（列/索引/表均先判 information_schema）。
-- =============================================================================

-- 当前开发库为 stuwork_manager_test；生产执行前请改成对应库名
USE stuwork_manager_test;
SET NAMES utf8mb4;

-- 1) stu_student 归档字段
SET @db := DATABASE();
SET @sql := IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = @db AND table_name = 'stu_student' AND column_name = 'archived') = 0,
    'ALTER TABLE `stu_student` ADD COLUMN `archived` tinyint NOT NULL DEFAULT ''0'' COMMENT ''归档状态：0未归档 1已归档'' AFTER `deleted`',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql := IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = @db AND table_name = 'stu_student' AND column_name = 'archive_time') = 0,
    'ALTER TABLE `stu_student` ADD COLUMN `archive_time` datetime DEFAULT NULL COMMENT ''归档时间'' AFTER `archived`',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql := IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = @db AND table_name = 'stu_student' AND column_name = 'archive_by') = 0,
    'ALTER TABLE `stu_student` ADD COLUMN `archive_by` bigint DEFAULT NULL COMMENT ''归档操作人ID'' AFTER `archive_time`',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql := IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = @db AND table_name = 'stu_student' AND column_name = 'archive_reason') = 0,
    'ALTER TABLE `stu_student` ADD COLUMN `archive_reason` varchar(500) DEFAULT NULL COMMENT ''归档原因'' AFTER `archive_by`',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql := IF((SELECT COUNT(*) FROM information_schema.columns
                WHERE table_schema = @db AND table_name = 'stu_student' AND column_name = 'archive_batch_no') = 0,
    'ALTER TABLE `stu_student` ADD COLUMN `archive_batch_no` varchar(64) DEFAULT NULL COMMENT ''归档批次号'' AFTER `archive_reason`',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 2) 归档查询索引
SET @sql := IF((SELECT COUNT(*) FROM information_schema.statistics
                WHERE table_schema = @db AND table_name = 'stu_student' AND index_name = 'idx_archive') = 0,
    'ALTER TABLE `stu_student` ADD INDEX `idx_archive` (`archived`, `deleted`, `class_id`, `status`)',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 3) 归档操作日志表（每个学生一条，批次号分组）
CREATE TABLE IF NOT EXISTS `stu_archive_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `batch_no` varchar(64) NOT NULL COMMENT '归档批次号',
  `student_id` bigint NOT NULL COMMENT '学生档案ID',
  `student_name` varchar(50) DEFAULT NULL COMMENT '归档时姓名快照',
  `student_no` varchar(50) DEFAULT NULL COMMENT '归档时学号快照',
  `class_id` bigint DEFAULT NULL COMMENT '归档时班级ID',
  `class_name` varchar(100) DEFAULT NULL COMMENT '归档时班级名称快照',
  `before_status` tinyint NOT NULL COMMENT '归档前学籍状态：1休学 2退学 3毕业',
  `archive_by` bigint NOT NULL COMMENT '操作人ID',
  `archive_by_name` varchar(50) DEFAULT NULL COMMENT '操作人姓名快照',
  `archive_time` datetime NOT NULL COMMENT '操作时间',
  `archive_reason` varchar(500) NOT NULL COMMENT '归档原因',
  `source` varchar(16) NOT NULL COMMENT '操作来源：SINGLE单条 CLASS整班',
  PRIMARY KEY (`id`),
  KEY `idx_student` (`student_id`),
  KEY `idx_batch` (`batch_no`),
  KEY `idx_time` (`archive_time`),
  CONSTRAINT `fk_stu_archive_log_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学生归档操作日志表';

-- 4) 权限菜单（仅 admin 角色默认授权；需要扩展角色时按同样方式补 sys_role_menu）
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`)
VALUES (205, 33, '归档数据', 'F', NULL, 'system:student:archive:list', 4, 0, '2026-11-03 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`)
VALUES (206, 33, '执行归档', 'F', NULL, 'system:student:archive:manage', 5, 0, '2026-11-03 10:00:00');

INSERT IGNORE INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.id, m.id FROM `sys_role` r, `sys_menu` m
WHERE r.deleted = 0 AND r.role_code = 'admin' AND m.id IN (205, 206);

-- 5) 校验
SELECT '归档列' AS 指标, COUNT(*) AS 值 FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'stu_student'
  AND column_name IN ('archived','archive_time','archive_by','archive_reason','archive_batch_no')
UNION ALL SELECT '归档日志表', COUNT(*) FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'stu_archive_log'
UNION ALL SELECT '归档菜单', COUNT(*) FROM sys_menu WHERE id IN (205, 206);
