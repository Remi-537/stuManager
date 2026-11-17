-- =============================================================================
-- 学工管理系统 · 唯一全量初始化脚本（结构基线，2026-11-01 同步）
-- =============================================================================
-- 目标数据库：stuwork_manager（MySQL 8.0+ / InnoDB / utf8mb4_general_ci）
-- 内容：① 全量建表（CREATE TABLE IF NOT EXISTS）② 基础种子（INSERT IGNORE）
--   基础种子 = 学院/专业/班级最小组织架构、角色、菜单、角色-菜单授权、admin 账号、字典、参数、
--   活动 PU 档位、综测 PU 分类映射、请假流程层级、党团流程步骤/材料、媒体平台。
-- 不含：学生档案、活动、报名、资助、违纪、评奖等业务数据（由系统上线后录入）。
-- 幂等：可重复执行；空库一次执行即可得到当前完整结构。
-- 结构基线：77 张表；94 个外键；20 组「活跃行生成列唯一键」
--   （deleted=0 才参与唯一约束，软删记录的编码/学号/身份不再占位）。
-- 说明：本文件由当前开发库结构导出后整理，不再依赖任何 lessonNN 增量脚本；
--   存量库升级依次执行 lesson77-schema-integrity.sql（唯一键重建 + 外键补齐）、
--   lesson81-enlist-import-real.sql（征兵扩展列与菜单）、lesson83-employment-agreement.sql（就业协议台账与菜单），
--   三个脚本均可重复执行。
-- =============================================================================

