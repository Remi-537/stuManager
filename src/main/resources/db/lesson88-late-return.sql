-- =============================================================================
-- 第 88 课：学生晚归登记
-- 目标：新增 apt_late_return 登记表 + 管理端查询权限（apartment:late:list）。
-- 说明：本脚本作用于当前开发库 stuwork_manager_test；生产执行前请改库名。
--       可重复执行（表 IF NOT EXISTS / 菜单与授权 INSERT IGNORE）。
-- =============================================================================

USE stuwork_manager_test;
SET NAMES utf8mb4;

-- 1) 晚归登记表：学生信息按提交时刻快照保存，学生档案变化不影响历史记录
CREATE TABLE IF NOT EXISTS `apt_late_return` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint DEFAULT NULL COMMENT '学生档案 ID（→stu_student.id，学生被硬删时置空）',
  `student_no` varchar(30) NOT NULL COMMENT '学号快照',
  `student_name` varchar(50) NOT NULL COMMENT '姓名快照',
  `college_name` varchar(100) DEFAULT NULL COMMENT '学院名称快照',
  `class_name` varchar(100) DEFAULT NULL COMMENT '班级名称快照',
  `building_name` varchar(50) DEFAULT NULL COMMENT '宿舍楼快照',
  `room_no` varchar(20) DEFAULT NULL COMMENT '房间号快照',
  `bed_no` varchar(10) DEFAULT NULL COMMENT '床号快照',
  `dorm_text` varchar(120) DEFAULT NULL COMMENT '宿舍展示文本',
  `late_time` datetime NOT NULL COMMENT '晚归时间',
  `reason` varchar(500) NOT NULL COMMENT '晚归原因',
  `attachment_json` text COMMENT '附件 JSON：[{name,url,size}]',
  `submit_ip` varchar(64) DEFAULT NULL COMMENT '提交 IP',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '登记时间',
  CONSTRAINT `fk_apt_late_return_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE SET NULL,
  PRIMARY KEY (`id`),
  KEY `idx_apt_late_return_time` (`late_time`),
  KEY `idx_apt_late_return_student` (`student_no`),
  KEY `idx_apt_late_return_name` (`student_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学生晚归登记';

-- 2) 功能权限菜单：挂在「公寓管理」下，可见角色与公寓管理保持一致
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`)
VALUES (207, 133, '晚归登记', 'F', NULL, 'apartment:late:list', 3, 0, '2026-11-12 10:00:00');

INSERT IGNORE INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT rm.role_id, 207 FROM `sys_role_menu` rm WHERE rm.menu_id = 133;

-- 3) 校验
SELECT '晚归登记表' AS 指标, COUNT(*) AS 值 FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'apt_late_return'
UNION ALL SELECT '晚归登记菜单', COUNT(*) FROM sys_menu WHERE id = 207
UNION ALL SELECT '晚归登记角色授权', COUNT(*) FROM sys_role_menu WHERE menu_id = 207;