CREATE DATABASE IF NOT EXISTS stuwork_manager
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE stuwork_manager;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE IF NOT EXISTS `act_activity` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `title` varchar(100) NOT NULL COMMENT '活动标题',
  `category` tinyint NOT NULL DEFAULT '1' COMMENT '活动类别：1文体 2学术 3志愿 4社团 5其他（ActCategory 枚举）',
  `content` text COMMENT '活动详情',
  `location` varchar(100) DEFAULT NULL COMMENT '活动地点',
  `start_time` datetime NOT NULL COMMENT '活动开始时间',
  `end_time` datetime NOT NULL COMMENT '活动结束时间',
  `signup_deadline` datetime NOT NULL COMMENT '报名截止时间（须早于开始时间）',
  `capacity` int NOT NULL DEFAULT '0' COMMENT '名额上限，0=不限',
  `signup_count` int NOT NULL DEFAULT '0' COMMENT '已报名人数（冗余计数，事务内维护）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0草稿 1报名中 2报名结束 3进行中 4已结束 5已取消（ActActivityStatus 枚举）',
  `publisher_id` bigint NOT NULL COMMENT '发布人（sys_user.id）',
  `academic_year` varchar(20) DEFAULT NULL COMMENT '所属学年（如 2026-2027；决定本活动 PU 的学年归属）',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `college_id` bigint NOT NULL DEFAULT '1' COMMENT '主办学院（活动院级化，取发布者学院；学生只见本院）',
  `org_unit_id` bigint DEFAULT NULL COMMENT '主办组织（→org_unit.id；NULL=学院/校级活动）',
  `pu_score` decimal(4,1) NOT NULL DEFAULT '0.0' COMMENT '兜底 PU 单值（未启用角色档位时使用；0=不计分）',
  CONSTRAINT `fk_act_activity_org_unit_id` FOREIGN KEY (`org_unit_id`) REFERENCES `org_unit` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_act_activity_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_status_start` (`status`,`start_time`),
  KEY `idx_publisher` (`publisher_id`),
  KEY `idx_start_time` (`start_time`),
  KEY `idx_college` (`college_id`),
  KEY `idx_academic_year` (`academic_year`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学生活动';


CREATE TABLE IF NOT EXISTS `act_activity_pu_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `activity_id` bigint NOT NULL COMMENT '活动 ID（→act_activity.id）',
  `pu_role_id` bigint NOT NULL COMMENT '档位 ID（→act_pu_role.id）',
  `pu_score` decimal(4,1) DEFAULT NULL COMMENT '本活动该档位分值（NULL=取档位默认值）',
  CONSTRAINT `fk_act_activity_pu_role_activity_id` FOREIGN KEY (`activity_id`) REFERENCES `act_activity` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_act_activity_pu_role_pu_role_id` FOREIGN KEY (`pu_role_id`) REFERENCES `act_pu_role` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_activity_role` (`activity_id`,`pu_role_id`),
  KEY `idx_activity` (`activity_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='活动开放的 PU 角色档位';


CREATE TABLE IF NOT EXISTS `act_pu_ledger` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `source_type` tinyint NOT NULL COMMENT '来源：1活动 2组织任职 3其他',
  `source_id` bigint DEFAULT NULL COMMENT '来源业务ID（活动ID / org_member.id…）',
  `pu_role_id` bigint DEFAULT NULL COMMENT '活动来源时的角色档位（→act_pu_role.id）',
  `pu_score` decimal(4,1) NOT NULL COMMENT '分值，可正可负（负=冲正）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '发放状态：0待发放 1已到账 2已撤销',
  `occur_date` date NOT NULL COMMENT '发生日期（学年窗口按它过滤）',
  `academic_year` varchar(20) NOT NULL COMMENT '学年，如 2026-2027（入库定格）',
  `reverse_of` bigint DEFAULT NULL COMMENT '冲正指向的原流水ID',
  `issue_by` bigint DEFAULT NULL COMMENT '确认发放人（组织管理员/教师兜底）',
  `issue_time` datetime DEFAULT NULL COMMENT '发放时间',
  `issue_remark` varchar(255) DEFAULT NULL COMMENT '发放备注',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `pu_category` tinyint DEFAULT NULL COMMENT '发放时类别快照（1~9）',
  `assess_dimension_code` varchar(20) DEFAULT NULL COMMENT '发放时映射维度快照',
  `mapping_version` varchar(20) DEFAULT NULL COMMENT '映射版本快照',
  `mapping_status` tinyint NOT NULL DEFAULT '0' COMMENT '0待快照 1已归类 2未归类 3非活动来源 4已撤销',
  `snapshot_time` datetime DEFAULT NULL COMMENT '快照时间',
  CONSTRAINT `fk_act_pu_ledger_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_act_pu_ledger_pu_role_id` FOREIGN KEY (`pu_role_id`) REFERENCES `act_pu_role` (`id`) ON DELETE SET NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source` (`source_type`,`source_id`,`student_id`),
  KEY `idx_student_year` (`student_id`,`academic_year`,`status`),
  KEY `idx_source_status` (`source_type`,`source_id`,`status`),
  KEY `idx_assess_agg` (`student_id`,`academic_year`,`mapping_status`,`occur_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='PU 流水（待发放→已到账；撤销用负值冲正）';


CREATE TABLE IF NOT EXISTS `act_pu_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `activity_id` bigint DEFAULT NULL COMMENT '归属活动：NULL=全局模板；非空=该活动自定义身份',
  `role_code` varchar(30) NOT NULL COMMENT '角色编码，如 audience/player/organizer',
  `role_name` varchar(30) NOT NULL COMMENT '角色名称：观众/参赛者/组织者',
  `default_pu` decimal(4,1) NOT NULL DEFAULT '0.0' COMMENT '默认 PU（活动未覆盖时用它）',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0启用 1停用',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_act_pu_role_activity_id` FOREIGN KEY (`activity_id`) REFERENCES `act_activity` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`role_code`),
  KEY `idx_pu_role_activity` (`activity_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='活动 PU 角色档位（管理员配置）';


CREATE TABLE IF NOT EXISTS `act_signup` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `activity_id` bigint NOT NULL COMMENT '活动 ID',
  `student_id` bigint NOT NULL COMMENT '学生档案 ID（stu_student.id）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：1已报名 2已取消（ActSignupStatus 枚举）',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `signup_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报名时间',
  `cancel_time` datetime DEFAULT NULL COMMENT '取消时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `pu_role_id` bigint DEFAULT NULL COMMENT '报名时选择的 PU 角色档位（→act_pu_role.id）',
  `pu_score` decimal(4,1) DEFAULT NULL COMMENT '计分快照（按所选档位定格；NULL=未计分）',
  `uk_activity_student_active` varchar(64) GENERATED ALWAYS AS (IF(`deleted` = 0, CONCAT(`activity_id`, '-', `student_id`), NULL)) VIRTUAL COMMENT '活跃报名唯一键（软删不占位）',
  UNIQUE KEY `uk_activity_student_active` (`uk_activity_student_active`),
  CONSTRAINT `fk_act_signup_activity_id` FOREIGN KEY (`activity_id`) REFERENCES `act_activity` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_act_signup_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_act_signup_pu_role_id` FOREIGN KEY (`pu_role_id`) REFERENCES `act_pu_role` (`id`) ON DELETE SET NULL,
  PRIMARY KEY (`id`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='活动报名';


CREATE TABLE IF NOT EXISTS `aid_application` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `fund_item_id` bigint NOT NULL COMMENT '资助项目ID（→aid_fund_item.id）',
  `difficulty_level` varchar(50) DEFAULT NULL COMMENT '困难等级快照（提交时的认定结果）',
  `amount` decimal(10,2) NOT NULL COMMENT '申请金额（元，提交时快照）',
  `reason` varchar(1000) NOT NULL COMMENT '申请理由',
  `attachment_json` text DEFAULT NULL COMMENT '学生上传附件JSON数组：[{name,url,size}]',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0待评议 1待学院审核 2待学校审定 3已通过 4未通过',
  `remark` varchar(500) DEFAULT NULL COMMENT '结论备注',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `uk_student_fund_active` varchar(64) GENERATED ALWAYS AS (IF(`deleted` = 0, CONCAT(`student_id`, '-', `fund_item_id`), NULL)) VIRTUAL COMMENT '活跃申请唯一键（软删不占位）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_aid_application_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_aid_application_fund_item_id` FOREIGN KEY (`fund_item_id`) REFERENCES `aid_fund_item` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_fund_active` (`uk_student_fund_active`),
  KEY `idx_fund_item` (`fund_item_id`),
  KEY `idx_student` (`student_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='资助申请表';


CREATE TABLE IF NOT EXISTS `aid_difficulty_apply` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `reason` varchar(1000) NOT NULL COMMENT '申请理由（家庭情况说明）',
  `attachment_json` text DEFAULT NULL COMMENT '学生上传附件JSON数组：[{name,url,size}]',
  `level` varchar(50) DEFAULT NULL COMMENT '认定结果等级（字典 difficulty_level；通过后回填）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0待评议 1待学院审核 2已认定 3未通过',
  `remark` varchar(500) DEFAULT NULL COMMENT '审核意见',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_aid_difficulty_apply_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_student` (`student_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='困难认定申请表';


CREATE TABLE IF NOT EXISTS `aid_fund_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `item_name` varchar(100) NOT NULL COMMENT '项目名称',
  `fund_type` varchar(50) NOT NULL COMMENT '项目类型（字典 fund_type：grant_first一档助学金/grant_second二档助学金/inspire励志奖学金/provincial省政府奖学金/national国家奖学金/school校奖学金/self_reliance自强奖学金/veteran退伍助学金）',
  `academic_year` varchar(20) NOT NULL COMMENT '学年，如 2025-2026',
  `quota` int NOT NULL DEFAULT '0' COMMENT '名额（人），0=不限',
  `amount` decimal(10,2) NOT NULL COMMENT '人均金额（元）',
  `difficulty_level` varchar(50) DEFAULT NULL COMMENT '所需困难等级（字典 difficulty_level；NULL=不限）',
  `start_date` date NOT NULL COMMENT '申请开始日期',
  `end_date` date NOT NULL COMMENT '申请截止日期',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0草稿 1报名中 2评审中 3已结束',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `college_id` bigint NOT NULL DEFAULT '1' COMMENT '主办学院（资助项目院级化，书记/院长恒本院）',
  CONSTRAINT `fk_aid_fund_item_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_status` (`status`),
  KEY `idx_fund_type` (`fund_type`),
  KEY `idx_college` (`college_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='资助项目表';


CREATE TABLE IF NOT EXISTS `aid_review` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `biz_type` varchar(20) NOT NULL COMMENT '业务类型：difficulty/aid',
  `biz_id` bigint NOT NULL COMMENT '业务对象ID',
  `review_level` tinyint NOT NULL COMMENT '评审级别：1班级评议 2学院审核 3学校审定',
  `reviewer_id` bigint NOT NULL COMMENT '评审人ID（→sys_user.id）',
  `result` tinyint NOT NULL COMMENT '结论：1通过 0不通过',
  `opinion` varchar(500) DEFAULT NULL COMMENT '评审意见',
  `review_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评审时间',
  PRIMARY KEY (`id`),
  KEY `idx_biz` (`biz_type`,`biz_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='资助评审记录表（通用审批记录）';


CREATE TABLE IF NOT EXISTS `apt_bed` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '床位 ID',
  `room_id` bigint NOT NULL COMMENT '房间 ID',
  `bed_no` varchar(10) NOT NULL COMMENT '床位号',
  `student_id` bigint DEFAULT NULL COMMENT '入住学生 ID',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0可用 1停用',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT `fk_apt_bed_room_id` FOREIGN KEY (`room_id`) REFERENCES `apt_room` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_apt_bed_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE SET NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_apt_bed` (`room_id`,`bed_no`),
  UNIQUE KEY `uk_apt_bed_student` (`student_id`),
  KEY `idx_apt_bed_room` (`room_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学生公寓床位';


CREATE TABLE IF NOT EXISTS `apt_building` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '楼栋 ID',
  `building_code` varchar(20) NOT NULL COMMENT '楼栋编码',
  `building_name` varchar(50) NOT NULL COMMENT '楼栋名称',
  `gender_limit` tinyint NOT NULL DEFAULT '0' COMMENT '入住性别：0不限 1男 2女',
  `floor_count` int NOT NULL DEFAULT '1' COMMENT '楼层数',
  `manager_name` varchar(50) DEFAULT NULL COMMENT '楼管姓名',
  `manager_phone` varchar(20) DEFAULT NULL COMMENT '楼管电话',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0否 1是',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `uk_building_code_active` varchar(20) GENERATED ALWAYS AS (IF(`deleted` = 0, `building_code`, NULL)) VIRTUAL COMMENT '活跃楼栋编码唯一键（软删不占位）',
  UNIQUE KEY `uk_building_code_active` (`uk_building_code_active`),
  PRIMARY KEY (`id`),
  KEY `idx_apt_building_status` (`status`,`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学生公寓楼栋';


CREATE TABLE IF NOT EXISTS `apt_room` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '房间 ID',
  `building_id` bigint NOT NULL COMMENT '楼栋 ID',
  `room_no` varchar(20) NOT NULL COMMENT '房间号',
  `floor_no` int NOT NULL COMMENT '楼层',
  `capacity` int NOT NULL DEFAULT '4' COMMENT '床位容量',
  `room_type` varchar(30) NOT NULL DEFAULT '标准间' COMMENT '房间类型',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `remark` varchar(200) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0否 1是',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `uk_apt_room_active` varchar(100) GENERATED ALWAYS AS (IF(`deleted` = 0, CONCAT(`building_id`, ':', `room_no`), NULL)) VIRTUAL COMMENT '活跃房间唯一键（软删不占位）',
  UNIQUE KEY `uk_apt_room_active` (`uk_apt_room_active`),
  CONSTRAINT `fk_apt_room_building_id` FOREIGN KEY (`building_id`) REFERENCES `apt_building` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_apt_room_floor` (`building_id`,`floor_no`,`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学生公寓房间';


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


CREATE TABLE IF NOT EXISTS `assess_dimension` (
  `code` varchar(20) NOT NULL COMMENT '维度编码：IDEAL/SUNNY/TALENT/CAREER/CULTURE',
  `name` varchar(50) NOT NULL COMMENT '维度名称',
  `score_source` tinyint NOT NULL COMMENT '1 PU 2 学业成绩(待接入)',
  `default_weight` decimal(5,2) NOT NULL COMMENT '官方权重（百分数），合计100',
  `sort` int NOT NULL DEFAULT '0',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0启用 1停用',
  `remark` varchar(255) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='综测维度定义';


CREATE TABLE IF NOT EXISTS `assess_indicator` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id` bigint NOT NULL DEFAULT '0' COMMENT '父指标ID（0=一级维度）',
  `name` varchar(100) NOT NULL COMMENT '指标名称',
  `code` varchar(50) NOT NULL COMMENT '指标编码（唯一，如 IDEO-11）',
  `level` tinyint NOT NULL COMMENT '层级：1一级维度 2二级叶子（打分对象）',
  `max_score` decimal(5,2) NOT NULL DEFAULT '100.00' COMMENT '满分（仅叶子生效；统一 100 便于加权）',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `uk_code_active` varchar(50) GENERATED ALWAYS AS (IF(`deleted` = 0, `code`, NULL)) VIRTUAL COMMENT '活跃指标编码唯一键（软删不占位）',
  UNIQUE KEY `uk_code_active` (`uk_code_active`),
  PRIMARY KEY (`id`),
  KEY `idx_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='测评指标表（树形）';


CREATE TABLE IF NOT EXISTS `assess_pu_category_mapping` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `mapping_version` varchar(20) NOT NULL COMMENT '映射版本，如 V2',
  `pu_category` tinyint NOT NULL COMMENT 'PU 类别 1~9',
  `dimension_code` varchar(20) DEFAULT NULL COMMENT '目标维度；NULL=未映射',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0有效 1停用',
  `effective_from` date NOT NULL,
  `remark` varchar(255) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_version_category` (`mapping_version`,`pu_category`),
  KEY `idx_dimension` (`dimension_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='PU类别→综测维度映射（版本化）';


-- =============================================================================
-- PU 截图导入（学生上传 → AI 识别 → 教师审核 → 综测取数）
-- =============================================================================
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


CREATE TABLE IF NOT EXISTS `assess_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `scheme_id` bigint NOT NULL COMMENT '方案ID',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `indicator_id` bigint NOT NULL COMMENT '叶子指标ID（→assess_indicator.id）',
  `scorer_type` tinyint NOT NULL COMMENT '评分人类型：1自评 2班评 3辅导员评',
  `scorer_id` bigint NOT NULL COMMENT '评分人用户ID（→sys_user.id，审计）',
  `score` decimal(5,2) NOT NULL COMMENT '分值（0~指标满分）',
  `remark` varchar(500) DEFAULT NULL COMMENT '评分备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（upsert 时间戳）',
  CONSTRAINT `fk_assess_record_scheme_id` FOREIGN KEY (`scheme_id`) REFERENCES `assess_scheme` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_assess_record_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_assess_record_indicator_id` FOREIGN KEY (`indicator_id`) REFERENCES `assess_indicator` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_score` (`scheme_id`,`student_id`,`indicator_id`,`scorer_type`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='测评打分记录表';


CREATE TABLE IF NOT EXISTS `assess_result` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `scheme_id` bigint NOT NULL COMMENT '方案ID',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `total_score` decimal(10,2) NOT NULL COMMENT '总分（加权求和结果，计算时快照）',
  `class_rank` int DEFAULT NULL COMMENT '班级排名（同分并列）',
  `college_rank` int DEFAULT NULL COMMENT '学院排名（同分并列）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0草稿 1已发布 2已公示',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `model_version` tinyint NOT NULL DEFAULT '1' COMMENT '1旧模型 2PU五维模型',
  `pu_total` decimal(10,2) DEFAULT NULL COMMENT '计入维度的PU合计（不含未归类）',
  `uk_scheme_student_active` varchar(64) GENERATED ALWAYS AS (IF(`deleted` = 0, CONCAT(`scheme_id`, '-', `student_id`), NULL)) VIRTUAL COMMENT '活跃测评结果唯一键（软删不占位）',
  UNIQUE KEY `uk_scheme_student_active` (`uk_scheme_student_active`),
  CONSTRAINT `fk_assess_result_scheme_id` FOREIGN KEY (`scheme_id`) REFERENCES `assess_scheme` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_assess_result_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_scheme_score` (`scheme_id`,`total_score`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='测评结果表（含排名）';


CREATE TABLE IF NOT EXISTS `assess_result_dimension` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `scheme_id` bigint NOT NULL,
  `student_id` bigint NOT NULL,
  `dimension_code` varchar(20) NOT NULL,
  `raw_value` decimal(10,2) DEFAULT NULL COMMENT '原始值：PU维为已到账PU合计(≥0)；CULTURE为NULL',
  `base_score` decimal(5,2) NOT NULL DEFAULT '0.00' COMMENT '基础分快照：PU维度60；CULTURE 0',
  `score` decimal(10,2) DEFAULT NULL COMMENT '维度分：PU维=base+raw，可超过100；CULTURE本期=0.00',
  `weight` decimal(5,2) NOT NULL,
  `weighted_score` decimal(10,4) NOT NULL DEFAULT '0.0000',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0正常 1待接入',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT `fk_assess_result_dimension_scheme_id` FOREIGN KEY (`scheme_id`) REFERENCES `assess_scheme` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_assess_result_dimension_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scheme_student_dim` (`scheme_id`,`student_id`,`dimension_code`),
  KEY `idx_scheme` (`scheme_id`),
  KEY `idx_scheme_student` (`scheme_id`,`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='测评结果维度分快照';


CREATE TABLE IF NOT EXISTS `assess_result_pu_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `scheme_id` bigint NOT NULL,
  `student_id` bigint NOT NULL,
  `dimension_code` varchar(20) NOT NULL,
  `pu_category` tinyint NOT NULL,
  `pu_score` decimal(10,2) NOT NULL COMMENT '该类别已到账 PU 合计',
  `item_count` int NOT NULL DEFAULT '0',
  `mapping_version` varchar(20) NOT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT `fk_assess_result_pu_detail_scheme_id` FOREIGN KEY (`scheme_id`) REFERENCES `assess_scheme` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_assess_result_pu_detail_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scheme_student_dim_cat` (`scheme_id`,`student_id`,`dimension_code`,`pu_category`),
  KEY `idx_scheme` (`scheme_id`),
  KEY `idx_scheme_student` (`scheme_id`,`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='结果 PU 类别构成明细';


CREATE TABLE IF NOT EXISTS `assess_scheme` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(100) NOT NULL COMMENT '方案名称，如 2025-2026学年第一学期综测',
  `academic_year` varchar(20) NOT NULL COMMENT '学年，如 2025-2026',
  `term` tinyint NOT NULL DEFAULT '1' COMMENT '学期：1上 2下',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0草稿 1启用 2锁定',
  `start_date` date NOT NULL COMMENT '打分开放日期',
  `end_date` date NOT NULL COMMENT '打分截止日期（截止后才能计算）',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `college_id` bigint NOT NULL DEFAULT '1' COMMENT '归属学院（综测方案院级化，维护/可见范围=本院）',
  `model_version` tinyint NOT NULL DEFAULT '1' COMMENT '1旧人工模型 2PU五维模型',
  `pu_mapping_version` varchar(20) DEFAULT NULL COMMENT 'v2方案绑定的PU映射版本',
  CONSTRAINT `fk_assess_scheme_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_year_term` (`academic_year`,`term`),
  KEY `idx_college` (`college_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='测评方案表';


CREATE TABLE IF NOT EXISTS `assess_scheme_dimension` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `scheme_id` bigint NOT NULL,
  `dimension_code` varchar(20) NOT NULL,
  `weight` decimal(5,2) NOT NULL COMMENT '官方权重快照：A20/B40/C10/D10/E20',
  `base_score` decimal(5,2) NOT NULL DEFAULT '60.00' COMMENT '基础分：PU维度固定60；CULTURE为0',
  `score_mode` tinyint NOT NULL DEFAULT '1' COMMENT '1 PU 2 学业成绩(待接入)',
  `sort` int NOT NULL DEFAULT '0',
  CONSTRAINT `fk_assess_scheme_dimension_scheme_id` FOREIGN KEY (`scheme_id`) REFERENCES `assess_scheme` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scheme_dimension` (`scheme_id`,`dimension_code`),
  KEY `idx_scheme` (`scheme_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='方案维度权重与基础分配置';


CREATE TABLE IF NOT EXISTS `assess_scheme_indicator` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `scheme_id` bigint NOT NULL COMMENT '方案ID（→assess_scheme.id）',
  `indicator_id` bigint NOT NULL COMMENT '叶子指标ID（→assess_indicator.id）',
  `weight` decimal(5,2) NOT NULL COMMENT '权重（百分数，全部叶子之和须=100）',
  CONSTRAINT `fk_assess_scheme_indicator_scheme_id` FOREIGN KEY (`scheme_id`) REFERENCES `assess_scheme` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_assess_scheme_indicator_indicator_id` FOREIGN KEY (`indicator_id`) REFERENCES `assess_indicator` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scheme_indicator` (`scheme_id`,`indicator_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='方案-指标-权重表';


CREATE TABLE IF NOT EXISTS `award_application` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `item_id` bigint NOT NULL COMMENT '奖项 ID',
  `student_id` bigint NOT NULL COMMENT '学生档案 ID',
  `apply_reason` varchar(1000) DEFAULT NULL COMMENT '申请理由',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0待一审 1一审通过待二审 2二审通过 3一审驳回 4二审驳回',
  `review_remark` varchar(500) DEFAULT NULL COMMENT '最近一次审核意见',
  `apply_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报名时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `uk_item_student_active` varchar(64) GENERATED ALWAYS AS (IF(`deleted` = 0, CONCAT(`item_id`, '-', `student_id`), NULL)) VIRTUAL COMMENT '活跃报名唯一键（软删后可重申）',
  UNIQUE KEY `uk_item_student_active` (`uk_item_student_active`),
  CONSTRAINT `fk_award_application_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_award_application_item_id` FOREIGN KEY (`item_id`) REFERENCES `award_item` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_item_status` (`item_id`,`status`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='评奖评优报名申请';


CREATE TABLE IF NOT EXISTS `award_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `item_name` varchar(100) NOT NULL COMMENT '奖项名称',
  `item_type` tinyint NOT NULL DEFAULT '1' COMMENT '类型：1奖学金 2荣誉称号 3其他',
  `academic_year` varchar(20) NOT NULL COMMENT '所属学年（如 2026-2027）',
  `quota` int NOT NULL DEFAULT '0' COMMENT '名额，0=不限',
  `amount` decimal(10,2) DEFAULT NULL COMMENT '金额（荣誉称号可空）',
  `apply_start` datetime NOT NULL COMMENT '申报开始时间',
  `apply_end` datetime NOT NULL COMMENT '申报截止时间',
  `college_id` bigint NOT NULL COMMENT '主办学院（院级奖项）',
  `publisher_id` bigint NOT NULL COMMENT '发布人（sys_user.id）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0草稿 1申报中 2审核中 3已结束 9已取消',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  CONSTRAINT `fk_award_item_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_year_status` (`academic_year`,`status`),
  KEY `idx_college` (`college_id`),
  KEY `idx_publisher` (`publisher_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='评奖评优奖项（院级）';


CREATE TABLE IF NOT EXISTS `award_review` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `application_id` bigint NOT NULL COMMENT '报名申请 ID',
  `level` tinyint NOT NULL COMMENT '审核层级：1一审（辅导员） 2二审（可配置教师）',
  `reviewer_id` bigint NOT NULL COMMENT '审核人（sys_user.id）',
  `conclusion` tinyint NOT NULL COMMENT '结论：1通过 0驳回',
  `opinion` varchar(500) DEFAULT NULL COMMENT '审核意见',
  `review_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审核时间',
  CONSTRAINT `fk_award_review_application_id` FOREIGN KEY (`application_id`) REFERENCES `award_application` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  KEY `idx_application` (`application_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='评奖评优审核留痕';


CREATE TABLE IF NOT EXISTS `crisis_action` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `incident_id` bigint NOT NULL COMMENT '事件ID（→crisis_incident.id）',
  `action_time` datetime NOT NULL COMMENT '处置时间',
  `measure` varchar(1000) NOT NULL COMMENT '处置措施',
  `executor_id` bigint NOT NULL COMMENT '执行人用户ID（→sys_user.id）',
  `effect` varchar(500) DEFAULT NULL COMMENT '处置效果',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_crisis_action_incident_id` FOREIGN KEY (`incident_id`) REFERENCES `crisis_incident` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  KEY `idx_incident` (`incident_id`,`action_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='危机处置过程表（时间线）';


CREATE TABLE IF NOT EXISTS `crisis_incident` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `incident_no` varchar(32) NOT NULL COMMENT '事件编号（CJ+日期+流水，唯一）',
  `incident_type` tinyint NOT NULL COMMENT '类型：1人身安全 2心理危机 3舆情 4公共卫生 5其他',
  `incident_level` tinyint NOT NULL COMMENT '等级：1一般 2较大 3重大 4特别重大（≥3 触发通知）',
  `title` varchar(100) NOT NULL COMMENT '事件标题',
  `occur_time` datetime NOT NULL COMMENT '发生时间',
  `location` varchar(200) DEFAULT NULL COMMENT '发生地点',
  `description` varchar(2000) NOT NULL COMMENT '事件描述（必填，上报即存）',
  `student_id` bigint DEFAULT NULL COMMENT '主责学生档案ID（→stu_student.id，可空）',
  `class_id` bigint DEFAULT NULL COMMENT '班级ID（冗余：辅导员本班范围）',
  `college_id` bigint DEFAULT NULL COMMENT '学院ID（冗余：书记/院长本院范围）',
  `involve_student_ids` varchar(500) DEFAULT NULL COMMENT '涉及学生ID列表（逗号分隔，仅展示用）',
  `reporter_id` bigint NOT NULL COMMENT '上报人用户ID（→sys_user.id）',
  `report_time` datetime NOT NULL COMMENT '上报时间',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0待处置 1处置中 2已处置 3已复盘',
  `conclusion` varchar(500) DEFAULT NULL COMMENT '处置结论',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除（审计数据一般不允许删）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `uk_incident_no_active` varchar(32) GENERATED ALWAYS AS (IF(`deleted` = 0, `incident_no`, NULL)) VIRTUAL COMMENT '活跃事件编号唯一键（软删不占位）',
  UNIQUE KEY `uk_incident_no_active` (`uk_incident_no_active`),
  CONSTRAINT `fk_crisis_incident_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_crisis_incident_class_id` FOREIGN KEY (`class_id`) REFERENCES `edu_class` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_crisis_incident_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_status` (`status`),
  KEY `idx_level` (`incident_level`),
  KEY `idx_college` (`college_id`),
  KEY `idx_class` (`class_id`),
  KEY `idx_incident_type` (`incident_type`),
  KEY `idx_occur_time` (`occur_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='突发事件表';


CREATE TABLE IF NOT EXISTS `crisis_summary` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `incident_id` bigint NOT NULL COMMENT '事件ID（→crisis_incident.id）',
  `cause_analysis` varchar(2000) DEFAULT NULL COMMENT '原因分析',
  `handling_process` varchar(2000) DEFAULT NULL COMMENT '处置经过与结果',
  `lesson` varchar(2000) DEFAULT NULL COMMENT '经验教训',
  `improvement` varchar(2000) DEFAULT NULL COMMENT '改进措施',
  `summary_by` bigint NOT NULL COMMENT '总结人用户ID',
  `summary_time` datetime NOT NULL COMMENT '总结时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_crisis_summary_incident_id` FOREIGN KEY (`incident_id`) REFERENCES `crisis_incident` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_incident` (`incident_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='危机处置总结表';


CREATE TABLE IF NOT EXISTS `crisis_incident_attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `incident_id` bigint NOT NULL COMMENT '事件ID（→crisis_incident.id）',
  `file_name` varchar(200) NOT NULL COMMENT '原始文件名（仅展示与下载名）',
  `file_url` varchar(500) NOT NULL COMMENT '访问地址（/file/view/... 或 OSS 公网地址）',
  `file_size` bigint NOT NULL DEFAULT '0' COMMENT '文件大小（字节）',
  `sort_no` int NOT NULL DEFAULT '0' COMMENT '展示顺序',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_crisis_incident_attachment_incident_id` FOREIGN KEY (`incident_id`) REFERENCES `crisis_incident` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  KEY `idx_incident` (`incident_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='危机事件附件';


CREATE TABLE IF NOT EXISTS `ddl_migration_done` (
  `name` varchar(64) NOT NULL,
  `done_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='一次性迁移执行标记（引入）';


CREATE TABLE IF NOT EXISTS `disc_appeal` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `decision_id` bigint NOT NULL COMMENT '被申诉的处分决定ID（→disc_decision.id）',
  `student_id` bigint NOT NULL COMMENT '申诉学生档案ID（→stu_student.id）',
  `reason` varchar(1000) NOT NULL COMMENT '申诉理由',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0待处理 1已处理',
  `handle_by` bigint DEFAULT NULL COMMENT '处理人ID（→sys_user.id）',
  `handle_time` datetime DEFAULT NULL COMMENT '处理时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '处理意见',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_disc_appeal_decision_id` FOREIGN KEY (`decision_id`) REFERENCES `disc_decision` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_disc_appeal_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_decision` (`decision_id`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='处分申诉表';


CREATE TABLE IF NOT EXISTS `disc_case` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '违纪学生档案ID（→stu_student.id）',
  `occur_time` datetime NOT NULL COMMENT '违纪发生时间',
  `location` varchar(100) DEFAULT NULL COMMENT '违纪地点',
  `description` varchar(1000) NOT NULL COMMENT '违纪事实描述',
  `reporter_id` bigint NOT NULL COMMENT '登记人ID（→sys_user.id，谁登记的谁负责）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '事件状态：0待处理 1已处分',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_disc_case_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_student` (`student_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='违纪事件表';


CREATE TABLE IF NOT EXISTS `disc_decision` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `case_id` bigint NOT NULL COMMENT '违纪事件ID（→disc_case.id）',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（冗余存储：查决定时不必回表事件表）',
  `disc_level` tinyint NOT NULL COMMENT '处分级别：1警告 2严重警告 3记过 4留校察看 5开除学籍',
  `decision_no` varchar(50) DEFAULT NULL COMMENT '处分决定文号，如 校学字〔2026〕12号',
  `decision_date` date DEFAULT NULL COMMENT '决定日期',
  `valid_period` int DEFAULT NULL COMMENT '处分期限（月）；开除学籍无期限=NULL',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0决定中 1已生效 2已解除',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `expire_notified` tinyint NOT NULL DEFAULT '0' COMMENT '期满提醒是否已发：0未发 1已发',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_disc_decision_case_id` FOREIGN KEY (`case_id`) REFERENCES `disc_case` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_disc_decision_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_case` (`case_id`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='处分决定表';


CREATE TABLE IF NOT EXISTS `disc_remove` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `decision_id` bigint NOT NULL COMMENT '处分决定ID（→disc_decision.id）',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `reason` varchar(1000) NOT NULL COMMENT '表现总结/解除理由',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0待审批 1已批准 2已驳回',
  `approve_by` bigint DEFAULT NULL COMMENT '审批人ID（→sys_user.id）',
  `approve_time` datetime DEFAULT NULL COMMENT '审批时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '审批意见',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_disc_remove_decision_id` FOREIGN KEY (`decision_id`) REFERENCES `disc_decision` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_disc_remove_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_decision` (`decision_id`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='解除处分申请表';


CREATE TABLE IF NOT EXISTS `edu_class` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `class_code` varchar(20) NOT NULL COMMENT '班级编码（唯一）',
  `college_id` bigint NOT NULL COMMENT '所属学院ID',
  `major_id` bigint NOT NULL COMMENT '所属专业ID',
  `counselor_id` bigint DEFAULT NULL COMMENT '辅导员ID（→sys_user.id）',
  `grade` varchar(10) NOT NULL COMMENT '年级，如 2024',
  `class_name` varchar(50) NOT NULL COMMENT '班级名称',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `uk_class_code_active` varchar(20) GENERATED ALWAYS AS (IF(`deleted` = 0, `class_code`, NULL)) VIRTUAL COMMENT '活跃班级编码唯一键（软删不占位）',
  UNIQUE KEY `uk_class_code_active` (`uk_class_code_active`),
  CONSTRAINT `fk_edu_class_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_edu_class_major_id` FOREIGN KEY (`major_id`) REFERENCES `edu_major` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_edu_class_counselor_id` FOREIGN KEY (`counselor_id`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL,
  PRIMARY KEY (`id`),
  KEY `idx_college` (`college_id`),
  KEY `idx_major` (`major_id`),
  KEY `idx_counselor` (`counselor_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='班级表';


CREATE TABLE IF NOT EXISTS `edu_college` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `college_code` varchar(20) NOT NULL COMMENT '学院编码（唯一）',
  `college_name` varchar(50) NOT NULL COMMENT '学院名称',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `uk_college_code_active` varchar(20) GENERATED ALWAYS AS (IF(`deleted` = 0, `college_code`, NULL)) VIRTUAL COMMENT '活跃学院编码唯一键（软删不占位）',
  UNIQUE KEY `uk_college_code_active` (`uk_college_code_active`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学院表';


CREATE TABLE IF NOT EXISTS `edu_major` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `major_code` varchar(20) NOT NULL COMMENT '专业编码（唯一）',
  `major_name` varchar(50) NOT NULL COMMENT '专业名称',
  `college_id` bigint NOT NULL COMMENT '所属学院ID',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `uk_major_code_active` varchar(20) GENERATED ALWAYS AS (IF(`deleted` = 0, `major_code`, NULL)) VIRTUAL COMMENT '活跃专业编码唯一键（软删不占位）',
  UNIQUE KEY `uk_major_code_active` (`uk_major_code_active`),
  CONSTRAINT `fk_edu_major_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_college` (`college_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='专业表';


CREATE TABLE IF NOT EXISTS `employment_info` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `class_id` bigint DEFAULT NULL COMMENT '班级ID（冗余）',
  `college_id` bigint DEFAULT NULL COMMENT '学院ID（冗余）',
  `graduate_year` varchar(4) NOT NULL COMMENT '毕业年份（yyyy）',
  `agreement_type` tinyint NOT NULL COMMENT '去向类型：1升学 2入伍 3已就业 4考公 5未就业',
  `company_name` varchar(200) DEFAULT NULL COMMENT '单位名称',
  `position` varchar(100) DEFAULT NULL COMMENT '职位',
  `school_name` varchar(200) DEFAULT NULL COMMENT '录取院校',
  `major` varchar(100) DEFAULT NULL COMMENT '录取专业',
  `salary` decimal(10,2) DEFAULT NULL COMMENT '薪资（元/月）',
  `stage` tinyint DEFAULT NULL COMMENT '协议阶段：1已申请纸质协议 2网签完成；NULL=不适用',
  `employer_nature` tinyint DEFAULT NULL COMMENT '单位性质：1个体工商户 2企业 3机关事业单位 4其他',
  `apply_date` date DEFAULT NULL COMMENT '纸质协议申请日期',
  `stamp_date` date DEFAULT NULL COMMENT '盖章上传日期（有值即网签完成）',
  `teacher_name` varchar(50) DEFAULT NULL COMMENT '校内指导老师',
  `invalid` tinyint NOT NULL DEFAULT '0' COMMENT '作废：0正常 1已作废',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0待确认 1已确认 2已驳回',
  `confirm_by` bigint DEFAULT NULL COMMENT '确认人用户ID',
  `confirm_time` datetime DEFAULT NULL COMMENT '确认时间',
  `reject_reason` varchar(500) DEFAULT NULL COMMENT '驳回原因',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  CONSTRAINT `fk_employment_info_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_employment_info_class_id` FOREIGN KEY (`class_id`) REFERENCES `edu_class` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_employment_info_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE SET NULL,
  PRIMARY KEY (`id`),
  KEY `idx_student_year` (`student_id`,`graduate_year`),
  KEY `idx_year_student` (`graduate_year`,`student_id`),
  KEY `idx_status` (`status`),
  KEY `idx_college` (`college_id`),
  KEY `idx_class` (`class_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='就业升学信息表';


CREATE TABLE IF NOT EXISTS `enlist_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `class_id` bigint DEFAULT NULL COMMENT '班级ID（冗余：辅导员本班范围）',
  `college_id` bigint DEFAULT NULL COMMENT '学院ID（冗余：书记/院长本院范围）',
  `apply_year` varchar(4) NOT NULL COMMENT '应征年份（yyyy，一人一年一条在途）',
  `branch` tinyint NOT NULL COMMENT '军种意向：1陆军 2海军 3空军 4火箭军 5武警 6其他',
  `source` tinyint NOT NULL DEFAULT '1' COMMENT '入伍来源：1地方入伍 2学校入伍',
  `batch` varchar(50) DEFAULT NULL COMMENT '批次',
  `native_place` varchar(100) DEFAULT NULL COMMENT '籍贯（县级市）',
  `contact_phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
  `mother_phone` varchar(20) DEFAULT NULL COMMENT '母亲号码',
  `mother_name` varchar(50) DEFAULT NULL COMMENT '母亲姓名',
  `mother_id_card` varchar(18) DEFAULT NULL COMMENT '母亲身份证号',
  `father_phone` varchar(20) DEFAULT NULL COMMENT '父亲电话',
  `father_name` varchar(50) DEFAULT NULL COMMENT '父亲姓名',
  `father_id_card` varchar(18) DEFAULT NULL COMMENT '父亲身份证号',
  `preferential_title` varchar(20) DEFAULT NULL COMMENT '家庭优待金领取人称谓',
  `preferential_name` varchar(50) DEFAULT NULL COMMENT '家庭优待金领取人姓名',
  `home_address` varchar(200) DEFAULT NULL COMMENT '家庭详细地址',
  `enroll_date` date DEFAULT NULL COMMENT '入学时间',
  `expected_graduate_date` date DEFAULT NULL COMMENT '拟毕业时间',
  `education_level` varchar(30) DEFAULT NULL COMMENT '学历层次',
  `suspended` tinyint DEFAULT NULL COMMENT '是否休学：0否 1是',
  `enlist_place` varchar(100) DEFAULT NULL COMMENT '应征地（县级市）',
  `notice_no` varchar(50) DEFAULT NULL COMMENT '入伍通知书编号',
  `material_status` varchar(200) DEFAULT NULL COMMENT '材料收缴情况',
  `schooling_years` varchar(10) DEFAULT NULL COMMENT '学制（2/3/4 等）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0已登记 1初审通过 2终审通过 3已入伍 9已驳回',
  `confirm_by` bigint DEFAULT NULL COMMENT '初审人用户ID（→sys_user.id）',
  `confirm_time` datetime DEFAULT NULL COMMENT '初审时间',
  `confirm_opinion` varchar(500) DEFAULT NULL COMMENT '初审意见',
  `audit_by` bigint DEFAULT NULL COMMENT '终审人用户ID（→sys_user.id）',
  `audit_time` datetime DEFAULT NULL COMMENT '终审时间',
  `audit_opinion` varchar(500) DEFAULT NULL COMMENT '终审意见',
  `reject_by` bigint DEFAULT NULL COMMENT '驳回人用户ID（→sys_user.id）',
  `reject_time` datetime DEFAULT NULL COMMENT '驳回时间',
  `reject_reason` varchar(500) DEFAULT NULL COMMENT '驳回原因（驳回时必填）',
  `enlist_time` datetime DEFAULT NULL COMMENT '入伍时间',
  `retire_time` date DEFAULT NULL COMMENT '退役时间',
  `resume_time` date DEFAULT NULL COMMENT '复学时间',
  `graduate_time` date DEFAULT NULL COMMENT '毕业时间',
  `resume_years` varchar(10) DEFAULT NULL COMMENT '复学就读年限',
  `resume_education_level` varchar(30) DEFAULT NULL COMMENT '复学就读学历层次',
  `study_duration` varchar(50) DEFAULT NULL COMMENT '在校就读时间（1个月/2个月等）',
  `retire_identity` varchar(20) DEFAULT NULL COMMENT '退役身份（士兵/士官/军官）',
  `entrance_exam` varchar(50) DEFAULT NULL COMMENT '参加何种考试考入本校',
  `retire_cert_no` varchar(50) DEFAULT NULL COMMENT '退役证书编号',
  `retire_tuition_due` decimal(10,2) DEFAULT NULL COMMENT '退役复学应缴学费',
  `tuition_aid_amount` decimal(10,2) DEFAULT NULL COMMENT '学费资助金额',
  `tuition_reduce_detail` varchar(500) DEFAULT NULL COMMENT '减免明细',
  `tuition_reduce_form_sent` tinyint DEFAULT NULL COMMENT '学费减免表格是否寄送：0否 1是',
  `grant_paid` tinyint DEFAULT NULL COMMENT '助学金是否发放：0否 1是',
  `grant_amount` decimal(10,2) DEFAULT NULL COMMENT '助学金金额',
  `grant_level` varchar(20) DEFAULT NULL COMMENT '助学金档次（一档/二档/三档）',
  `grant_year` varchar(20) DEFAULT NULL COMMENT '助学金学年（如 2025-2026）',
  `grant_term` varchar(20) DEFAULT NULL COMMENT '助学金学期（秋季学期/春季学期）',
  `tuition_compensated` tinyint DEFAULT NULL COMMENT '学费是否补偿：0否 1是',
  `compensation_amount` decimal(10,2) DEFAULT NULL COMMENT '学费补偿金额',
  `compensation_detail` varchar(500) DEFAULT NULL COMMENT '补偿明细',
  `relationship` varchar(50) DEFAULT NULL COMMENT '与学生关系（持卡人）',
  `card_holder_phone` varchar(20) DEFAULT NULL COMMENT '持卡人手机号',
  `contact_person_phone` varchar(20) DEFAULT NULL COMMENT '联系人手机号',
  `card_holder` varchar(50) DEFAULT NULL COMMENT '持卡人姓名',
  `bank_card_no` varchar(50) DEFAULT NULL COMMENT '银行卡号',
  `bank_branch` varchar(200) DEFAULT NULL COMMENT '开户行（支行）',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  CONSTRAINT `fk_enlist_record_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_enlist_record_class_id` FOREIGN KEY (`class_id`) REFERENCES `edu_class` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_enlist_record_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE SET NULL,
  PRIMARY KEY (`id`),
  KEY `idx_student_year` (`student_id`,`apply_year`),
  KEY `idx_status` (`status`),
  KEY `idx_college` (`college_id`),
  KEY `idx_class` (`class_id`),
  KEY `idx_batch` (`batch`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应征登记表';


CREATE TABLE IF NOT EXISTS `enlist_attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `enlist_id` bigint NOT NULL COMMENT '征兵记录ID（→enlist_record.id）',
  `file_name` varchar(200) NOT NULL COMMENT '原始文件名（仅展示与下载名）',
  `file_url` varchar(500) NOT NULL COMMENT '访问地址（/file/view/... 或 OSS 公网地址）',
  `file_size` bigint NOT NULL DEFAULT '0' COMMENT '文件大小（字节）',
  `sort_no` int NOT NULL DEFAULT '0' COMMENT '展示顺序',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_enlist_attachment_enlist_id` FOREIGN KEY (`enlist_id`) REFERENCES `enlist_record` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  KEY `idx_enlist` (`enlist_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='征兵材料附件';


CREATE TABLE IF NOT EXISTS `enlist_political_review` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `apply_year` varchar(4) NOT NULL COMMENT '应征年份（导入时选择）',
  `batch` varchar(50) DEFAULT NULL COMMENT '批次（春季/秋季）',
  `college_name` varchar(100) DEFAULT NULL COMMENT '学院名称',
  `class_name` varchar(100) DEFAULT NULL COMMENT '班级（专业全称）',
  `class_teacher` varchar(50) DEFAULT NULL COMMENT '班主任',
  `review_students` varchar(500) DEFAULT NULL COMMENT '政审学生',
  `education_status` varchar(30) DEFAULT NULL COMMENT '学历情况（毕业班/在校生/毕业生）',
  `schooling_years` varchar(20) DEFAULT NULL COMMENT '学制（专科二年/本科4年等）',
  `tracking_no` varchar(50) DEFAULT NULL COMMENT '邮政运单号',
  `receiver` varchar(50) DEFAULT NULL COMMENT '收件人',
  `receiver_address` varchar(200) DEFAULT NULL COMMENT '收件地址',
  `sender` varchar(50) DEFAULT NULL COMMENT '寄件人',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_year` (`apply_year`),
  KEY `idx_tracking` (`tracking_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='征兵政审统计';


CREATE TABLE IF NOT EXISTS `keyed_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `keyed_id` bigint NOT NULL COMMENT '重点档案ID（→keyed_student.id）',
  `record_time` datetime NOT NULL COMMENT '帮扶时间',
  `content` varchar(1000) NOT NULL COMMENT '帮扶内容',
  `helper_id` bigint NOT NULL COMMENT '帮扶人用户ID（→sys_user.id）',
  `effect` varchar(500) DEFAULT NULL COMMENT '帮扶效果',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_keyed_record_keyed_id` FOREIGN KEY (`keyed_id`) REFERENCES `keyed_student` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  KEY `idx_keyed` (`keyed_id`,`record_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='重点学生跟踪帮扶记录表';


CREATE TABLE IF NOT EXISTS `keyed_student` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `class_id` bigint DEFAULT NULL COMMENT '班级ID（冗余：辅导员本班范围）',
  `college_id` bigint DEFAULT NULL COMMENT '学院ID（冗余：书记/院长本院范围）',
  `category` tinyint NOT NULL COMMENT '关注类别：1心理健康 2宗教信仰 3身体疾病 4学业困难 5行为困难 6经济困难 7其他',
  `level` tinyint NOT NULL COMMENT '关注等级：1一般 2重点 3紧急',
  `reason` varchar(1000) NOT NULL COMMENT '建档原因',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0在档 1已解除',
  `resolve_reason` varchar(500) DEFAULT NULL COMMENT '解除原因（解除时必填）',
  `resolve_by` bigint DEFAULT NULL COMMENT '解除人用户ID（→sys_user.id）',
  `resolve_time` datetime DEFAULT NULL COMMENT '解除时间',
  `creator_id` bigint NOT NULL COMMENT '建档人用户ID（→sys_user.id）',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_keyed_student_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_keyed_student_class_id` FOREIGN KEY (`class_id`) REFERENCES `edu_class` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_keyed_student_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE SET NULL,
  PRIMARY KEY (`id`),
  KEY `idx_student` (`student_id`),
  KEY `idx_status` (`status`),
  KEY `idx_category` (`category`),
  KEY `idx_college` (`college_id`),
  KEY `idx_class` (`class_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='重点关注学生表';


CREATE TABLE IF NOT EXISTS `keyed_case_attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `keyed_id` bigint NOT NULL COMMENT '重点档案ID（→keyed_student.id）',
  `file_name` varchar(200) NOT NULL COMMENT '原始文件名（仅展示与下载名）',
  `file_url` varchar(500) NOT NULL COMMENT '访问地址（/file/view/... 或 OSS 公网地址）',
  `file_size` bigint NOT NULL DEFAULT '0' COMMENT '文件大小（字节）',
  `sort_no` int NOT NULL DEFAULT '0' COMMENT '展示顺序',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_keyed_case_attachment_keyed_id` FOREIGN KEY (`keyed_id`) REFERENCES `keyed_student` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  KEY `idx_keyed` (`keyed_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='重点档案附件';


CREATE TABLE IF NOT EXISTS `leave_apply` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `leave_type` varchar(50) NOT NULL COMMENT '请假类型（字典 leave_type）',
  `start_time` datetime NOT NULL COMMENT '请假开始时间',
  `end_time` datetime NOT NULL COMMENT '请假结束时间',
  `days` decimal(4,1) NOT NULL COMMENT '请假天数',
  `reason` varchar(500) NOT NULL COMMENT '请假事由',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0草稿 1待辅导员审批 2待书记审批 3已批准 4已驳回 5已销假 6超期未销假 7已撤销',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `current_level` int NOT NULL DEFAULT '1' COMMENT '当前审批级别（多层级流程；status=1 时有效）',
  CONSTRAINT `fk_leave_apply_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_student` (`student_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='请假申请表';


CREATE TABLE IF NOT EXISTS `leave_approve` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `apply_id` bigint NOT NULL COMMENT '请假申请ID（→leave_apply.id）',
  `approve_level` tinyint NOT NULL COMMENT '审批级别：1辅导员 2书记',
  `approver_id` bigint NOT NULL COMMENT '审批人ID（→sys_user.id）',
  `result` tinyint NOT NULL COMMENT '审批结果：1同意 0驳回',
  `opinion` varchar(500) DEFAULT NULL COMMENT '审批意见',
  `approve_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审批时间',
  CONSTRAINT `fk_leave_approve_apply_id` FOREIGN KEY (`apply_id`) REFERENCES `leave_apply` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  KEY `idx_apply` (`apply_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='请假审批记录表';


CREATE TABLE IF NOT EXISTS `leave_flow_level` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `level_no` int NOT NULL COMMENT '级别序号 1..N（连续，越小越先审批）',
  `role_codes` varchar(200) NOT NULL COMMENT '本级审批角色编码（逗号分隔，如 counselor,dean）',
  `max_days` decimal(4,1) DEFAULT NULL COMMENT '本级负责的天数上限；超过转下一级；NULL=不限（仅最后一级）',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_level_no` (`level_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='请假审批层级配置（管理员可配，管理员在系统管理页面维护）';


CREATE TABLE IF NOT EXISTS `media_article` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `platform_id` bigint NOT NULL COMMENT '平台 ID → media_platform.id',
  `platform_name` varchar(50) NOT NULL COMMENT '平台名称快照（冗余：平台改名不篡改历史统计口径）',
  `college_id` bigint NOT NULL COMMENT '归属学院（登记时取登记人学院；数据范围过滤列）',
  `title` varchar(200) NOT NULL COMMENT '标题',
  `level` varchar(20) DEFAULT NULL COMMENT '级别：国家级/省级/市级/校级等（字符串存储，暂不枚举）',
  `publish_time` date NOT NULL COMMENT '发布时间',
  `url` varchar(500) DEFAULT NULL COMMENT '作品链接',
  `author` varchar(200) DEFAULT NULL COMMENT '作者，多人逗号分隔',
  `content` varchar(500) DEFAULT NULL COMMENT '内容简介',
  `cover_image` varchar(500) DEFAULT NULL COMMENT '佐证图片地址（文件上传功能返回的 url）',
  `read_count` int NOT NULL DEFAULT '0' COMMENT '阅读量',
  `like_count` int NOT NULL DEFAULT '0' COMMENT '点赞数',
  `watch_count` int NOT NULL DEFAULT '0' COMMENT '在看数',
  `comment_count` int NOT NULL DEFAULT '0' COMMENT '评论数',
  `score` decimal(5,2) NOT NULL DEFAULT '0.00' COMMENT '考核分值',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator_id` bigint NOT NULL COMMENT '登记人（sys_user.id）',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  CONSTRAINT `fk_media_article_platform_id` FOREIGN KEY (`platform_id`) REFERENCES `media_platform` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_media_article_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_platform` (`platform_id`),
  KEY `idx_college` (`college_id`),
  KEY `idx_level` (`level`),
  KEY `idx_publish_time` (`publish_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学院宣传作品登记表';


CREATE TABLE IF NOT EXISTS `media_platform` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(50) NOT NULL COMMENT '平台名称，如：外媒、学校网站、微信原创、抖音、视频号、云尚信息原创推文',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序号，越小越靠前',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：1启用 0停用（停用不出现在登记下拉，历史作品不受影响）',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `uk_name_active` varchar(50) GENERATED ALWAYS AS (IF(`deleted` = 0, `name`, NULL)) VIRTUAL COMMENT '活跃平台名称唯一键（软删不占位）',
  UNIQUE KEY `uk_name_active` (`uk_name_active`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='媒体平台字典表（，替代旧 MediaPlatform 枚举）';


CREATE TABLE IF NOT EXISTS `org_apply` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `apply_type` tinyint NOT NULL COMMENT '申请类型：1成立 2解散（OrgApplyType 枚举）',
  `target_unit_id` bigint DEFAULT NULL COMMENT '解散时必填：要解散的组织 ID',
  `applicant_student_id` bigint NOT NULL COMMENT '申请人学生档案 ID（stu_student.id）',
  `unit_type` tinyint DEFAULT NULL COMMENT '成立时必填：1社团 2学生会',
  `unit_name` varchar(100) DEFAULT NULL COMMENT '成立时的组织名称',
  `parent_id` bigint DEFAULT NULL COMMENT '成立"部门"时指向所属学生会 ID',
  `college_id` bigint NOT NULL COMMENT '归属学院 ID（由申请人档案推导，服务端落库，前端不传）',
  `advisor` varchar(50) DEFAULT NULL COMMENT '指导老师',
  `reason` varchar(500) DEFAULT NULL COMMENT '申请理由',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0待审批 1通过 2驳回 3撤回（OrgApplyStatus 枚举）',
  `reviewer_id` bigint DEFAULT NULL COMMENT '审批人（sys_user.id，教师=团委书记口径）',
  `review_opinion` varchar(255) DEFAULT NULL COMMENT '审批意见（驳回时必填）',
  `review_time` datetime DEFAULT NULL COMMENT '审批时间',
  `apply_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  CONSTRAINT `fk_org_apply_target_unit_id` FOREIGN KEY (`target_unit_id`) REFERENCES `org_unit` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_org_apply_applicant_student_id` FOREIGN KEY (`applicant_student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_org_apply_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_status_college` (`status`,`college_id`),
  KEY `idx_applicant` (`applicant_student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='组织成立/解散申请';


CREATE TABLE IF NOT EXISTS `org_member` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `unit_id` bigint NOT NULL COMMENT '组织 ID（org_unit.id）',
  `student_id` bigint NOT NULL COMMENT '学生档案 ID（stu_student.id，与全项目口径一致，不是 sys_user.id）',
  `member_role` tinyint NOT NULL DEFAULT '5' COMMENT '身份：1正职(主席/部长/负责人/社长,可多人) 2副职 3团委副书记 4干事 5成员（OrgMemberRole 枚举）',
  `join_date` date DEFAULT NULL COMMENT '加入日期',
  `quit_date` date DEFAULT NULL COMMENT '退出日期（在册时为空）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：1在册 2已退出（OrgMemberStatus 枚举）',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注（可记具体称谓，如"宣传部部长"）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `uk_unit_student_active` varchar(64) GENERATED ALWAYS AS (IF(`deleted` = 0, CONCAT(`unit_id`, '-', `student_id`), NULL)) VIRTUAL COMMENT '活跃成员唯一键（软删不占位）',
  UNIQUE KEY `uk_unit_student_active` (`uk_unit_student_active`),
  CONSTRAINT `fk_org_member_unit_id` FOREIGN KEY (`unit_id`) REFERENCES `org_unit` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_org_member_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='组织成员';


CREATE TABLE IF NOT EXISTS `org_member_apply` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `apply_type` tinyint NOT NULL COMMENT '申请类型：1入社 2任职（OrgMemberApplyType 枚举）',
  `unit_id` bigint NOT NULL COMMENT '目标组织 ID（org_unit.id）',
  `student_id` bigint NOT NULL COMMENT '申请人学生档案 ID（stu_student.id）',
  `target_role` tinyint DEFAULT NULL COMMENT '任职申请必填：1正职 2副职 3团委副书记',
  `reason` varchar(500) DEFAULT NULL COMMENT '申请理由',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0待审批 1通过 2驳回（OrgApplyStatus 枚举）',
  `reviewer_id` bigint DEFAULT NULL COMMENT '审批人（sys_user.id）',
  `review_opinion` varchar(255) DEFAULT NULL COMMENT '审批意见（驳回时必填）',
  `review_time` datetime DEFAULT NULL COMMENT '审批时间',
  `apply_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  CONSTRAINT `fk_org_member_apply_unit_id` FOREIGN KEY (`unit_id`) REFERENCES `org_unit` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_org_member_apply_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_unit_status` (`unit_id`,`status`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='入社/任职申请';


CREATE TABLE IF NOT EXISTS `org_unit` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `unit_code` varchar(50) NOT NULL COMMENT '组织编号（唯一，如 CLUB_CS/SU_ORG/SU_ORG_PROP）',
  `unit_name` varchar(100) NOT NULL COMMENT '组织名称',
  `unit_type` tinyint NOT NULL COMMENT '类型：1社团 2学生会（含其部门）（OrgUnitType 枚举）',
  `parent_id` bigint NOT NULL DEFAULT '0' COMMENT '上级组织 ID，0=顶层；学生会部门指向所属学生会',
  `college_id` bigint NOT NULL COMMENT '挂靠学院 ID（edu_college.id，院级口径下必填）',
  `advisor` varchar(50) DEFAULT NULL COMMENT '指导老师（团委书记/指导老师，教师，可空）',
  `description` varchar(500) DEFAULT NULL COMMENT '组织简介',
  `founded_date` date DEFAULT NULL COMMENT '成立日期',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：1正常 2已解散（OrgUnitStatus 枚举）',
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序号',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `uk_unit_code_active` varchar(50) GENERATED ALWAYS AS (IF(`deleted` = 0, `unit_code`, NULL)) VIRTUAL COMMENT '活跃组织编号唯一键（软删不占位）',
  UNIQUE KEY `uk_unit_code_active` (`uk_unit_code_active`),
  CONSTRAINT `fk_org_unit_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_parent` (`parent_id`),
  KEY `idx_college` (`college_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学生组织（社团/学生会）';


CREATE TABLE IF NOT EXISTS `party_dev_material` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `profile_id` bigint NOT NULL COMMENT '党团档案 ID（party_profile.id，入党类档案）',
  `step_id` int NOT NULL COMMENT '步骤 ID → party_dev_step.id',
  `step_name` varchar(50) NOT NULL COMMENT '步骤名快照（字典改名不篡改历史材料）',
  `title` varchar(100) DEFAULT NULL COMMENT '材料标题（可空默认取步骤名）',
  `image_url` varchar(500) NOT NULL COMMENT '图片地址（/file/upload 返回的 url，支持一步多图）',
  `audit_status` tinyint NOT NULL DEFAULT '0' COMMENT '0待审核 1已通过 2已打回（打回后学生可改）',
  `audit_by` bigint DEFAULT NULL COMMENT '审核人',
  `audit_time` datetime DEFAULT NULL COMMENT '最近审核时间',
  `audit_opinion` varchar(200) DEFAULT NULL COMMENT '审核意见/打回原因',
  `uploader_id` bigint NOT NULL COMMENT '上传人（学生本人或教师代传）',
  `deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT `fk_party_dev_material_step_id` FOREIGN KEY (`step_id`) REFERENCES `party_dev_step` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_party_dev_material_profile_id` FOREIGN KEY (`profile_id`) REFERENCES `party_profile` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  KEY `idx_profile_step` (`profile_id`,`step_id`),
  KEY `idx_audit` (`audit_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='入党发展材料（图片登记，）';


CREATE TABLE IF NOT EXISTS `party_dev_step` (
  `id` int NOT NULL COMMENT '显式 id：101 起按阶段分段',
  `stage` tinyint NOT NULL COMMENT '所属大阶段：1~5（PartyStage 码）',
  `step_name` varchar(50) NOT NULL COMMENT '步骤名称',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '阶段内排序',
  `required` tinyint NOT NULL DEFAULT '1' COMMENT '1 必答（进门闸计入） 0 可选（记录性）',
  `time_hint` varchar(100) DEFAULT NULL COMMENT '时限提示文案（仅提醒，不做硬校验）',
  `deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_stage` (`stage`,`sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='入党发展步骤字典';


CREATE TABLE IF NOT EXISTS `party_process` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `stage` tinyint NOT NULL COMMENT '阶段：1入党申请人 2积极分子 3发展对象 4预备党员 5正式党员',
  `stage_status` tinyint NOT NULL DEFAULT '0' COMMENT '阶段状态：0进行中 1已完成',
  `enter_date` date DEFAULT NULL COMMENT '进入本阶段的日期',
  `complete_date` date DEFAULT NULL COMMENT '完成日期（完成时回填）',
  `approver_id` bigint DEFAULT NULL COMMENT '操作人ID（→sys_user.id）',
  `opinion` varchar(500) DEFAULT NULL COMMENT '阶段意见',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_party_process_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_student_status` (`student_id`,`stage_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='入党流程推进记录表';


CREATE TABLE IF NOT EXISTS `party_profile` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint DEFAULT NULL COMMENT '学生档案ID（→stu_student.id；教师档案为 NULL）',
  `person_type` tinyint NOT NULL DEFAULT '2' COMMENT '人员类型：1教师 2学生',
  `user_id` bigint DEFAULT NULL COMMENT '登录账号ID（→sys_user.id；教师档案必填）',
  `profile_type` tinyint NOT NULL DEFAULT '3' COMMENT '档案身份：1党员 2预备党员 3团员（ProfileType 枚举）',
  `current_stage` tinyint DEFAULT NULL COMMENT '教师档案起始/当前阶段（1~6；学生走 party_process）',
  `branch_name` varchar(100) DEFAULT NULL COMMENT '所在支部，如 计算机学院学生第一党支部',
  `join_date` date DEFAULT NULL COMMENT '入团/入党日期',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `uk_student_active` varchar(64) GENERATED ALWAYS AS (IF(`deleted` = 0 AND `student_id` IS NOT NULL, CONCAT(`student_id`, '-', `profile_type`), NULL)) VIRTUAL COMMENT '活跃学生档案唯一键（软删不占位）',
  `uk_user_active` bigint GENERATED ALWAYS AS (IF(`deleted` = 0, `user_id`, NULL)) VIRTUAL COMMENT '活跃账号唯一键（软删不占位）',
  UNIQUE KEY `uk_student_active` (`uk_student_active`),
  UNIQUE KEY `uk_user_active` (`uk_user_active`),
  CONSTRAINT `fk_party_profile_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_party_profile_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='党团员档案表';


CREATE TABLE IF NOT EXISTS `stu_profile_change` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `student_id` bigint NOT NULL COMMENT '学生档案 ID',
  `name` varchar(50) DEFAULT NULL COMMENT '申请修改的姓名',
  `gender` tinyint DEFAULT NULL COMMENT '申请修改的性别',
  `birth_date` date DEFAULT NULL COMMENT '申请修改的出生日期',
  `id_card` varchar(18) DEFAULT NULL COMMENT '申请修改的身份证号',
  `phone` varchar(20) DEFAULT NULL COMMENT '申请修改的联系电话',
  `email` varchar(100) DEFAULT NULL COMMENT '申请修改的邮箱',
  `native_place` varchar(100) DEFAULT NULL COMMENT '申请修改的籍贯',
  `former_name` varchar(50) DEFAULT NULL,
  `english_name` varchar(100) DEFAULT NULL,
  `nationality` varchar(30) DEFAULT NULL,
  `political_status` varchar(50) DEFAULT NULL,
  `political_join_date` date DEFAULT NULL,
  `household_address` varchar(200) DEFAULT NULL,
  `blood_type` varchar(10) DEFAULT NULL,
  `student_category` varchar(50) DEFAULT NULL,
  `enrollment_date` date DEFAULT NULL,
  `education_level` varchar(30) DEFAULT NULL,
  `study_length` varchar(20) DEFAULT NULL,
  `enrollment_type` varchar(50) DEFAULT NULL,
  `contact_address` varchar(200) DEFAULT NULL,
  `home_phone` varchar(20) DEFAULT NULL,
  `postal_code` varchar(10) DEFAULT NULL,
  `qq` varchar(20) DEFAULT NULL,
  `marital_status` varchar(20) DEFAULT NULL,
  `height_cm` decimal(5,2) DEFAULT NULL,
  `weight_kg` decimal(5,2) DEFAULT NULL,
  `health_status` varchar(50) DEFAULT NULL,
  `religion` varchar(50) DEFAULT NULL,
  `source_province` varchar(50) DEFAULT NULL,
  `high_school` varchar(100) DEFAULT NULL,
  `candidate_no` varchar(50) DEFAULT NULL,
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0待审核 1已通过 2已驳回',
  `reviewer_id` bigint DEFAULT NULL COMMENT '审核辅导员账号 ID',
  `review_remark` varchar(255) DEFAULT NULL COMMENT '审核意见',
  `submit_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `review_time` datetime DEFAULT NULL,
  CONSTRAINT `fk_stu_profile_change_student_id` FOREIGN KEY (`student_id`) REFERENCES `stu_student` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_profile_change_student` (`student_id`,`status`),
  KEY `idx_profile_change_status` (`status`,`submit_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学生个人信息变更申请';


CREATE TABLE IF NOT EXISTS `stu_student` (
  `school_student_id` varchar(100) DEFAULT NULL COMMENT '学校学号ID（外部标识，非系统主键）',
  `candidate_source` varchar(100) DEFAULT NULL COMMENT '考生来源',
  `exam_type` varchar(100) DEFAULT NULL COMMENT '考试类型',
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '登录账号ID（→sys_user.id）',
  `name` varchar(50) NOT NULL COMMENT '姓名',
  `gender` tinyint NOT NULL DEFAULT '0' COMMENT '性别：0未知 1男 2女',
  `birth_date` date DEFAULT NULL COMMENT '出生日期',
  `id_card` varchar(18) DEFAULT NULL COMMENT '身份证号',
  `phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
  `native_place` varchar(100) DEFAULT NULL COMMENT '籍贯',
  `class_id` bigint DEFAULT NULL COMMENT '所在班级（→edu_class.id）',
  `enroll_year` varchar(10) DEFAULT NULL COMMENT '入学年份',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '学籍状态：0在读 1休学 2退学 3毕业 4入伍保留学籍',
  `dorm_building` varchar(50) DEFAULT NULL COMMENT '宿舍楼',
  `dorm_room` varchar(50) DEFAULT NULL COMMENT '宿舍号',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `archived` tinyint NOT NULL DEFAULT '0' COMMENT '归档状态：0未归档 1已归档',
  `archive_time` datetime DEFAULT NULL COMMENT '归档时间',
  `archive_by` bigint DEFAULT NULL COMMENT '归档操作人ID',
  `archive_reason` varchar(500) DEFAULT NULL COMMENT '归档原因',
  `archive_batch_no` varchar(64) DEFAULT NULL COMMENT '归档批次号',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `former_name` varchar(50) DEFAULT NULL,
  `english_name` varchar(100) DEFAULT NULL,
  `nationality` varchar(30) DEFAULT NULL,
  `political_status` varchar(50) DEFAULT NULL,
  `political_join_date` date DEFAULT NULL,
  `household_address` varchar(200) DEFAULT NULL,
  `blood_type` varchar(10) DEFAULT NULL,
  `student_category` varchar(50) DEFAULT NULL,
  `enrollment_date` date DEFAULT NULL,
  `education_level` varchar(30) DEFAULT NULL,
  `study_length` varchar(20) DEFAULT NULL,
  `enrollment_type` varchar(50) DEFAULT NULL,
  `contact_address` varchar(200) DEFAULT NULL,
  `home_phone` varchar(20) DEFAULT NULL,
  `postal_code` varchar(10) DEFAULT NULL,
  `qq` varchar(20) DEFAULT NULL,
  `marital_status` varchar(20) DEFAULT NULL,
  `height_cm` decimal(5,2) DEFAULT NULL,
  `weight_kg` decimal(5,2) DEFAULT NULL,
  `health_status` varchar(50) DEFAULT NULL,
  `religion` varchar(50) DEFAULT NULL,
  `source_province` varchar(50) DEFAULT NULL,
  `high_school` varchar(100) DEFAULT NULL,
  `candidate_no` varchar(50) DEFAULT NULL,
  `admission_notice_no` varchar(50) DEFAULT NULL COMMENT '录取通知书编号',
  `foreign_language` varchar(50) DEFAULT NULL COMMENT '外语语种',
  `specialty` varchar(500) DEFAULT NULL COMMENT '考生特长',
  `volunteer_no` int DEFAULT NULL COMMENT '志愿号',
  `admission_score` decimal(10,2) DEFAULT NULL COMMENT '投档成绩',
  `candidate_type` varchar(50) DEFAULT NULL COMMENT '考生类型',
  `exam_category` varchar(100) DEFAULT NULL COMMENT '报考科类',
  `candidate_category` varchar(50) DEFAULT NULL COMMENT '考生类别',
  `graduation_category` varchar(50) DEFAULT NULL COMMENT '毕业类别',
  `high_school_code` varchar(50) DEFAULT NULL COMMENT '毕业中学代码',
  `nationality_1` varchar(30) DEFAULT NULL COMMENT '民族1',
  `id_type` varchar(50) DEFAULT NULL COMMENT '证件类别',
  `phone2` varchar(20) DEFAULT NULL COMMENT '联系手机2',
  `recipient` varchar(50) DEFAULT NULL COMMENT '收件人',
  `rewards_punishments` varchar(1000) DEFAULT NULL COMMENT '考生奖励和处分',
  `total_score` decimal(10,2) DEFAULT NULL COMMENT '总分',
  `information_technology_score` decimal(10,2) DEFAULT NULL COMMENT '信息技术',
  `bonus_score` decimal(10,2) DEFAULT NULL COMMENT '照顾分',
  `culture_total_score` decimal(10,2) DEFAULT NULL COMMENT '文化总分',
  `culture_admission_score` decimal(10,2) DEFAULT NULL COMMENT '文化投档分',
  `major_base_score` decimal(10,2) DEFAULT NULL COMMENT '专业基准分',
  `uk_user_id_active` bigint GENERATED ALWAYS AS (IF(`deleted` = 0, `user_id`, NULL)) VIRTUAL COMMENT '活跃学生账号唯一键（软删不占位）',
  UNIQUE KEY `uk_user_id_active` (`uk_user_id_active`),
  CONSTRAINT `fk_stu_student_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_stu_student_class_id` FOREIGN KEY (`class_id`) REFERENCES `edu_class` (`id`) ON DELETE SET NULL,
  PRIMARY KEY (`id`),
  KEY `idx_class` (`class_id`),
  KEY `idx_status` (`status`),
  KEY `idx_archive` (`archived`, `deleted`, `class_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='学生档案表';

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


CREATE TABLE IF NOT EXISTS `sys_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `config_key` varchar(50) NOT NULL COMMENT '参数键（唯一）',
  `config_value` varchar(500) DEFAULT NULL COMMENT '参数值',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统参数表';


CREATE TABLE IF NOT EXISTS `sys_dict_data` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `dict_code` varchar(50) NOT NULL COMMENT '所属类型编码',
  `dict_label` varchar(100) NOT NULL COMMENT '展示标签',
  `dict_value` varchar(100) NOT NULL COMMENT '存储值',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_code_value` (`dict_code`,`dict_value`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='字典数据表';


CREATE TABLE IF NOT EXISTS `sys_dict_type` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `dict_code` varchar(50) NOT NULL COMMENT '字典类型编码',
  `dict_name` varchar(100) NOT NULL COMMENT '类型名称',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_code` (`dict_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='字典类型表';


CREATE TABLE IF NOT EXISTS `sys_menu` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id` bigint NOT NULL DEFAULT '0' COMMENT '父菜单ID，0=根',
  `menu_name` varchar(50) NOT NULL COMMENT '菜单名称',
  `menu_type` char(1) NOT NULL DEFAULT 'M' COMMENT '类型：D目录 C菜单 F按钮',
  `path` varchar(200) DEFAULT NULL COMMENT '前端路由路径',
  `perms` varchar(100) DEFAULT NULL COMMENT '权限标识，如 system:user:list',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='菜单权限表';


CREATE TABLE IF NOT EXISTS `sys_message` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '接收人ID（→sys_user.id）',
  `title` varchar(100) NOT NULL COMMENT '标题',
  `content` varchar(500) DEFAULT NULL COMMENT '内容',
  `is_read` tinyint NOT NULL DEFAULT '0' COMMENT '是否已读：0未读 1已读',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_sys_message_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  KEY `idx_user_read` (`user_id`,`is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='站内消息表';


CREATE TABLE IF NOT EXISTS `sys_notice` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `title` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '标题',
  `content` varchar(5000) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '正文（纯文本/简单换行）',
  `notice_type` tinyint NOT NULL DEFAULT '1' COMMENT '类型：1公告 2通知 3紧急',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0草稿/已撤回 1已发布',
  `publisher_id` bigint NOT NULL COMMENT '发布人（sys_user.id）',
  `college_id` bigint DEFAULT NULL COMMENT '归属学院：教师=本院；NULL=admin发布的全校可见',
  `publish_time` datetime DEFAULT NULL COMMENT '最近一次发布时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_sys_notice_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE RESTRICT,
  PRIMARY KEY (`id`),
  KEY `idx_college` (`college_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='公告通知';


-- 公告附件：文件本体走 /file/upload（本地 uploads 或 OSS），这里只存展示与下载元数据
CREATE TABLE IF NOT EXISTS `sys_notice_attachment` (
  `id`          bigint       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `notice_id`   bigint       NOT NULL COMMENT '公告 ID（sys_notice.id）',
  `file_name`   varchar(200) NOT NULL COMMENT '原始文件名（仅展示与下载名）',
  `file_url`    varchar(500) NOT NULL COMMENT '访问地址（/file/view/... 或 OSS 公网地址）',
  `file_size`   bigint       NOT NULL DEFAULT '0' COMMENT '文件大小（字节）',
  `sort_no`     int          NOT NULL DEFAULT '0' COMMENT '展示顺序',
  `create_time` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `fk_sys_notice_attachment_notice_id` FOREIGN KEY (`notice_id`) REFERENCES `sys_notice` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  KEY `idx_notice` (`notice_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='公告附件';


CREATE TABLE IF NOT EXISTS `sys_oper_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint DEFAULT NULL COMMENT '操作人ID',
  `username` varchar(50) DEFAULT NULL COMMENT '操作人账号',
  `module` varchar(50) NOT NULL COMMENT '模块名',
  `action` varchar(100) NOT NULL COMMENT '动作',
  `method` varchar(200) DEFAULT NULL COMMENT '被调用的类.方法',
  `params` varchar(2000) DEFAULT NULL COMMENT '参数摘要',
  `ip` varchar(50) DEFAULT NULL COMMENT '来源 IP',
  `result` tinyint NOT NULL DEFAULT '1' COMMENT '结果：1成功 0失败',
  `error_msg` varchar(500) DEFAULT NULL COMMENT '失败原因',
  `cost_time` bigint NOT NULL DEFAULT '0' COMMENT '耗时（毫秒）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='操作日志表';


CREATE TABLE IF NOT EXISTS `sys_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_code` varchar(50) NOT NULL COMMENT '角色编码：admin/secretary/counselor/student_admin/student',
  `role_name` varchar(50) NOT NULL COMMENT '角色名称',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `uk_role_code_active` varchar(50) GENERATED ALWAYS AS (IF(`deleted` = 0, `role_code`, NULL)) VIRTUAL COMMENT '活跃角色编码唯一键（软删不占位）',
  UNIQUE KEY `uk_role_code_active` (`uk_role_code_active`),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色表';


CREATE TABLE IF NOT EXISTS `sys_role_menu` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `menu_id` bigint NOT NULL COMMENT '菜单ID',
  CONSTRAINT `fk_sys_role_menu_role_id` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_sys_role_menu_menu_id` FOREIGN KEY (`menu_id`) REFERENCES `sys_menu` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_menu` (`role_id`,`menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色-菜单关联表';


CREATE TABLE IF NOT EXISTS `sys_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` varchar(50) NOT NULL COMMENT '登录账号',
  `password` varchar(100) NOT NULL COMMENT '登录密码（BCrypt 密文）',
  `real_name` varchar(50) DEFAULT NULL COMMENT '真实姓名',
  `user_type` tinyint NOT NULL DEFAULT '2' COMMENT '用户身份：1教师/管理岗 2学生',
  `user_no` varchar(50) DEFAULT NULL COMMENT '工号(教师/管理岗)，学生为NULL',
  `phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
  `email` varchar(100) DEFAULT NULL COMMENT '邮箱',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `must_change_password` tinyint NOT NULL DEFAULT '0' COMMENT '是否必须修改密码：0否 1是（首次登录/管理员重置后）',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `college_id` bigint DEFAULT NULL COMMENT '所属学院ID（教师/管理岗归属）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `avatar_url` varchar(500) DEFAULT NULL COMMENT '头像访问地址',
  `gender` tinyint DEFAULT '0' COMMENT '教师性别：0未知 1男 2女',
  `birth_date` date DEFAULT NULL COMMENT '教师出生日期',
  `id_card` varchar(18) DEFAULT NULL COMMENT '教师身份证号',
  `department` varchar(100) DEFAULT NULL COMMENT '所属系部或教研室',
  `job_title` varchar(50) DEFAULT NULL COMMENT '职称',
  `hire_date` date DEFAULT NULL COMMENT '入职日期',
  `education` varchar(50) DEFAULT NULL COMMENT '最高学历',
  `specialty` varchar(100) DEFAULT NULL COMMENT '专业方向',
  `office_location` varchar(100) DEFAULT NULL COMMENT '办公地点',
  `address` varchar(200) DEFAULT NULL COMMENT '通讯地址',
  `emergency_contact` varchar(50) DEFAULT NULL COMMENT '紧急联系人',
  `emergency_phone` varchar(20) DEFAULT NULL COMMENT '紧急联系电话',
  `uk_username_active` varchar(50) GENERATED ALWAYS AS (IF(`deleted` = 0, `username`, NULL)) VIRTUAL COMMENT '活跃登录账号唯一键（软删不占位）',
  `uk_user_no_active` varchar(50) GENERATED ALWAYS AS (IF(`deleted` = 0, `user_no`, NULL)) VIRTUAL COMMENT '活跃学号工号唯一键（软删不占位）',
  UNIQUE KEY `uk_username_active` (`uk_username_active`),
  UNIQUE KEY `uk_user_no_active` (`uk_user_no_active`),
  CONSTRAINT `fk_sys_user_college_id` FOREIGN KEY (`college_id`) REFERENCES `edu_college` (`id`) ON DELETE SET NULL,
  PRIMARY KEY (`id`),
  KEY `idx_user_type` (`user_type`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户表';


CREATE TABLE IF NOT EXISTS `sys_user_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  CONSTRAINT `fk_sys_user_role_user_id` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_sys_user_role_role_id` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`) ON DELETE CASCADE,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`,`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户-角色关联表';

-- =============================================================================
-- 基础种子
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 组织架构最小种子（第 9/10/11 课）：空库初始化后即可直接建账号、分班级、录学生。
-- 显式主键固定，保证 edu_major.college_id / edu_class.major_id 的引用长期稳定。
-- 顺序必须为 学院 → 专业 → 班级，避免引用未建的上级。
-- -----------------------------------------------------------------------------
INSERT  IGNORE INTO `edu_college` (`id`, `college_code`, `college_name`, `sort`, `status`, `deleted`) VALUES (1,'CS','计算机学院',1,0,0);
INSERT  IGNORE INTO `edu_college` (`id`, `college_code`, `college_name`, `sort`, `status`, `deleted`) VALUES (2,'FL','外国语学院',2,0,0);
INSERT  IGNORE INTO `edu_college` (`id`, `college_code`, `college_name`, `sort`, `status`, `deleted`) VALUES (3,'BS','商学院',3,0,0);

INSERT  IGNORE INTO `edu_major` (`id`, `major_code`, `major_name`, `college_id`, `sort`, `status`, `deleted`) VALUES (1,'SE','软件工程',1,1,0,0);
INSERT  IGNORE INTO `edu_major` (`id`, `major_code`, `major_name`, `college_id`, `sort`, `status`, `deleted`) VALUES (2,'CS','计算机科学与技术',1,2,0,0);
INSERT  IGNORE INTO `edu_major` (`id`, `major_code`, `major_name`, `college_id`, `sort`, `status`, `deleted`) VALUES (3,'EN','英语',2,1,0,0);
INSERT  IGNORE INTO `edu_major` (`id`, `major_code`, `major_name`, `college_id`, `sort`, `status`, `deleted`) VALUES (4,'JP','日语',2,2,0,0);
INSERT  IGNORE INTO `edu_major` (`id`, `major_code`, `major_name`, `college_id`, `sort`, `status`, `deleted`) VALUES (5,'AC','会计学',3,1,0,0);
INSERT  IGNORE INTO `edu_major` (`id`, `major_code`, `major_name`, `college_id`, `sort`, `status`, `deleted`) VALUES (6,'MK','市场营销',3,2,0,0);

INSERT  IGNORE INTO `edu_class` (`id`, `class_code`, `college_id`, `major_id`, `grade`, `class_name`, `sort`, `status`, `deleted`) VALUES (1,'SE2401',1,1,'2024','2024级软件工程1班',1,0,0);
INSERT  IGNORE INTO `edu_class` (`id`, `class_code`, `college_id`, `major_id`, `grade`, `class_name`, `sort`, `status`, `deleted`) VALUES (2,'SE2402',1,1,'2024','2024级软件工程2班',2,0,0);
INSERT  IGNORE INTO `edu_class` (`id`, `class_code`, `college_id`, `major_id`, `grade`, `class_name`, `sort`, `status`, `deleted`) VALUES (3,'CS2401',1,2,'2024','2024级计算机科学与技术1班',3,0,0);
INSERT  IGNORE INTO `edu_class` (`id`, `class_code`, `college_id`, `major_id`, `grade`, `class_name`, `sort`, `status`, `deleted`) VALUES (4,'EN2401',2,3,'2024','2024级英语1班',4,0,0);

INSERT  IGNORE INTO `sys_role` (`id`, `role_code`, `role_name`, `sort`, `status`, `deleted`, `remark`, `create_time`) VALUES (1,'admin','管理员',1,0,0,NULL,'2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_role` (`id`, `role_code`, `role_name`, `sort`, `status`, `deleted`, `remark`, `create_time`) VALUES (2,'secretary','学工书记',2,0,0,NULL,'2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_role` (`id`, `role_code`, `role_name`, `sort`, `status`, `deleted`, `remark`, `create_time`) VALUES (3,'counselor','辅导员',3,0,0,NULL,'2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_role` (`id`, `role_code`, `role_name`, `sort`, `status`, `deleted`, `remark`, `create_time`) VALUES (4,'student_admin','学生管理员',4,0,0,NULL,'2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_role` (`id`, `role_code`, `role_name`, `sort`, `status`, `deleted`, `remark`, `create_time`) VALUES (5,'student','学生',5,0,0,NULL,'2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_role` (`id`, `role_code`, `role_name`, `sort`, `status`, `deleted`, `remark`, `create_time`) VALUES (11,'dean','院长',2,0,0,'业务权限最大角色：全部业务数据范围兜底','2026-09-07 21:29:52');
INSERT  IGNORE INTO `sys_role` (`id`, `role_code`, `role_name`, `sort`, `status`, `deleted`, `remark`, `create_time`) VALUES (169,'club_leader','社团负责人',5,0,0,'社团/学生会负责人：管本组织的事务；数据范围由 org_member.member_role 决定','2026-09-11 00:14:55');

INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (1,0,'系统管理','D','/system',NULL,1,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (2,1,'用户管理','C','/system/user','system:user:list',1,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (3,1,'角色管理','C','/system/role','system:role:list',2,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (4,2,'用户新增','F',NULL,'system:user:add',1,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (5,2,'用户删除','F',NULL,'system:user:delete',2,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (6,3,'角色新增','F',NULL,'system:role:add',1,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (7,3,'角色删除','F',NULL,'system:role:delete',2,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (11,2,'用户修改','F',NULL,'system:user:update',4,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (12,1,'字典管理','C','/system/dict','system:dict:list',3,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (13,12,'字典新增','F',NULL,'system:dict:add',1,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (14,12,'字典修改','F',NULL,'system:dict:update',2,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (15,12,'字典删除','F',NULL,'system:dict:delete',3,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (16,1,'参数管理','C','/system/config','system:config:list',4,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (17,16,'参数新增','F',NULL,'system:config:add',1,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (18,16,'参数修改','F',NULL,'system:config:update',2,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (19,16,'参数删除','F',NULL,'system:config:delete',3,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (20,1,'日志管理','C','/system/log','system:operlog:list',5,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (21,1,'学院管理','C','/system/college','system:college:list',6,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (22,21,'学院新增','F',NULL,'system:college:add',1,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (23,21,'学院修改','F',NULL,'system:college:update',2,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (24,21,'学院删除','F',NULL,'system:college:delete',3,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (25,1,'专业管理','C','/system/major','system:major:list',7,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (26,25,'专业新增','F',NULL,'system:major:add',1,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (27,25,'专业修改','F',NULL,'system:major:update',2,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (28,25,'专业删除','F',NULL,'system:major:delete',3,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (29,1,'班级管理','C','/system/class','system:class:list',8,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (30,29,'班级新增','F',NULL,'system:class:add',1,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (31,29,'班级修改','F',NULL,'system:class:update',2,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (32,29,'班级删除','F',NULL,'system:class:delete',3,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (33,1,'学生管理','C','/system/student','system:student:list',9,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (34,33,'学生新增','F',NULL,'system:student:add',1,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (35,33,'学生修改','F',NULL,'system:student:update',2,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (36,33,'学生删除','F',NULL,'system:student:delete',3,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (37,0,'请假管理','C','/leave','leave:apply',2,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (38,37,'请假审批','F',NULL,'leave:approve',1,0,'2026-09-06 20:54:11');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (39,0,'违纪管理','C','/disc','disc:case:list',3,0,'2026-09-06 22:05:29');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (40,39,'事件登记','F',NULL,'disc:case:add',1,0,'2026-09-06 22:05:29');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (41,39,'处分决定','F',NULL,'disc:decision:add',2,0,'2026-09-06 22:05:29');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (42,39,'申诉提交','F',NULL,'disc:appeal:add',3,0,'2026-09-06 22:16:59');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (43,39,'解除审批','F',NULL,'disc:remove:approve',4,0,'2026-09-06 22:16:59');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (44,39,'解除申请','F',NULL,'disc:remove:add',5,0,'2026-09-06 22:16:59');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (45,39,'申诉处理','F',NULL,'disc:appeal:handle',6,0,'2026-09-06 22:41:24');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (46,0,'奖助学金管理','C','/aid','aid:fund:list',4,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (47,46,'项目新增','F',NULL,'aid:fund:add',1,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (48,46,'项目编辑','F',NULL,'aid:fund:update',2,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (49,46,'项目删除','F',NULL,'aid:fund:delete',3,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (50,46,'项目操作','F',NULL,'aid:fund:operate',4,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (51,46,'认定申请','F',NULL,'aid:difficulty:apply',5,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (52,46,'认定列表','F',NULL,'aid:difficulty:list',6,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (53,46,'资助申请','F',NULL,'aid:apply:apply',7,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (54,46,'申请列表','F',NULL,'aid:apply:list',8,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (55,46,'奖助学金审核','F',NULL,'aid:review:add',9,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (56,0,'党员管理','C','/party','party:profile:list',5,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (57,56,'档案管理','F',NULL,'party:profile:add',1,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (58,56,'流程推进','F',NULL,'party:process:advance',2,0,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (59,0,'综合素质测评','C','/assess','assess:scheme:list',6,0,'2026-09-08 08:33:46');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (60,59,'方案管理','F',NULL,'assess:scheme:manage',1,0,'2026-09-08 08:33:46');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (61,59,'指标维护','F',NULL,'assess:indicator:manage',2,0,'2026-09-08 08:33:46');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (62,59,'打分录入','F',NULL,'assess:record:add',3,0,'2026-09-08 08:33:46');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (63,59,'结果查询','F',NULL,'assess:result:list',4,0,'2026-09-08 08:33:46');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (64,59,'结果发布','F',NULL,'assess:result:publish',5,0,'2026-09-08 08:33:46');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (71,0,'危机处理','C','/crisis','crisis:incident:list',8,0,'2026-09-08 22:17:26');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (72,71,'事件上报','F',NULL,'crisis:incident:add',1,0,'2026-09-08 22:17:26');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (73,71,'处置记录','F',NULL,'crisis:action:add',2,0,'2026-09-08 22:17:26');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (74,71,'处置流转','F',NULL,'crisis:incident:handle',3,0,'2026-09-08 22:17:26');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (75,71,'总结复盘','F',NULL,'crisis:summary:add',4,0,'2026-09-08 22:17:26');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (76,71,'统计分析','F',NULL,'crisis:incident:stats',5,0,'2026-09-08 22:17:26');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (77,3,'角色修改','F',NULL,'system:role:update',3,0,'2026-09-08 22:40:26');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (78,3,'分配菜单','F',NULL,'system:role:assign',4,0,'2026-09-08 22:40:26');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (79,2,'分配角色','F',NULL,'system:user:assign',3,0,'2026-09-08 22:40:26');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (80,56,'编辑档案','F',NULL,'party:profile:update',3,0,'2026-09-09 00:43:56');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (81,56,'删除档案','F',NULL,'party:profile:delete',4,0,'2026-09-09 00:43:56');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (82,0,'活动管理','C','/activity','activity:list',6,0,'2026-09-10 21:23:06');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (83,82,'活动维护','F',NULL,'activity:manage',1,0,'2026-09-10 21:23:06');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (84,82,'报名名单','F',NULL,'activity:signup:list',2,0,'2026-09-10 21:23:06');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (85,0,'我的活动','C','/my-activity','activity:signup',7,0,'2026-09-10 21:23:06');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (86,0,'社团学生会管理','C','/org','org:list',8,0,'2026-09-11 00:14:55');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (87,86,'组织维护','F',NULL,'org:manage',1,0,'2026-09-11 00:14:55');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (88,86,'成员名单','F',NULL,'org:member:list',2,0,'2026-09-11 00:14:55');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (89,86,'成员维护','F',NULL,'org:member:manage',3,0,'2026-09-11 00:14:55');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (90,0,'我的组织','C','/my-org','org:my',9,0,'2026-09-11 00:14:55');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (91,86,'组织申请','F',NULL,'org:apply',4,0,'2026-09-11 00:14:55');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (92,86,'组织审批','F',NULL,'org:approve',5,0,'2026-09-11 00:14:55');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (93,0,'重点关注','C','/keyed','keyed:case:list',10,0,'2026-09-11 11:48:10');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (94,93,'建档','F',NULL,'keyed:case:add',1,0,'2026-09-11 11:48:10');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (95,93,'编辑','F',NULL,'keyed:case:update',2,0,'2026-09-11 11:48:10');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (96,93,'解除','F',NULL,'keyed:case:resolve',3,0,'2026-09-11 11:48:10');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (97,93,'跟踪记录','F',NULL,'keyed:record:add',4,0,'2026-09-11 11:48:10');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (98,93,'删除','F',NULL,'keyed:case:delete',5,0,'2026-09-11 11:48:10');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (99,0,'征兵入伍','C','/enlist','enlist:apply',11,0,'2026-09-11 15:41:38');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (100,0,'征兵管理','C','/enlist-admin','enlist:record:list',12,0,'2026-09-11 15:41:38');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (101,100,'初审','F',NULL,'enlist:record:confirm',1,0,'2026-09-11 15:41:38');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (102,100,'终审/驳回','F',NULL,'enlist:record:audit',2,0,'2026-09-11 15:41:38');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (103,100,'标记入伍','F',NULL,'enlist:record:complete',3,0,'2026-09-11 15:41:38');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (144,100,'征兵导入','F',NULL,'enlist:record:import',4,0,'2026-10-27 10:00:00');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (145,100,'征兵导出','F',NULL,'enlist:record:export',5,0,'2026-10-27 10:00:00');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (146,100,'信息维护','F',NULL,'enlist:record:edit',6,0,'2026-10-27 10:00:00');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (104,0,'媒体宣传','C','/media','media:article:list',13,0,'2026-09-11 15:41:39');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (106,104,'登记作品','F',NULL,'media:article:add',1,0,'2026-09-11 15:41:39');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (107,104,'编辑作品','F',NULL,'media:article:edit',2,0,'2026-09-11 15:41:39');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (108,104,'删除作品','F',NULL,'media:article:delete',3,0,'2026-09-11 15:41:39');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (109,0,'就业升学填报','C','/employment','employment:fill',15,0,'2026-09-11 15:41:39');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (110,0,'就业升学管理','C','/employment-admin','employment:list',16,0,'2026-09-11 15:41:39');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (111,110,'确认','F',NULL,'employment:confirm',1,0,'2026-09-11 15:41:39');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (194,110,'信息维护','F',NULL,'employment:edit',2,0,'2026-10-29 09:00:00');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (195,110,'就业导入','F',NULL,'employment:import',3,0,'2026-10-29 09:00:00');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (196,110,'就业导出','F',NULL,'employment:export',4,0,'2026-10-29 09:00:00');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (112,104,'平台查看','F',NULL,'media:platform:list',4,0,'2026-09-14 18:06:49');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (113,0,'公告通知','C','/notice','notice:list',17,0,'2026-09-11 21:41:30');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (114,113,'公告管理','F',NULL,'notice:manage',1,0,'2026-09-11 21:41:30');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (115,104,'平台删除','F',NULL,'media:platform:delete',7,0,'2026-09-14 18:06:49');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (116,104,'平台新增','F',NULL,'media:platform:add',5,0,'2026-09-14 18:29:23');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (117,104,'平台编辑','F',NULL,'media:platform:edit',6,0,'2026-09-14 18:29:23');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (119,0,'我的入党','C','/my-party','party:my:develop',6,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (121,56,'材料上传','F',NULL,'party:material:add',10,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (122,56,'材料编辑','F',NULL,'party:material:edit',11,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (123,56,'材料删除','F',NULL,'party:material:delete',12,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (124,56,'材料审核','F',NULL,'party:material:audit',13,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (125,119,'提交阶段审核','F',NULL,'party:process:apply',1,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (126,119,'递交入党申请书','F',NULL,'party:apply:submit',2,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (127,1,'教师管理','C','/teacher','system:teacher:list',10,0,'2026-09-18 10:01:53');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (128,127,'教师新增','F',NULL,'system:teacher:add',1,0,'2026-09-18 10:01:53');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (129,127,'教师编辑','F',NULL,'system:teacher:update',2,0,'2026-09-18 10:01:53');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (130,127,'教师删除','F',NULL,'system:teacher:delete',3,0,'2026-09-18 10:01:53');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (131,127,'教师导入','F',NULL,'system:teacher:import',4,0,'2026-09-18 10:01:53');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (132,127,'教师导出','F',NULL,'system:teacher:export',5,0,'2026-09-18 10:01:53');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (133,1,'公寓管理','C','/apartment','apartment:list',11,0,'2026-09-18 10:48:33');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (134,133,'公寓维护','F',NULL,'apartment:manage',1,0,'2026-09-18 10:48:33');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (135,133,'入住办理','F',NULL,'apartment:assign',2,0,'2026-09-18 10:48:33');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (136,1,'活动PU档位','C','/pu-role','activity:pu:role',20,0,'2026-09-24 13:20:44');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (137,1,'评奖评优','C','/award','award:item:list',21,0,'2026-10-25 22:54:33');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (143,137,'奖项配置','F',NULL,'award:item:manage',1,0,'2026-10-25 22:54:33');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (139,137,'一级审核','F',NULL,'award:review:level1',2,0,'2026-10-25 22:54:33');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (140,137,'二级审核','F',NULL,'award:review:level2',3,0,'2026-10-25 22:54:33');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (141,1,'我的评奖','C','/my-award','award:my:list',22,0,'2026-10-25 22:54:33');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (142,141,'报名','F',NULL,'award:apply:add',1,0,'2026-10-25 22:54:33');
INSERT  IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (197,59,'PU识别审核','F',NULL,'assess:pu:review',7,0,'2026-11-14 10:00:00');

INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1,1,1);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (3,1,2);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (4,1,3);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (12,1,4);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (13,1,5);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (15,1,6);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (16,1,7);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (14,1,11);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (5,1,12);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (17,1,13);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (18,1,14);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (19,1,15);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (6,1,16);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (20,1,17);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (21,1,18);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (22,1,19);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (7,1,20);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (8,1,21);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (23,1,22);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (24,1,23);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (25,1,24);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (9,1,25);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (26,1,26);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (27,1,27);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (28,1,28);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (10,1,29);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (29,1,30);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (30,1,31);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (31,1,32);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (292,1,33);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (293,1,34);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (294,1,35);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (295,1,36);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (287,1,37);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (296,1,38);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (288,1,39);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (297,1,40);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (298,1,41);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (299,1,42);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (300,1,43);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (301,1,44);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (302,1,45);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (289,1,46);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (303,1,47);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (304,1,48);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (305,1,49);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (306,1,50);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (307,1,51);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (308,1,52);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (309,1,53);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (310,1,54);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (311,1,55);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (290,1,56);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (312,1,57);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (313,1,58);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (291,1,59);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (314,1,60);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (315,1,61);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (316,1,62);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (317,1,63);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (318,1,64);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (423,1,71);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (424,1,72);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (425,1,73);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (426,1,74);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (427,1,75);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (428,1,76);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (435,1,77);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (436,1,78);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (437,1,79);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (488,1,80);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (489,1,81);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (599,1,82);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (600,1,83);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (601,1,84);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (602,1,85);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (636,1,86);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (640,1,87);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (646,1,88);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (650,1,89);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (654,1,90);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (658,1,91);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (660,1,92);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (727,1,93);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (730,1,94);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (734,1,95);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (738,1,96);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (742,1,97);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (744,1,98);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (846,1,99);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (850,1,100);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (853,1,101);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (857,1,102);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (860,1,103);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1500,1,144);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1501,1,145);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1502,1,146);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1013,1,104);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1017,1,106);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1020,1,107);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1023,1,108);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (908,1,109);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (912,1,110);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (914,1,111);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1600,1,194);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1601,1,195);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1602,1,196);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1027,1,112);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (991,1,113);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (992,1,114);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1030,1,115);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1033,1,116);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1036,1,117);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1319,1,119);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1328,1,121);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1334,1,122);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1340,1,123);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1344,1,124);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1347,1,125);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1350,1,126);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1379,1,127);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1382,1,128);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1386,1,129);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1389,1,130);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1392,1,131);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1395,1,132);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1410,1,133);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1413,1,134);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1417,1,135);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1424,1,136);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1454,1,137);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1459,1,143);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1462,1,139);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1465,1,140);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (64,2,33);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (531,2,34);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (532,2,35);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (533,2,36);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (66,2,38);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (78,2,39);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (453,2,40);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (83,2,41);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (94,2,43);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (102,2,45);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (136,2,46);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (454,2,47);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (456,2,48);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (458,2,49);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (459,2,50);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (467,2,51);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (145,2,52);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (150,2,54);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (153,2,55);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (167,2,56);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (170,2,57);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (173,2,58);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (255,2,59);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (265,2,63);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (267,2,64);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (408,2,71);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (413,2,73);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (416,2,74);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (419,2,75);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (421,2,76);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (481,2,80);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (484,2,81);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (598,2,82);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (635,2,86);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (639,2,87);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (645,2,88);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (649,2,89);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (659,2,92);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (724,2,93);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (731,2,95);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (735,2,96);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (739,2,97);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (849,2,100);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (856,2,102);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (859,2,103);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1503,2,144);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1504,2,145);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1505,2,146);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1010,2,104);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1014,2,106);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1018,2,107);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1021,2,108);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (911,2,110);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1606,2,196);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1024,2,112);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1046,2,113);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1048,2,114);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1028,2,115);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1031,2,116);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1034,2,117);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1327,2,121);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1333,2,122);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1339,2,123);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1343,2,124);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1376,2,127);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1380,2,128);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1383,2,129);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1387,2,130);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1390,2,131);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1393,2,132);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1407,2,133);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1411,2,134);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1414,2,135);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1451,2,137);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1474,2,143);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (67,3,33);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (68,3,34);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (69,3,35);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (534,3,36);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (70,3,38);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (79,3,39);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (81,3,40);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (137,3,46);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (455,3,47);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (457,3,48);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (466,3,51);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (146,3,52);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (151,3,54);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (154,3,55);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (168,3,56);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (171,3,57);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (254,3,59);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (261,3,62);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (264,3,63);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (410,3,71);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (412,3,72);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (415,3,73);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (418,3,74);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (483,3,80);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (486,3,81);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (596,3,82);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (634,3,86);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (644,3,88);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (726,3,93);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (729,3,94);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (733,3,95);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (737,3,96);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (741,3,97);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (848,3,100);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (852,3,101);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (855,3,102);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1506,3,144);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1507,3,145);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1508,3,146);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1012,3,104);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1016,3,106);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (910,3,110);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (913,3,111);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1603,3,194);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1604,3,195);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1605,3,196);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1026,3,112);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1045,3,113);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1326,3,121);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1332,3,122);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1338,3,123);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1342,3,124);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1378,3,127);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1385,3,129);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1409,3,133);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1416,3,135);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1453,3,137);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1461,3,139);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (497,4,33);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (504,4,37);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (505,4,39);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (506,4,42);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (507,4,44);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (508,4,46);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (509,4,51);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (510,4,52);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (511,4,53);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (512,4,54);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (253,4,59);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (260,4,62);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (514,4,63);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (589,4,82);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (590,4,83);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (591,4,84);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (592,4,85);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (633,4,86);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (638,4,87);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (643,4,88);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (648,4,89);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (653,4,90);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (657,4,91);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (845,4,99);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (907,4,109);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1044,4,113);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1318,4,119);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1325,4,121);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1331,4,122);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1337,4,123);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1346,4,125);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1349,4,126);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1467,4,141);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1469,4,142);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (240,5,33);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (74,5,37);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (77,5,39);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (92,5,42);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (96,5,44);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (135,5,46);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (143,5,51);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (248,5,52);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (148,5,53);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (249,5,54);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (252,5,59);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (259,5,62);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (263,5,63);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (586,5,82);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (587,5,85);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (632,5,86);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (652,5,90);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (656,5,91);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (844,5,99);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (906,5,109);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1043,5,113);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1317,5,119);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1324,5,121);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1330,5,122);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1336,5,123);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1345,5,125);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1348,5,126);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1468,5,141);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1470,5,142);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (105,11,33);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (106,11,34);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (107,11,35);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (108,11,36);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (109,11,37);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (110,11,38);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (111,11,39);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (112,11,40);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (113,11,41);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (114,11,42);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (115,11,43);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (116,11,44);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (117,11,45);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (181,11,46);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (182,11,47);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (183,11,48);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (184,11,49);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (185,11,50);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (186,11,51);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (187,11,52);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (188,11,53);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (189,11,54);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (190,11,55);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (191,11,56);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (192,11,57);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (193,11,58);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (251,11,59);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (256,11,60);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (257,11,61);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (258,11,62);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (262,11,63);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (266,11,64);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (409,11,71);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (411,11,72);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (414,11,73);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (417,11,74);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (420,11,75);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (422,11,76);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (482,11,80);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (485,11,81);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (597,11,82);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (631,11,86);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (661,11,87);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (642,11,88);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (662,11,89);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (663,11,92);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (725,11,93);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (728,11,94);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (732,11,95);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (736,11,96);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (740,11,97);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (743,11,98);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (847,11,100);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (851,11,101);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (854,11,102);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (858,11,103);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1509,11,144);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1510,11,145);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1511,11,146);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1011,11,104);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1015,11,106);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1019,11,107);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1022,11,108);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (909,11,110);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1607,11,196);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1025,11,112);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1042,11,113);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1047,11,114);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1029,11,115);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1032,11,116);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1035,11,117);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1323,11,121);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1329,11,122);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1335,11,123);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1341,11,124);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1377,11,127);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1381,11,128);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1384,11,129);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1388,11,130);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1391,11,131);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1394,11,132);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1408,11,133);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1412,11,134);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1415,11,135);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1452,11,137);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1458,11,143);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1464,11,140);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1438,169,82);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1439,169,83);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1440,169,84);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1441,169,85);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1442,169,86);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1443,169,87);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1444,169,88);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1445,169,89);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1446,169,90);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1447,169,91);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1449,169,113);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1450,169,114);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1448,169,136);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1608,1,197);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1609,11,197);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1610,2,197);
INSERT  IGNORE INTO `sys_role_menu` (`id`, `role_id`, `menu_id`) VALUES (1611,3,197);

INSERT  IGNORE INTO `sys_user` (`id`, `username`, `password`, `real_name`, `user_type`, `user_no`, `phone`, `email`, `status`, `deleted`, `college_id`, `create_time`, `avatar_url`, `gender`, `birth_date`, `id_card`, `department`, `job_title`, `hire_date`, `education`, `specialty`, `office_location`, `address`, `emergency_contact`, `emergency_phone`) VALUES (1,'admin','$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu','系统管理员',1,'T0001',NULL,NULL,0,0,NULL,'2026-09-06 20:54:10',NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL);

INSERT  IGNORE INTO `sys_user_role` (`id`, `user_id`, `role_id`) VALUES (1,1,1);

INSERT  IGNORE INTO `sys_dict_type` (`id`, `dict_code`, `dict_name`, `status`, `remark`, `create_time`) VALUES (1,'gender','性别',0,'通用性别字典','2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_dict_type` (`id`, `dict_code`, `dict_name`, `status`, `remark`, `create_time`) VALUES (2,'user_status','用户状态',0,'0正常 1停用','2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_dict_type` (`id`, `dict_code`, `dict_name`, `status`, `remark`, `create_time`) VALUES (3,'leave_type','请假类型',0,'学生请假业务','2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_dict_type` (`id`, `dict_code`, `dict_name`, `status`, `remark`, `create_time`) VALUES (10,'fund_type','奖助学金类型',0,'奖助学金管理模块','2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_dict_type` (`id`, `dict_code`, `dict_name`, `status`, `remark`, `create_time`) VALUES (11,'difficulty_level','困难等级',0,'困难认定结果等级','2026-09-07 22:17:15');

INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (1,'gender','男','1',2,0,NULL,'2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (2,'gender','女','2',3,0,NULL,'2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (3,'user_status','正常','0',1,0,NULL,'2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (4,'user_status','停用','1',2,0,NULL,'2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (5,'leave_type','病假','sick',1,0,NULL,'2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (6,'leave_type','事假','personal',2,0,NULL,'2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (7,'leave_type','公假','official',3,0,NULL,'2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (14,'fund_type','助学金（一档）','grant_first',1,0,NULL,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (15,'fund_type','助学金（二档）','grant_second',2,0,NULL,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (16,'fund_type','励志奖学金','inspire',3,0,NULL,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (17,'fund_type','省政府奖学金','provincial',4,0,NULL,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (18,'fund_type','国家奖学金','national',5,0,NULL,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (103,'fund_type','校奖学金','school',6,0,NULL,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (104,'fund_type','自强奖学金','self_reliance',7,0,NULL,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (105,'fund_type','退伍助学金','veteran',8,0,NULL,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (19,'difficulty_level','特别困难','special',1,0,NULL,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (20,'difficulty_level','比较困难','comparative',2,0,NULL,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (21,'difficulty_level','一般困难','general',3,0,NULL,'2026-09-07 22:17:15');
INSERT  IGNORE INTO `sys_dict_data` (`id`, `dict_code`, `dict_label`, `dict_value`, `sort`, `status`, `remark`, `create_time`) VALUES (102,'gender','未知','0',1,0,NULL,'2026-09-10 13:16:29');

INSERT  IGNORE INTO `sys_config` (`id`, `config_key`, `config_value`, `remark`, `create_time`) VALUES (1,'system.name','学工管理系统','系统名称（登录页/顶栏展示）','2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_config` (`id`, `config_key`, `config_value`, `remark`, `create_time`) VALUES (2,'system.pageSize','10','前端分页默认条数','2026-09-06 20:54:10');
INSERT  IGNORE INTO `sys_config` (`id`, `config_key`, `config_value`, `remark`, `create_time`) VALUES (130,'student.profile.edit.enabled','false','是否允许学生提交个人信息变更申请','2026-09-19 16:57:28');
INSERT  IGNORE INTO `sys_config` (`id`, `config_key`, `config_value`, `remark`, `create_time`) VALUES (133,'leave.approval.level1.roles','counselor','请假一级审批角色（逗号分隔角色编码，如 counselor,dean）','2026-09-20 15:26:42');
INSERT  IGNORE INTO `sys_config` (`id`, `config_key`, `config_value`, `remark`, `create_time`) VALUES (134,'leave.approval.level2.roles','secretary','请假二级审批角色（请假天数超过阈值时进入）','2026-09-20 15:26:42');

INSERT  IGNORE INTO `act_pu_role` (`id`, `role_code`, `role_name`, `default_pu`, `sort`, `status`, `remark`, `create_time`) VALUES (1,'audience','观众',0.5,1,0,'到场观赛/旁听','2026-09-24 13:20:10');
INSERT  IGNORE INTO `act_pu_role` (`id`, `role_code`, `role_name`, `default_pu`, `sort`, `status`, `remark`, `create_time`) VALUES (2,'player','参赛者',1.0,2,0,'上场参赛/登台演出','2026-09-24 13:20:10');
INSERT  IGNORE INTO `act_pu_role` (`id`, `role_code`, `role_name`, `default_pu`, `sort`, `status`, `remark`, `create_time`) VALUES (3,'volunteer','志愿者',1.0,3,0,'现场服务与保障','2026-09-24 13:20:10');
INSERT  IGNORE INTO `act_pu_role` (`id`, `role_code`, `role_name`, `default_pu`, `sort`, `status`, `remark`, `create_time`) VALUES (4,'organizer','组织者',2.0,4,0,'策划与执行（含社团干事）','2026-09-24 13:20:10');

INSERT  IGNORE INTO `assess_pu_category_mapping` (`id`, `mapping_version`, `pu_category`, `dimension_code`, `status`, `effective_from`, `remark`, `create_time`) VALUES (1,'V2',1,'TALENT',0,'2025-09-01','文体艺术','2026-10-26 09:04:06');
INSERT  IGNORE INTO `assess_pu_category_mapping` (`id`, `mapping_version`, `pu_category`, `dimension_code`, `status`, `effective_from`, `remark`, `create_time`) VALUES (2,'V2',2,'SUNNY',0,'2025-09-01','学术创新','2026-10-26 09:04:06');
INSERT  IGNORE INTO `assess_pu_category_mapping` (`id`, `mapping_version`, `pu_category`, `dimension_code`, `status`, `effective_from`, `remark`, `create_time`) VALUES (3,'V2',3,'CAREER',0,'2025-09-01','实习创业','2026-10-26 09:04:06');
INSERT  IGNORE INTO `assess_pu_category_mapping` (`id`, `mapping_version`, `pu_category`, `dimension_code`, `status`, `effective_from`, `remark`, `create_time`) VALUES (4,'V2',4,'IDEAL',0,'2025-09-01','道德修养','2026-10-26 09:04:06');
INSERT  IGNORE INTO `assess_pu_category_mapping` (`id`, `mapping_version`, `pu_category`, `dimension_code`, `status`, `effective_from`, `remark`, `create_time`) VALUES (5,'V2',5,'CAREER',0,'2025-09-01','技能培训','2026-10-26 09:04:06');
INSERT  IGNORE INTO `assess_pu_category_mapping` (`id`, `mapping_version`, `pu_category`, `dimension_code`, `status`, `effective_from`, `remark`, `create_time`) VALUES (6,'V2',6,'SUNNY',0,'2025-09-01','身心发展','2026-10-26 09:04:06');
INSERT  IGNORE INTO `assess_pu_category_mapping` (`id`, `mapping_version`, `pu_category`, `dimension_code`, `status`, `effective_from`, `remark`, `create_time`) VALUES (7,'V2',7,'TALENT',0,'2025-09-01','社会工作','2026-10-26 09:04:06');
INSERT  IGNORE INTO `assess_pu_category_mapping` (`id`, `mapping_version`, `pu_category`, `dimension_code`, `status`, `effective_from`, `remark`, `create_time`) VALUES (8,'V2',8,'IDEAL',0,'2025-09-01','志愿服务','2026-10-26 09:04:06');
INSERT  IGNORE INTO `assess_pu_category_mapping` (`id`, `mapping_version`, `pu_category`, `dimension_code`, `status`, `effective_from`, `remark`, `create_time`) VALUES (9,'V2',9,NULL,0,'2025-09-01','其它：不映射，进入审计','2026-10-26 09:04:06');

INSERT  IGNORE INTO `leave_flow_level` (`id`, `level_no`, `role_codes`, `max_days`, `remark`, `create_time`) VALUES (6,1,'counselor',3.0,NULL,'2026-10-21 21:24:40');
INSERT  IGNORE INTO `leave_flow_level` (`id`, `level_no`, `role_codes`, `max_days`, `remark`, `create_time`) VALUES (7,2,'secretary',NULL,NULL,'2026-10-21 21:24:40');

INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (101,1,'入党申请书',1,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (102,1,'谈话',2,1,'递交入党申请书后一个月内完成谈话',0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (103,1,'入党申请人公示',3,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (111,2,'双推会（党员推荐+群众推优）',2,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (112,2,'群众推优报告单',3,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (113,2,'拟吸收入党积极分子公示',4,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (114,2,'支委会研究确定入党积极分子',5,1,'支委会召开时间即确定积极分子时间',0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (115,2,'积极分子备案报告',6,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (116,2,'积极分子备案批复',7,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (117,2,'指定培养联系人',8,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (118,2,'入党积极分子的培养考察',9,1,'含参加基层党校培训等；培养考察满1年后方可确定发展对象',0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (120,3,'发展对象座谈会',1,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (121,3,'支委会讨论确定发展对象',2,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (122,3,'发展对象备案',3,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (123,3,'发展对象党委批复',4,1,'批复时间即确定发展对象时间',0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (124,3,'确定入党介绍人',5,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (125,3,'写自传',6,1,'确定发展对象之后、政审之前',0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (126,3,'函调政审',7,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (127,3,'发展对象公示',8,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (128,3,'政审综合报告',9,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (129,3,'集中培训',10,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (130,4,'支委会审查',1,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (131,4,'拟吸收预备党员的公示',2,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (132,4,'公示结果报告单',3,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (133,4,'预备预审请示',4,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (134,4,'预备预审意见',5,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (135,4,'写入党志愿书',6,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (136,4,'吸收预备党员支部党员大会',7,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (137,4,'宣誓',8,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (140,5,'预备期',1,0,'预备期一年，期满方可申请转正',0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (141,5,'延长预备期',2,0,'可选：发生延长情况时上传决议材料',0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (142,5,'继续教育考察',3,0,'可选：有继续考察安排时上传',0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (143,5,'转正申请书',4,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (144,5,'政审考察期内预备党员的情况',5,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (145,5,'支委会提前讨论党员转正情况',6,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (146,5,'转正公示',7,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (147,5,'预备党员转正支部党员大会',8,1,NULL,0,'2026-09-17 15:01:27');
INSERT  IGNORE INTO `party_dev_step` (`id`, `stage`, `step_name`, `sort_order`, `required`, `time_hint`, `deleted`, `create_time`) VALUES (148,5,'党委审批',9,1,'批复日期即转正为正式党员日期',0,'2026-09-17 15:01:27');


INSERT  IGNORE INTO `media_platform` (`id`, `name`, `sort_order`, `status`, `deleted`, `create_time`, `update_time`) VALUES (1,'外媒',1,1,0,'2026-09-14 18:06:49','2026-09-14 18:06:49');
INSERT  IGNORE INTO `media_platform` (`id`, `name`, `sort_order`, `status`, `deleted`, `create_time`, `update_time`) VALUES (2,'学校网站',2,1,0,'2026-09-14 18:06:49','2026-09-14 18:06:49');
INSERT  IGNORE INTO `media_platform` (`id`, `name`, `sort_order`, `status`, `deleted`, `create_time`, `update_time`) VALUES (3,'微信原创',3,1,0,'2026-09-14 18:06:49','2026-09-14 18:06:49');
INSERT  IGNORE INTO `media_platform` (`id`, `name`, `sort_order`, `status`, `deleted`, `create_time`, `update_time`) VALUES (4,'抖音、视频号',4,1,0,'2026-09-14 18:06:49','2026-09-14 18:06:49');
INSERT  IGNORE INTO `media_platform` (`id`, `name`, `sort_order`, `status`, `deleted`, `create_time`, `update_time`) VALUES (5,'云尚信息原创推文',5,1,0,'2026-09-14 18:06:49','2026-09-14 18:06:49');
INSERT  IGNORE INTO `media_platform` (`id`, `name`, `sort_order`, `status`, `deleted`, `create_time`, `update_time`) VALUES (19,'验收临时平台1136670708改',98,1,1,'2026-09-14 18:29:37','2026-09-14 18:29:37');
-- =============================================================================
-- AI 智能辅助（模型配置 / 知识库 / 分块向量）
-- =============================================================================
CREATE TABLE IF NOT EXISTS `ai_provider` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `provider_code` varchar(50) NOT NULL COMMENT '调用标识（业务唯一，如 deepseek / qwen）',
  `provider_kind` varchar(20) NOT NULL DEFAULT 'CHAT' COMMENT '用途：CHAT 聊天模型 / EMBEDDING 向量模型',
  `provider_name` varchar(50) NOT NULL COMMENT '显示名称',
  `api_type` varchar(20) NOT NULL DEFAULT 'CHAT_COMPLETIONS' COMMENT '协议类型：CHAT_COMPLETIONS/RESPONSES/DASHSCOPE',
  `base_url` varchar(200) NOT NULL COMMENT '对话接口基址',
  `api_key` varchar(500) DEFAULT NULL COMMENT '对话 API Key（接口永不回传明文）',
  `chat_model` varchar(100) DEFAULT NULL COMMENT '对话模型名（如 deepseek-v4-flash）',
  `vision_model` varchar(100) DEFAULT NULL COMMENT '视觉识别模型名（如 deepseek-flash；留空则不支持截图识别）',
  `embedding_base_url` varchar(200) DEFAULT NULL COMMENT '向量接口基址',
  `embedding_api_key` varchar(500) DEFAULT NULL COMMENT '向量 API Key',
  `embedding_model` varchar(100) DEFAULT NULL COMMENT '向量模型名（如 text-embedding-v4）',
  `embedding_dim` int NOT NULL DEFAULT 1024 COMMENT '向量维度',
  `default_thinking` varchar(10) NOT NULL DEFAULT 'high' COMMENT '默认思考强度：none/low/high/max',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '启用：0停用 1启用',
  `is_default` tinyint NOT NULL DEFAULT 0 COMMENT '默认调用：0否 1是',
  `sort` int NOT NULL DEFAULT 0 COMMENT '显示排序',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `uk_provider_code_active` varchar(50) GENERATED ALWAYS AS (IF(`deleted` = 0, `provider_code`, NULL)) VIRTUAL COMMENT '活跃调用标识唯一键（软删不占位）',
  UNIQUE KEY `uk_provider_code_active` (`uk_provider_code_active`),
  PRIMARY KEY (`id`),
  KEY `idx_enabled` (`enabled`,`is_default`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI 模型调用配置表';

CREATE TABLE IF NOT EXISTS `ai_knowledge_doc` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `doc_name` varchar(200) NOT NULL COMMENT '文档显示名称',
  `file_name` varchar(200) NOT NULL COMMENT '原始文件名',
  `file_ext` varchar(20) NOT NULL COMMENT '扩展名（小写，不含点）',
  `file_size` bigint NOT NULL DEFAULT 0 COMMENT '文件字节数',
  `content_hash` char(64) DEFAULT NULL COMMENT 'SHA-256（重复上传检测）',
  `chunk_count` int NOT NULL DEFAULT 0 COMMENT '分块数',
  `char_count` int NOT NULL DEFAULT 0 COMMENT '正文字符数',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0待处理 1解析中 2已入库 3失败',
  `error_msg` varchar(500) DEFAULT NULL COMMENT '失败原因（status=3）',
  `uploader_id` bigint NOT NULL COMMENT '上传人（sys_user.id）',
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_status` (`status`),
  KEY `idx_hash` (`content_hash`),
  KEY `idx_uploader` (`uploader_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI 知识库文档表';

CREATE TABLE IF NOT EXISTS `ai_knowledge_chunk` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `doc_id` bigint NOT NULL COMMENT '所属文档（→ai_knowledge_doc.id）',
  `chunk_index` int NOT NULL COMMENT '块序号（从 0 开始）',
  `content` text NOT NULL COMMENT '分块原文',
  `char_count` int NOT NULL DEFAULT 0 COMMENT '本块字符数',
  `vector_id` varchar(120) DEFAULT NULL COMMENT 'Redis Vector Set 元素名（chunk:{id}）',
  `embedding` varbinary(16384) DEFAULT NULL COMMENT 'float32 向量（本地余弦兜底）',
  `embedding_status` tinyint NOT NULL DEFAULT 0 COMMENT '向量化状态：0未向量化 1已向量化 2失败',
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_doc` (`doc_id`,`chunk_index`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI 知识库分块表';

INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (197,1,'模型管理','C','/system/ai-model','ai:model:list',11,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (198,197,'模型新增','F',NULL,'ai:model:add',1,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (199,197,'模型修改','F',NULL,'ai:model:update',2,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (200,197,'模型删除','F',NULL,'ai:model:delete',3,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (201,1,'知识库管理','C','/system/ai-knowledge','ai:knowledge:list',12,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (202,201,'知识库上传','F',NULL,'ai:knowledge:upload',1,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (203,201,'知识库删除','F',NULL,'ai:knowledge:delete',2,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (204,201,'知识库检索','F',NULL,'ai:knowledge:search',3,0,'2026-11-01 10:00:00');

INSERT IGNORE INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1,197),(1,198),(1,199),(1,200),(1,201),(1,202),(1,203),(1,204);

INSERT IGNORE INTO `ai_provider` (`id`, `provider_code`, `provider_name`, `provider_kind`, `api_type`, `base_url`, `chat_model`,
    `embedding_base_url`, `embedding_model`, `embedding_dim`, `default_thinking`, `enabled`, `is_default`, `sort`, `remark`, `deleted`, `create_time`)
VALUES (1,'deepseek-v4-flash','DeepSeek V4 Flash','CHAT','CHAT_COMPLETIONS','https://api.deepseek.com','deepseek-v4-flash',
    NULL,NULL,1024,'high',1,1,1,'默认对话模型：DeepSeek 官方 OpenAI 兼容接口',0,'2026-11-01 10:00:00');

INSERT IGNORE INTO `ai_provider` (`id`, `provider_code`, `provider_name`, `provider_kind`, `api_type`, `base_url`, `chat_model`,
    `embedding_base_url`, `embedding_model`, `embedding_dim`, `default_thinking`, `enabled`, `is_default`, `sort`, `remark`, `deleted`, `create_time`)
VALUES (2,'aliyun-embedding','阿里百炼向量','EMBEDDING','EMBEDDING','https://dashscope.aliyuncs.com/compatible-mode/v1',NULL,
    'https://dashscope.aliyuncs.com/compatible-mode/v1','text-embedding-v4',1024,'none',1,1,10,
    '知识库向量模型：text-embedding-v4（1024 维），API Key 请在模型管理中填写',0,'2026-11-01 10:00:00');

-- 学生归档权限（仅 admin 默认授权；扩展角色时补 sys_role_menu）
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`)
VALUES (205, 33, '归档数据', 'F', NULL, 'system:student:archive:list', 4, 0, '2026-11-03 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`)
VALUES (206, 33, '执行归档', 'F', NULL, 'system:student:archive:manage', 5, 0, '2026-11-03 10:00:00');
INSERT IGNORE INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT r.id, m.id FROM `sys_role` r, `sys_menu` m
WHERE r.deleted = 0 AND r.role_code = 'admin' AND m.id IN (205, 206);

-- 晚归登记：功能权限跟随「公寓管理」的可见角色（默认 admin / 书记 / 辅导员 / 院长）
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`)
VALUES (207, 133, '晚归登记', 'F', NULL, 'apartment:late:list', 3, 0, '2026-11-12 10:00:00');
INSERT IGNORE INTO `sys_role_menu` (`role_id`, `menu_id`)
SELECT rm.role_id, 207 FROM `sys_role_menu` rm WHERE rm.menu_id = 133;

SET FOREIGN_KEY_CHECKS = 1;

-- =============================================================================
-- 自检
-- =============================================================================
SELECT '表数量' AS 指标, COUNT(*) AS 值 FROM information_schema.tables WHERE table_schema = DATABASE()
UNION ALL SELECT '菜单数', COUNT(*) FROM sys_menu
UNION ALL SELECT '角色数', COUNT(*) FROM sys_role WHERE deleted = 0
UNION ALL SELECT '管理员账号', COUNT(*) FROM sys_user WHERE username = 'admin' AND deleted = 0;
