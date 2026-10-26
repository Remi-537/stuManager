-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: localhost    Database: stuwork_manager_test
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Current Database: `stuwork_manager_test`
--

CREATE DATABASE /*!32312 IF NOT EXISTS*/ `stuwork_manager_test` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE `stuwork_manager_test`;

--
-- Table structure for table `act_activity`
--

DROP TABLE IF EXISTS `act_activity`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `act_activity` (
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
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `college_id` bigint NOT NULL DEFAULT '1' COMMENT '主办学院（第 43 课：活动院级化，取发布者学院；学生只见本院）',
  `org_unit_id` bigint DEFAULT NULL COMMENT '主办组织（→org_unit.id；NULL=学院/校级活动）',
  `pu_score` decimal(4,1) NOT NULL DEFAULT '0.0' COMMENT '兜底 PU 单值（未启用角色档位时使用；0=不计分）',
  `need_checkout` tinyint NOT NULL DEFAULT '0' COMMENT '是否需要签退：0否 1是（开签退的活动签退成功才计分）',
  `checkin_advance_minutes` int NOT NULL DEFAULT '30' COMMENT '可提前签到分钟（相对 start_time）',
  `checkin_delay_minutes` int NOT NULL DEFAULT '30' COMMENT '可延后签到分钟（相对 end_time）',
  `checkout_advance_minutes` int NOT NULL DEFAULT '0' COMMENT '可提前签退分钟（相对 end_time）',
  `checkout_delay_minutes` int NOT NULL DEFAULT '30' COMMENT '可延后签退分钟（相对 end_time）',
  PRIMARY KEY (`id`),
  KEY `idx_status_start` (`status`,`start_time`),
  KEY `idx_publisher` (`publisher_id`),
  KEY `idx_start_time` (`start_time`),
  KEY `idx_college` (`college_id`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生活动';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `act_activity`
--

LOCK TABLES `act_activity` WRITE;
/*!40000 ALTER TABLE `act_activity` DISABLE KEYS */;
INSERT INTO `act_activity` VALUES (1,'TestAct',1,NULL,NULL,'2026-10-25 09:00:00','2026-10-25 11:00:00','2026-10-25 08:30:00',0,1,1,1,NULL,'2026-10-24 16:59:18','2026-10-24 16:59:48',0,1,NULL,0.0,0,30,30,0,30);
/*!40000 ALTER TABLE `act_activity` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `act_activity_pu_role`
--

DROP TABLE IF EXISTS `act_activity_pu_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `act_activity_pu_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `activity_id` bigint NOT NULL COMMENT '活动 ID（→act_activity.id）',
  `pu_role_id` bigint NOT NULL COMMENT '档位 ID（→act_pu_role.id）',
  `pu_score` decimal(4,1) DEFAULT NULL COMMENT '本活动该档位分值（NULL=取档位默认值）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_activity_role` (`activity_id`,`pu_role_id`),
  KEY `idx_activity` (`activity_id`)
) ENGINE=InnoDB AUTO_INCREMENT=32 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动开放的 PU 角色档位';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `act_activity_pu_role`
--

LOCK TABLES `act_activity_pu_role` WRITE;
/*!40000 ALTER TABLE `act_activity_pu_role` DISABLE KEYS */;
INSERT INTO `act_activity_pu_role` VALUES (1,1,1,0.5),(2,1,2,1.0),(3,1,3,1.0),(4,1,4,2.0);
/*!40000 ALTER TABLE `act_activity_pu_role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `act_checkin_token`
--

DROP TABLE IF EXISTS `act_checkin_token`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `act_checkin_token` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `activity_id` bigint NOT NULL COMMENT '活动 ID',
  `token` varchar(64) NOT NULL COMMENT '随机 token（二维码内容，非鉴权凭证）',
  `purpose` tinyint NOT NULL DEFAULT '1' COMMENT '用途：1签到 2签退',
  `expire_time` datetime NOT NULL COMMENT '过期时间',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1有效 2已失效（刷新/手动作废）',
  `created_by` bigint NOT NULL COMMENT '生成人（sys_user.id）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_token` (`token`),
  KEY `idx_activity_status` (`activity_id`,`purpose`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动签到/签退二维码 token';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `act_checkin_token`
--

LOCK TABLES `act_checkin_token` WRITE;
/*!40000 ALTER TABLE `act_checkin_token` DISABLE KEYS */;
/*!40000 ALTER TABLE `act_checkin_token` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `act_pu_ledger`
--

DROP TABLE IF EXISTS `act_pu_ledger`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `act_pu_ledger` (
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source` (`source_type`,`source_id`,`student_id`),
  KEY `idx_student_year` (`student_id`,`academic_year`,`status`),
  KEY `idx_source_status` (`source_type`,`source_id`,`status`),
  KEY `idx_assess_agg` (`student_id`,`academic_year`,`mapping_status`,`occur_date`)
) ENGINE=InnoDB AUTO_INCREMENT=173 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='PU 流水（待发放→已到账；撤销用负值冲正）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `act_pu_ledger`
--

LOCK TABLES `act_pu_ledger` WRITE;
/*!40000 ALTER TABLE `act_pu_ledger` DISABLE KEYS */;
/*!40000 ALTER TABLE `act_pu_ledger` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `act_pu_role`
--

DROP TABLE IF EXISTS `act_pu_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `act_pu_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `activity_id` bigint DEFAULT NULL COMMENT '归属活动：NULL=全局模板；非空=该活动自定义身份',
  `role_code` varchar(30) NOT NULL COMMENT '角色编码，如 audience/player/organizer',
  `role_name` varchar(30) NOT NULL COMMENT '角色名称：观众/参赛者/组织者',
  `default_pu` decimal(4,1) NOT NULL DEFAULT '0.0' COMMENT '默认 PU（活动未覆盖时用它）',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0启用 1停用',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`role_code`),
  KEY `idx_pu_role_activity` (`activity_id`)
) ENGINE=InnoDB AUTO_INCREMENT=15 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动 PU 角色档位（管理员配置）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `act_pu_role`
--

LOCK TABLES `act_pu_role` WRITE;
/*!40000 ALTER TABLE `act_pu_role` DISABLE KEYS */;
INSERT INTO `act_pu_role` VALUES (1,NULL,'audience','观众',0.5,1,0,'到场观赛/旁听','2026-10-22 16:16:41'),(2,NULL,'player','参赛者',1.0,2,0,'上场参赛/登台演出','2026-10-22 16:16:41'),(3,NULL,'volunteer','志愿者',1.0,3,0,'现场服务与保障','2026-10-22 16:16:41'),(4,NULL,'organizer','组织者',2.0,4,0,'策划与执行（含社团干事）','2026-10-22 16:16:41');
/*!40000 ALTER TABLE `act_pu_role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `act_signup`
--

DROP TABLE IF EXISTS `act_signup`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `act_signup` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `activity_id` bigint NOT NULL COMMENT '活动 ID',
  `student_id` bigint NOT NULL COMMENT '学生档案 ID（stu_student.id）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：1已报名 2已取消 3已签到（ActSignupStatus 枚举）',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `signup_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报名时间',
  `cancel_time` datetime DEFAULT NULL COMMENT '取消时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `pu_role_id` bigint DEFAULT NULL COMMENT '报名时选择的 PU 角色档位（→act_pu_role.id）',
  `checkin_time` datetime DEFAULT NULL COMMENT '签到时间',
  `checkin_type` tinyint DEFAULT NULL COMMENT '签到方式：1扫码 2教师补签',
  `checkout_time` datetime DEFAULT NULL COMMENT '签退时间',
  `checkout_type` tinyint DEFAULT NULL COMMENT '签退方式：1扫码 2教师补签',
  `pu_score` decimal(4,1) DEFAULT NULL COMMENT '计分快照（按所选档位定格；NULL=未计分）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_activity_student` (`activity_id`,`student_id`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动报名';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `act_signup`
--

LOCK TABLES `act_signup` WRITE;
/*!40000 ALTER TABLE `act_signup` DISABLE KEYS */;
INSERT INTO `act_signup` VALUES (1,1,12,1,NULL,'2026-10-24 16:59:49',NULL,0,2,NULL,NULL,NULL,NULL,NULL);
/*!40000 ALTER TABLE `act_signup` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `aid_application`
--

DROP TABLE IF EXISTS `aid_application`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `aid_application` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `fund_item_id` bigint NOT NULL COMMENT '资助项目ID（→aid_fund_item.id）',
  `difficulty_level` varchar(50) DEFAULT NULL COMMENT '困难等级快照（提交时的认定结果）',
  `amount` decimal(10,2) NOT NULL COMMENT '申请金额（元，提交时快照）',
  `reason` varchar(1000) NOT NULL COMMENT '申请理由',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0待评议 1待学院审核 2待学校审定 3已通过 4未通过',
  `remark` varchar(500) DEFAULT NULL COMMENT '结论备注',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_fund_item` (`fund_item_id`),
  KEY `idx_student` (`student_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资助申请表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `aid_application`
--

LOCK TABLES `aid_application` WRITE;
/*!40000 ALTER TABLE `aid_application` DISABLE KEYS */;
/*!40000 ALTER TABLE `aid_application` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `aid_difficulty_apply`
--

DROP TABLE IF EXISTS `aid_difficulty_apply`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `aid_difficulty_apply` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `reason` varchar(1000) NOT NULL COMMENT '申请理由（家庭情况说明）',
  `level` varchar(50) DEFAULT NULL COMMENT '认定结果等级（字典 difficulty_level；通过后回填）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0待评议 1待学院审核 2已认定 3未通过',
  `remark` varchar(500) DEFAULT NULL COMMENT '审核意见',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_student` (`student_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='困难认定申请表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `aid_difficulty_apply`
--

LOCK TABLES `aid_difficulty_apply` WRITE;
/*!40000 ALTER TABLE `aid_difficulty_apply` DISABLE KEYS */;
/*!40000 ALTER TABLE `aid_difficulty_apply` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `aid_fund_item`
--

DROP TABLE IF EXISTS `aid_fund_item`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `aid_fund_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `item_name` varchar(100) NOT NULL COMMENT '项目名称',
  `fund_type` varchar(50) NOT NULL COMMENT '项目类型（字典 fund_type：grant/inspire/subsidy/reduction/loan）',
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
  `college_id` bigint NOT NULL DEFAULT '1' COMMENT '主办学院（第 43 课：资助项目院级化，书记/院长恒本院）',
  PRIMARY KEY (`id`),
  KEY `idx_status` (`status`),
  KEY `idx_fund_type` (`fund_type`),
  KEY `idx_college` (`college_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资助项目表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `aid_fund_item`
--

LOCK TABLES `aid_fund_item` WRITE;
/*!40000 ALTER TABLE `aid_fund_item` DISABLE KEYS */;
/*!40000 ALTER TABLE `aid_fund_item` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `aid_review`
--

DROP TABLE IF EXISTS `aid_review`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `aid_review` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `biz_type` varchar(20) NOT NULL COMMENT '业务类型：difficulty=困难认定评审 / aid=资助申请评审',
  `biz_id` bigint NOT NULL COMMENT '业务对象ID（对应两张申请表的 id）',
  `review_level` tinyint NOT NULL COMMENT '评审级别：1班级评议 2学院审核 3学校审定',
  `reviewer_id` bigint NOT NULL COMMENT '评审人ID（→sys_user.id）',
  `result` tinyint NOT NULL COMMENT '结论：1通过 0不通过',
  `opinion` varchar(500) DEFAULT NULL COMMENT '评审意见',
  `review_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评审时间',
  PRIMARY KEY (`id`),
  KEY `idx_biz` (`biz_type`,`biz_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='资助评审记录表（通用审批记录）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `aid_review`
--

LOCK TABLES `aid_review` WRITE;
/*!40000 ALTER TABLE `aid_review` DISABLE KEYS */;
/*!40000 ALTER TABLE `aid_review` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `apt_bed`
--

DROP TABLE IF EXISTS `apt_bed`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `apt_bed` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `room_id` bigint NOT NULL,
  `bed_no` varchar(10) NOT NULL,
  `student_id` bigint DEFAULT NULL,
  `status` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_apt_bed` (`room_id`,`bed_no`),
  UNIQUE KEY `uk_apt_bed_student` (`student_id`),
  KEY `idx_apt_bed_room` (`room_id`,`status`)
) ENGINE=InnoDB AUTO_INCREMENT=29 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生公寓床位';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `apt_bed`
--

LOCK TABLES `apt_bed` WRITE;
/*!40000 ALTER TABLE `apt_bed` DISABLE KEYS */;
/*!40000 ALTER TABLE `apt_bed` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `apt_building`
--

DROP TABLE IF EXISTS `apt_building`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `apt_building` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `building_code` varchar(20) NOT NULL,
  `building_name` varchar(50) NOT NULL,
  `gender_limit` tinyint NOT NULL DEFAULT '0',
  `floor_count` int NOT NULL DEFAULT '1',
  `manager_name` varchar(50) DEFAULT NULL,
  `manager_phone` varchar(20) DEFAULT NULL,
  `status` tinyint NOT NULL DEFAULT '0',
  `sort` int NOT NULL DEFAULT '0',
  `deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `uk_building_code_active` varchar(100) GENERATED ALWAYS AS (if((`deleted` = 0),`building_code`,NULL)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_building_code_active` (`uk_building_code_active`),
  KEY `idx_apt_building_status` (`status`,`deleted`)
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生公寓楼栋';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `apt_building`
--

LOCK TABLES `apt_building` WRITE;
/*!40000 ALTER TABLE `apt_building` DISABLE KEYS */;
/*!40000 ALTER TABLE `apt_building` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `apt_room`
--

DROP TABLE IF EXISTS `apt_room`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `apt_room` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `building_id` bigint NOT NULL,
  `room_no` varchar(20) NOT NULL,
  `floor_no` int NOT NULL,
  `capacity` int NOT NULL DEFAULT '4',
  `room_type` varchar(30) NOT NULL DEFAULT '标准间',
  `status` tinyint NOT NULL DEFAULT '0',
  `remark` varchar(200) DEFAULT NULL,
  `deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `uk_apt_room_active` varchar(100) GENERATED ALWAYS AS (if((`deleted` = 0),concat(`building_id`,_utf8mb4':',`room_no`),NULL)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_apt_room_active` (`uk_apt_room_active`),
  KEY `idx_apt_room_floor` (`building_id`,`floor_no`,`deleted`)
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生公寓房间';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `apt_room`
--

LOCK TABLES `apt_room` WRITE;
/*!40000 ALTER TABLE `apt_room` DISABLE KEYS */;
/*!40000 ALTER TABLE `apt_room` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `assess_dimension`
--

DROP TABLE IF EXISTS `assess_dimension`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `assess_dimension` (
  `code` varchar(20) NOT NULL COMMENT '维度编码：IDEAL/SUNNY/TALENT/CAREER/CULTURE',
  `name` varchar(50) NOT NULL COMMENT '维度名称',
  `score_source` tinyint NOT NULL COMMENT '1 PU 2 学业成绩(待接入)',
  `default_weight` decimal(5,2) NOT NULL COMMENT '官方权重（百分数），合计100',
  `sort` int NOT NULL DEFAULT '0',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0启用 1停用',
  `remark` varchar(255) DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='综测维度定义';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_dimension`
--

LOCK TABLES `assess_dimension` WRITE;
/*!40000 ALTER TABLE `assess_dimension` DISABLE KEYS */;
INSERT INTO `assess_dimension` VALUES ('CAREER','精艺致远职业素质',1,20.00,5,0,'E；PU：实习创业/技能培训','2026-10-25 18:03:13'),('CULTURE','博学多才文化素质',2,40.00,2,0,'B；学业成绩，本期暂按0分计入','2026-10-25 18:03:13'),('IDEAL','理想信念思想素质',1,20.00,1,0,'A；PU：道德修养/志愿服务','2026-10-25 18:03:13'),('SUNNY','阳光微笑身心素质',1,10.00,3,0,'C；PU：学术创新/身心发展','2026-10-25 18:03:13'),('TALENT','才情才干人文素质',1,10.00,4,0,'D；PU：文体艺术/社会工作','2026-10-25 18:03:13');
/*!40000 ALTER TABLE `assess_dimension` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `assess_indicator`
--

DROP TABLE IF EXISTS `assess_indicator`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `assess_indicator` (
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_parent` (`parent_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='测评指标表（树形）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_indicator`
--

LOCK TABLES `assess_indicator` WRITE;
/*!40000 ALTER TABLE `assess_indicator` DISABLE KEYS */;
/*!40000 ALTER TABLE `assess_indicator` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `assess_pu_category_mapping`
--

DROP TABLE IF EXISTS `assess_pu_category_mapping`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `assess_pu_category_mapping` (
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
) ENGINE=InnoDB AUTO_INCREMENT=10 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='PU类别→综测维度映射（版本化）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_pu_category_mapping`
--

LOCK TABLES `assess_pu_category_mapping` WRITE;
/*!40000 ALTER TABLE `assess_pu_category_mapping` DISABLE KEYS */;
INSERT INTO `assess_pu_category_mapping` VALUES (1,'V2',1,'TALENT',0,'2025-09-01','文体艺术','2026-10-25 18:03:13'),(2,'V2',2,'SUNNY',0,'2025-09-01','学术创新','2026-10-25 18:03:13'),(3,'V2',3,'CAREER',0,'2025-09-01','实习创业','2026-10-25 18:03:13'),(4,'V2',4,'IDEAL',0,'2025-09-01','道德修养','2026-10-25 18:03:13'),(5,'V2',5,'CAREER',0,'2025-09-01','技能培训','2026-10-25 18:03:13'),(6,'V2',6,'SUNNY',0,'2025-09-01','身心发展','2026-10-25 18:03:13'),(7,'V2',7,'TALENT',0,'2025-09-01','社会工作','2026-10-25 18:03:13'),(8,'V2',8,'IDEAL',0,'2025-09-01','志愿服务','2026-10-25 18:03:13'),(9,'V2',9,NULL,0,'2025-09-01','其它：不映射，进入审计','2026-10-25 18:03:13');
/*!40000 ALTER TABLE `assess_pu_category_mapping` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `assess_record`
--

DROP TABLE IF EXISTS `assess_record`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `assess_record` (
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_score` (`scheme_id`,`student_id`,`indicator_id`,`scorer_type`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='测评打分记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_record`
--

LOCK TABLES `assess_record` WRITE;
/*!40000 ALTER TABLE `assess_record` DISABLE KEYS */;
/*!40000 ALTER TABLE `assess_record` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `assess_result`
--

DROP TABLE IF EXISTS `assess_result`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `assess_result` (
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scheme_student` (`scheme_id`,`student_id`),
  KEY `idx_scheme_score` (`scheme_id`,`total_score`)
) ENGINE=InnoDB AUTO_INCREMENT=52 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='测评结果表（含排名）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_result`
--

LOCK TABLES `assess_result` WRITE;
/*!40000 ALTER TABLE `assess_result` DISABLE KEYS */;
/*!40000 ALTER TABLE `assess_result` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `assess_result_dimension`
--

DROP TABLE IF EXISTS `assess_result_dimension`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `assess_result_dimension` (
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scheme_student_dim` (`scheme_id`,`student_id`,`dimension_code`),
  KEY `idx_scheme` (`scheme_id`),
  KEY `idx_scheme_student` (`scheme_id`,`student_id`)
) ENGINE=InnoDB AUTO_INCREMENT=256 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='测评结果维度分快照';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_result_dimension`
--

LOCK TABLES `assess_result_dimension` WRITE;
/*!40000 ALTER TABLE `assess_result_dimension` DISABLE KEYS */;
/*!40000 ALTER TABLE `assess_result_dimension` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `assess_result_pu_detail`
--

DROP TABLE IF EXISTS `assess_result_pu_detail`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `assess_result_pu_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `scheme_id` bigint NOT NULL,
  `student_id` bigint NOT NULL,
  `dimension_code` varchar(20) NOT NULL,
  `pu_category` tinyint NOT NULL,
  `pu_score` decimal(10,2) NOT NULL COMMENT '该类别已到账 PU 合计',
  `item_count` int NOT NULL DEFAULT '0',
  `mapping_version` varchar(20) NOT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scheme_student_dim_cat` (`scheme_id`,`student_id`,`dimension_code`,`pu_category`),
  KEY `idx_scheme` (`scheme_id`),
  KEY `idx_scheme_student` (`scheme_id`,`student_id`)
) ENGINE=InnoDB AUTO_INCREMENT=128 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='结果 PU 类别构成明细';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_result_pu_detail`
--

LOCK TABLES `assess_result_pu_detail` WRITE;
/*!40000 ALTER TABLE `assess_result_pu_detail` DISABLE KEYS */;
/*!40000 ALTER TABLE `assess_result_pu_detail` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `assess_scheme`
--

DROP TABLE IF EXISTS `assess_scheme`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `assess_scheme` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(100) NOT NULL COMMENT '方案名称，如 2025-2026学年第一学期综测',
  `academic_year` varchar(20) NOT NULL COMMENT '学年，如 2025-2026',
  `term` tinyint NOT NULL DEFAULT '1' COMMENT '学期：1上 2下',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0草稿 1启用 2锁定',
  `start_date` date NOT NULL COMMENT '打分开放日期',
  `end_date` date NOT NULL COMMENT '打分截止日期（截止后才能计算）',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `college_id` bigint NOT NULL DEFAULT '1' COMMENT '归属学院（第 43 课：综测方案院级化，维护/可见范围=本院）',
  `model_version` tinyint NOT NULL DEFAULT '1' COMMENT '1旧人工模型 2PU五维模型',
  `pu_mapping_version` varchar(20) DEFAULT NULL COMMENT 'v2方案绑定的PU映射版本',
  PRIMARY KEY (`id`),
  KEY `idx_year_term` (`academic_year`,`term`),
  KEY `idx_college` (`college_id`)
) ENGINE=InnoDB AUTO_INCREMENT=38 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='测评方案表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_scheme`
--

LOCK TABLES `assess_scheme` WRITE;
/*!40000 ALTER TABLE `assess_scheme` DISABLE KEYS */;
/*!40000 ALTER TABLE `assess_scheme` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `assess_scheme_dimension`
--

DROP TABLE IF EXISTS `assess_scheme_dimension`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `assess_scheme_dimension` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `scheme_id` bigint NOT NULL,
  `dimension_code` varchar(20) NOT NULL,
  `weight` decimal(5,2) NOT NULL COMMENT '官方权重快照：A20/B40/C10/D10/E20',
  `base_score` decimal(5,2) NOT NULL DEFAULT '60.00' COMMENT '基础分：PU维度固定60；CULTURE为0',
  `score_mode` tinyint NOT NULL DEFAULT '1' COMMENT '1 PU 2 学业成绩(待接入)',
  `sort` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scheme_dimension` (`scheme_id`,`dimension_code`),
  KEY `idx_scheme` (`scheme_id`)
) ENGINE=InnoDB AUTO_INCREMENT=161 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='方案维度权重与基础分配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_scheme_dimension`
--

LOCK TABLES `assess_scheme_dimension` WRITE;
/*!40000 ALTER TABLE `assess_scheme_dimension` DISABLE KEYS */;
/*!40000 ALTER TABLE `assess_scheme_dimension` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `assess_scheme_indicator`
--

DROP TABLE IF EXISTS `assess_scheme_indicator`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `assess_scheme_indicator` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `scheme_id` bigint NOT NULL COMMENT '方案ID（→assess_scheme.id）',
  `indicator_id` bigint NOT NULL COMMENT '叶子指标ID（→assess_indicator.id）',
  `weight` decimal(5,2) NOT NULL COMMENT '权重（百分数，全部叶子之和须=100）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scheme_indicator` (`scheme_id`,`indicator_id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='方案-指标-权重表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_scheme_indicator`
--

LOCK TABLES `assess_scheme_indicator` WRITE;
/*!40000 ALTER TABLE `assess_scheme_indicator` DISABLE KEYS */;
/*!40000 ALTER TABLE `assess_scheme_indicator` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `award_application`
--

DROP TABLE IF EXISTS `award_application`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `award_application` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `item_id` bigint NOT NULL COMMENT '奖项ID（→award_item.id）',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `apply_type` tinyint NOT NULL DEFAULT '1' COMMENT '申请方式：1自荐 2辅导员推荐',
  `reason` varchar(1000) NOT NULL COMMENT '申请理由 / 推荐意见',
  `materials` varchar(500) DEFAULT NULL COMMENT '证明材料说明（附件清单/路径）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0待审核 1学院通过 2学院驳回 3学校通过 4学校驳回 5已获奖 6未获奖',
  `recommend_by` bigint DEFAULT NULL COMMENT '推荐人用户ID（apply_type=2 时必填）',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_student` (`item_id`,`student_id`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评奖评优申请表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `award_application`
--

LOCK TABLES `award_application` WRITE;
/*!40000 ALTER TABLE `award_application` DISABLE KEYS */;
/*!40000 ALTER TABLE `award_application` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `award_item`
--

DROP TABLE IF EXISTS `award_item`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `award_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `item_name` varchar(100) NOT NULL COMMENT '奖项名称，如 2025-2026学年国家奖学金',
  `item_type` tinyint NOT NULL COMMENT '奖项类型：1奖学金 2荣誉称号 3单项奖',
  `award_level` tinyint NOT NULL COMMENT '奖项级别：1国家级 2省级 3校级 4院级',
  `amount` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '奖金金额（荣誉称号=0.00）',
  `quota` int NOT NULL COMMENT '名额（获奖人数上限）',
  `academic_year` varchar(20) NOT NULL COMMENT '评选学年，如 2025-2026',
  `apply_start` date NOT NULL COMMENT '申报开始日期',
  `apply_end` date NOT NULL COMMENT '申报截止日期',
  `assess_scheme_id` bigint DEFAULT NULL COMMENT '综测方案ID（→assess_scheme.id；NULL=不要求综测排名）',
  `max_class_rank` int DEFAULT NULL COMMENT '班级排名要求（≤该值，NULL=不限）',
  `max_college_rank` int DEFAULT NULL COMMENT '学院排名要求（≤该值，NULL=不限）',
  `require_no_discipline` tinyint NOT NULL DEFAULT '0' COMMENT '是否要求无未解除处分：0否 1是',
  `require_difficulty` tinyint NOT NULL DEFAULT '0' COMMENT '是否要求已通过困难认定：0否 1是',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0草稿 1申报中 2学院审核中 3学校审定中 4公示中 5已结束 6已取消',
  `remark` varchar(500) DEFAULT NULL COMMENT '评选说明',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `college_id` bigint NOT NULL DEFAULT '1' COMMENT '主办学院（第 43 课：奖项院级化，发布人学院，dean/书记恒本院）',
  PRIMARY KEY (`id`),
  KEY `idx_year` (`academic_year`),
  KEY `idx_status` (`status`),
  KEY `idx_college` (`college_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评奖评优奖项表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `award_item`
--

LOCK TABLES `award_item` WRITE;
/*!40000 ALTER TABLE `award_item` DISABLE KEYS */;
/*!40000 ALTER TABLE `award_item` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `award_result`
--

DROP TABLE IF EXISTS `award_result`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `award_result` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `item_id` bigint NOT NULL COMMENT '奖项ID（→award_item.id）',
  `application_id` bigint NOT NULL COMMENT '申请ID（→award_application.id）',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id，冗余便于查询）',
  `rank_no` int NOT NULL COMMENT '项目内获奖名次（1~名额，名额竞争的排序键）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0待公示 1公示中 2已生效',
  `publicize_start` date DEFAULT NULL COMMENT '公示开始日期',
  `publicize_end` date DEFAULT NULL COMMENT '公示结束日期',
  `doc_no` varchar(100) DEFAULT NULL COMMENT '发文号（生效时回填，如 校学字〔2026〕8号）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_item_student` (`item_id`,`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评奖评优结果表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `award_result`
--

LOCK TABLES `award_result` WRITE;
/*!40000 ALTER TABLE `award_result` DISABLE KEYS */;
/*!40000 ALTER TABLE `award_result` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `award_review`
--

DROP TABLE IF EXISTS `award_review`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `award_review` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `application_id` bigint NOT NULL COMMENT '申请ID（→award_application.id）',
  `review_level` tinyint NOT NULL COMMENT '审核层级：1学院 2学校',
  `reviewer_id` bigint NOT NULL COMMENT '审核人用户ID（→sys_user.id，审计）',
  `result` tinyint NOT NULL COMMENT '审核结论：1通过 2驳回',
  `opinion` varchar(500) DEFAULT NULL COMMENT '审核意见',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_application` (`application_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评奖评优审核记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `award_review`
--

LOCK TABLES `award_review` WRITE;
/*!40000 ALTER TABLE `award_review` DISABLE KEYS */;
/*!40000 ALTER TABLE `award_review` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `crisis_action`
--

DROP TABLE IF EXISTS `crisis_action`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `crisis_action` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `incident_id` bigint NOT NULL COMMENT '事件ID（→crisis_incident.id）',
  `action_time` datetime NOT NULL COMMENT '处置时间',
  `measure` varchar(1000) NOT NULL COMMENT '处置措施',
  `executor_id` bigint NOT NULL COMMENT '执行人用户ID（→sys_user.id）',
  `effect` varchar(500) DEFAULT NULL COMMENT '处置效果',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_incident` (`incident_id`,`action_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='危机处置过程表（时间线）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `crisis_action`
--

LOCK TABLES `crisis_action` WRITE;
/*!40000 ALTER TABLE `crisis_action` DISABLE KEYS */;
/*!40000 ALTER TABLE `crisis_action` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `crisis_incident`
--

DROP TABLE IF EXISTS `crisis_incident`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `crisis_incident` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `incident_no` varchar(32) NOT NULL COMMENT '事件编号（CJ+日期+流水，唯一）',
  `incident_type` tinyint NOT NULL COMMENT '类型：1人身安全 2心理危机 3舆情 4公共卫生 5自然灾害 6其他',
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
  `conclusion` varchar(500) DEFAULT NULL COMMENT '处置结论（标记已处置时写入）',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除（审计数据一般不允许删）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_incident_no` (`incident_no`),
  KEY `idx_status` (`status`),
  KEY `idx_level` (`incident_level`),
  KEY `idx_college` (`college_id`),
  KEY `idx_class` (`class_id`),
  KEY `idx_incident_type` (`incident_type`),
  KEY `idx_occur_time` (`occur_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='突发事件表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `crisis_incident`
--

LOCK TABLES `crisis_incident` WRITE;
/*!40000 ALTER TABLE `crisis_incident` DISABLE KEYS */;
/*!40000 ALTER TABLE `crisis_incident` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `crisis_summary`
--

DROP TABLE IF EXISTS `crisis_summary`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `crisis_summary` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `incident_id` bigint NOT NULL COMMENT '事件ID（→crisis_incident.id）',
  `cause_analysis` varchar(2000) DEFAULT NULL COMMENT '原因分析',
  `handling_process` varchar(2000) DEFAULT NULL COMMENT '处置经过与结果',
  `lesson` varchar(2000) DEFAULT NULL COMMENT '经验教训',
  `improvement` varchar(2000) DEFAULT NULL COMMENT '改进措施',
  `summary_by` bigint NOT NULL COMMENT '总结人用户ID',
  `summary_time` datetime NOT NULL COMMENT '总结时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_incident` (`incident_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='危机处置总结表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `crisis_summary`
--

LOCK TABLES `crisis_summary` WRITE;
/*!40000 ALTER TABLE `crisis_summary` DISABLE KEYS */;
/*!40000 ALTER TABLE `crisis_summary` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ddl_migration_done`
--

DROP TABLE IF EXISTS `ddl_migration_done`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ddl_migration_done` (
  `name` varchar(64) NOT NULL COMMENT '迁移标识',
  `done_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '执行时间',
  PRIMARY KEY (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='一次性迁移执行标记（第 49 课引入）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ddl_migration_done`
--

LOCK TABLES `ddl_migration_done` WRITE;
/*!40000 ALTER TABLE `ddl_migration_done` DISABLE KEYS */;
/*!40000 ALTER TABLE `ddl_migration_done` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `disc_appeal`
--

DROP TABLE IF EXISTS `disc_appeal`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `disc_appeal` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `decision_id` bigint NOT NULL COMMENT '被申诉的处分决定ID（→disc_decision.id）',
  `student_id` bigint NOT NULL COMMENT '申诉学生档案ID（→stu_student.id）',
  `reason` varchar(1000) NOT NULL COMMENT '申诉理由',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0待处理 1已处理',
  `handle_by` bigint DEFAULT NULL COMMENT '处理人ID（→sys_user.id）',
  `handle_time` datetime DEFAULT NULL COMMENT '处理时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '处理意见',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_decision` (`decision_id`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='处分申诉表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `disc_appeal`
--

LOCK TABLES `disc_appeal` WRITE;
/*!40000 ALTER TABLE `disc_appeal` DISABLE KEYS */;
/*!40000 ALTER TABLE `disc_appeal` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `disc_case`
--

DROP TABLE IF EXISTS `disc_case`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `disc_case` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '违纪学生档案ID（→stu_student.id）',
  `occur_time` datetime NOT NULL COMMENT '违纪发生时间',
  `location` varchar(100) DEFAULT NULL COMMENT '违纪地点',
  `description` varchar(1000) NOT NULL COMMENT '违纪事实描述',
  `reporter_id` bigint NOT NULL COMMENT '登记人ID（→sys_user.id，谁登记的谁负责）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '事件状态：0待处理 1已处分',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_student` (`student_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='违纪事件表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `disc_case`
--

LOCK TABLES `disc_case` WRITE;
/*!40000 ALTER TABLE `disc_case` DISABLE KEYS */;
/*!40000 ALTER TABLE `disc_case` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `disc_decision`
--

DROP TABLE IF EXISTS `disc_decision`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `disc_decision` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `case_id` bigint NOT NULL COMMENT '违纪事件ID（→disc_case.id）',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（冗余存储：查决定时不必回表事件表）',
  `disc_level` tinyint NOT NULL COMMENT '处分级别：1警告 2严重警告 3记过 4留校察看 5开除学籍',
  `decision_no` varchar(50) DEFAULT NULL COMMENT '处分决定文号，如 校学字〔2026〕12号',
  `decision_date` date DEFAULT NULL COMMENT '决定日期',
  `valid_period` int DEFAULT NULL COMMENT '处分期限（月）；开除学籍无期限=NULL',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0决定中 1已生效 2已解除',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `expire_notified` tinyint NOT NULL DEFAULT '0' COMMENT '期满提醒是否已发：0未发 1已发（定时任务幂等去重标记）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_case` (`case_id`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='处分决定表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `disc_decision`
--

LOCK TABLES `disc_decision` WRITE;
/*!40000 ALTER TABLE `disc_decision` DISABLE KEYS */;
/*!40000 ALTER TABLE `disc_decision` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `disc_remove`
--

DROP TABLE IF EXISTS `disc_remove`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `disc_remove` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `decision_id` bigint NOT NULL COMMENT '处分决定ID（→disc_decision.id）',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `reason` varchar(1000) NOT NULL COMMENT '表现总结/解除理由',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0待审批 1已批准 2已驳回',
  `approve_by` bigint DEFAULT NULL COMMENT '审批人ID（→sys_user.id）',
  `approve_time` datetime DEFAULT NULL COMMENT '审批时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '审批意见',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_decision` (`decision_id`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='解除处分申请表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `disc_remove`
--

LOCK TABLES `disc_remove` WRITE;
/*!40000 ALTER TABLE `disc_remove` DISABLE KEYS */;
/*!40000 ALTER TABLE `disc_remove` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `edu_class`
--

DROP TABLE IF EXISTS `edu_class`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `edu_class` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `class_code` varchar(20) NOT NULL COMMENT '班级编码（唯一），如 SE2401',
  `college_id` bigint NOT NULL COMMENT '所属学院ID（逻辑外键 → edu_college.id）',
  `major_id` bigint NOT NULL COMMENT '所属专业ID（逻辑外键 → edu_major.id）',
  `counselor_id` bigint DEFAULT NULL COMMENT '辅导员ID（→sys_user.id，数据权限"本班"的来源）',
  `grade` varchar(10) NOT NULL COMMENT '年级，如 2024',
  `class_name` varchar(50) NOT NULL COMMENT '班级名称，如 2024级软件工程1班',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `uk_class_code_active` varchar(20) GENERATED ALWAYS AS (if((`deleted` = 0),`class_code`,NULL)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_class_code_active` (`uk_class_code_active`),
  KEY `idx_college` (`college_id`),
  KEY `idx_major` (`major_id`),
  KEY `idx_counselor` (`counselor_id`)
) ENGINE=InnoDB AUTO_INCREMENT=19 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='班级表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `edu_class`
--

LOCK TABLES `edu_class` WRITE;
/*!40000 ALTER TABLE `edu_class` DISABLE KEYS */;
INSERT INTO `edu_class` (`id`, `class_code`, `college_id`, `major_id`, `counselor_id`, `grade`, `class_name`, `sort`, `status`, `deleted`, `create_time`) VALUES (1,'02532401',1,2,18,'2024','24软件工程技术（本科）1班',0,0,0,'2026-10-22 14:48:44');
/*!40000 ALTER TABLE `edu_class` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `edu_college`
--

DROP TABLE IF EXISTS `edu_college`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `edu_college` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `college_code` varchar(20) NOT NULL COMMENT '学院编码（唯一），如 CS',
  `college_name` varchar(50) NOT NULL COMMENT '学院名称，如 计算机学院',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `uk_college_code_active` varchar(20) GENERATED ALWAYS AS (if((`deleted` = 0),`college_code`,NULL)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_college_code_active` (`uk_college_code_active`)
) ENGINE=InnoDB AUTO_INCREMENT=14 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学院表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `edu_college`
--

LOCK TABLES `edu_college` WRITE;
/*!40000 ALTER TABLE `edu_college` DISABLE KEYS */;
INSERT INTO `edu_college` (`id`, `college_code`, `college_name`, `sort`, `status`, `deleted`, `create_time`) VALUES (1,'GSIT','信息学院',0,0,0,'2026-10-22 14:37:39'),(13,'GXAD','艺术设计学院',0,0,0,'2026-10-25 19:18:28');
/*!40000 ALTER TABLE `edu_college` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `edu_major`
--

DROP TABLE IF EXISTS `edu_major`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `edu_major` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `major_code` varchar(20) NOT NULL COMMENT '专业编码（唯一），如 SE',
  `major_name` varchar(50) NOT NULL COMMENT '专业名称，如 软件工程',
  `college_id` bigint NOT NULL COMMENT '所属学院ID（逻辑外键 → edu_college.id）',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `uk_major_code_active` varchar(20) GENERATED ALWAYS AS (if((`deleted` = 0),`major_code`,NULL)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_major_code_active` (`uk_major_code_active`),
  KEY `idx_college` (`college_id`)
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专业表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `edu_major`
--

LOCK TABLES `edu_major` WRITE;
/*!40000 ALTER TABLE `edu_major` DISABLE KEYS */;
INSERT INTO `edu_major` (`id`, `major_code`, `major_name`, `college_id`, `sort`, `status`, `deleted`, `create_time`) VALUES (1,'310201','计算机应用工程',1,0,0,0,'2026-10-22 14:38:41'),(2,'310203','软件工程技术',1,0,0,0,'2026-10-22 14:38:58'),(3,'350103','数字媒体艺术',1,0,0,0,'2026-10-22 14:39:12');
/*!40000 ALTER TABLE `edu_major` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `employment_info`
--

DROP TABLE IF EXISTS `employment_info`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `employment_info` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `class_id` bigint DEFAULT NULL COMMENT '班级ID（冗余）',
  `college_id` bigint DEFAULT NULL COMMENT '学院ID（冗余）',
  `graduate_year` varchar(4) NOT NULL COMMENT '毕业年份（yyyy，一人一年一条）',
  `destination_type` tinyint NOT NULL COMMENT '去向类型：1就业 2升学 3考公 4创业 5待就业 6其他',
  `company_name` varchar(200) DEFAULT NULL COMMENT '单位名称',
  `position` varchar(100) DEFAULT NULL COMMENT '职位',
  `school_name` varchar(200) DEFAULT NULL COMMENT '录取院校',
  `major` varchar(100) DEFAULT NULL COMMENT '录取专业',
  `salary` decimal(10,2) DEFAULT NULL COMMENT '薪资（元/月）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0待确认 1已确认 2已驳回',
  `confirm_by` bigint DEFAULT NULL COMMENT '确认人用户ID',
  `confirm_time` datetime DEFAULT NULL COMMENT '确认时间',
  `reject_reason` varchar(500) DEFAULT NULL COMMENT '驳回原因',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_student_year` (`student_id`,`graduate_year`),
  KEY `idx_status` (`status`),
  KEY `idx_college` (`college_id`),
  KEY `idx_class` (`class_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='就业升学信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `employment_info`
--

LOCK TABLES `employment_info` WRITE;
/*!40000 ALTER TABLE `employment_info` DISABLE KEYS */;
/*!40000 ALTER TABLE `employment_info` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `enlist_record`
--

DROP TABLE IF EXISTS `enlist_record`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `enlist_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `class_id` bigint DEFAULT NULL COMMENT '班级ID（冗余：辅导员本班范围）',
  `college_id` bigint DEFAULT NULL COMMENT '学院ID（冗余：书记/院长本院范围）',
  `apply_year` varchar(4) NOT NULL COMMENT '应征年份（yyyy，一人一年一条在途）',
  `branch` tinyint NOT NULL COMMENT '军种意向：1陆军 2海军 3空军 4火箭军 5武警 6其他',
  `contact_phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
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
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_student_year` (`student_id`,`apply_year`),
  KEY `idx_status` (`status`),
  KEY `idx_college` (`college_id`),
  KEY `idx_class` (`class_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='应征登记表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `enlist_record`
--

LOCK TABLES `enlist_record` WRITE;
/*!40000 ALTER TABLE `enlist_record` DISABLE KEYS */;
/*!40000 ALTER TABLE `enlist_record` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `keyed_record`
--

DROP TABLE IF EXISTS `keyed_record`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `keyed_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `keyed_id` bigint NOT NULL COMMENT '重点档案ID（→keyed_student.id）',
  `record_time` datetime NOT NULL COMMENT '帮扶时间',
  `content` varchar(1000) NOT NULL COMMENT '帮扶内容',
  `helper_id` bigint NOT NULL COMMENT '帮扶人用户ID（→sys_user.id）',
  `effect` varchar(500) DEFAULT NULL COMMENT '帮扶效果',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_keyed` (`keyed_id`,`record_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='重点学生跟踪帮扶记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `keyed_record`
--

LOCK TABLES `keyed_record` WRITE;
/*!40000 ALTER TABLE `keyed_record` DISABLE KEYS */;
/*!40000 ALTER TABLE `keyed_record` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `keyed_student`
--

DROP TABLE IF EXISTS `keyed_student`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `keyed_student` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `class_id` bigint DEFAULT NULL COMMENT '班级ID（冗余：辅导员本班范围）',
  `college_id` bigint DEFAULT NULL COMMENT '学院ID（冗余：书记/院长本院范围）',
  `category` tinyint NOT NULL COMMENT '关注类别：1心理关注 2学业困难 3经济困难 4行为异常 5家庭变故 6其他',
  `level` tinyint NOT NULL COMMENT '关注等级：1一般 2重点 3紧急',
  `reason` varchar(1000) NOT NULL COMMENT '建档原因',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0在档 1已解除',
  `resolve_reason` varchar(500) DEFAULT NULL COMMENT '解除原因（解除时必填）',
  `resolve_by` bigint DEFAULT NULL COMMENT '解除人用户ID（→sys_user.id）',
  `resolve_time` datetime DEFAULT NULL COMMENT '解除时间',
  `creator_id` bigint NOT NULL COMMENT '建档人用户ID（→sys_user.id）',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_student` (`student_id`),
  KEY `idx_status` (`status`),
  KEY `idx_category` (`category`),
  KEY `idx_college` (`college_id`),
  KEY `idx_class` (`class_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='重点关注学生表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `keyed_student`
--

LOCK TABLES `keyed_student` WRITE;
/*!40000 ALTER TABLE `keyed_student` DISABLE KEYS */;
/*!40000 ALTER TABLE `keyed_student` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `leave_apply`
--

DROP TABLE IF EXISTS `leave_apply`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `leave_apply` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `leave_type` varchar(50) NOT NULL COMMENT '请假类型（字典 leave_type：sick病假/personal事假/official公假）',
  `start_time` datetime NOT NULL COMMENT '请假开始时间',
  `end_time` datetime NOT NULL COMMENT '请假结束时间',
  `days` decimal(4,1) NOT NULL COMMENT '请假天数（提交时计算，0.5 天步进）',
  `reason` varchar(500) NOT NULL COMMENT '请假事由',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态机：0草稿 1审批中 3已批准 4已驳回 7已撤销',
  `current_level` int NOT NULL DEFAULT '1' COMMENT '当前审批级别（第 57 课：多层级流程，status=1 时有效）',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_student` (`student_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='请假申请表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `leave_apply`
--

LOCK TABLES `leave_apply` WRITE;
/*!40000 ALTER TABLE `leave_apply` DISABLE KEYS */;
/*!40000 ALTER TABLE `leave_apply` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `leave_approve`
--

DROP TABLE IF EXISTS `leave_approve`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `leave_approve` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `apply_id` bigint NOT NULL COMMENT '请假申请ID（→leave_apply.id）',
  `approve_level` tinyint NOT NULL COMMENT '审批级别：1辅导员 2书记',
  `approver_id` bigint NOT NULL COMMENT '审批人ID（→sys_user.id）',
  `result` tinyint NOT NULL COMMENT '审批结果：1同意 0驳回',
  `opinion` varchar(500) DEFAULT NULL COMMENT '审批意见',
  `approve_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审批时间',
  PRIMARY KEY (`id`),
  KEY `idx_apply` (`apply_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='请假审批记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `leave_approve`
--

LOCK TABLES `leave_approve` WRITE;
/*!40000 ALTER TABLE `leave_approve` DISABLE KEYS */;
/*!40000 ALTER TABLE `leave_approve` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `leave_flow_level`
--

DROP TABLE IF EXISTS `leave_flow_level`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `leave_flow_level` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `level_no` int NOT NULL COMMENT '级别序号 1..N（连续，越小越先审批）',
  `role_codes` varchar(200) NOT NULL COMMENT '本级审批角色编码（逗号分隔，如 counselor,dean）',
  `max_days` decimal(4,1) DEFAULT NULL COMMENT '本级负责的天数上限；超过转下一级；NULL=不限（仅最后一级）',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_level_no` (`level_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='请假审批层级配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `leave_flow_level`
--

LOCK TABLES `leave_flow_level` WRITE;
/*!40000 ALTER TABLE `leave_flow_level` DISABLE KEYS */;
/*!40000 ALTER TABLE `leave_flow_level` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `media_article`
--

DROP TABLE IF EXISTS `media_article`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `media_article` (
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
  PRIMARY KEY (`id`),
  KEY `idx_platform` (`platform_id`),
  KEY `idx_college` (`college_id`),
  KEY `idx_level` (`level`),
  KEY `idx_publish_time` (`publish_time`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学院宣传作品登记表（第 48 课）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `media_article`
--

LOCK TABLES `media_article` WRITE;
/*!40000 ALTER TABLE `media_article` DISABLE KEYS */;
/*!40000 ALTER TABLE `media_article` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `media_platform`
--

DROP TABLE IF EXISTS `media_platform`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `media_platform` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(50) NOT NULL COMMENT '平台名称，如：外媒、学校网站、微信原创、抖音、视频号、云尚信息原创推文',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序号，越小越靠前',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：1启用 0停用（停用不出现在登记下拉，历史作品不受影响）',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `uk_name_active` varchar(100) GENERATED ALWAYS AS (if((`deleted` = 0),`name`,NULL)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name_active` (`uk_name_active`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='媒体平台字典表（第 48 课，替代旧 MediaPlatform 枚举）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `media_platform`
--

LOCK TABLES `media_platform` WRITE;
/*!40000 ALTER TABLE `media_platform` DISABLE KEYS */;
/*!40000 ALTER TABLE `media_platform` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `org_apply`
--

DROP TABLE IF EXISTS `org_apply`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `org_apply` (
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
  PRIMARY KEY (`id`),
  KEY `idx_status_college` (`status`,`college_id`),
  KEY `idx_applicant` (`applicant_student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='组织成立/解散申请';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `org_apply`
--

LOCK TABLES `org_apply` WRITE;
/*!40000 ALTER TABLE `org_apply` DISABLE KEYS */;
/*!40000 ALTER TABLE `org_apply` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `org_member`
--

DROP TABLE IF EXISTS `org_member`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `org_member` (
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_unit_student` (`unit_id`,`student_id`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='组织成员';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `org_member`
--

LOCK TABLES `org_member` WRITE;
/*!40000 ALTER TABLE `org_member` DISABLE KEYS */;
/*!40000 ALTER TABLE `org_member` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `org_member_apply`
--

DROP TABLE IF EXISTS `org_member_apply`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `org_member_apply` (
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
  PRIMARY KEY (`id`),
  KEY `idx_unit_status` (`unit_id`,`status`),
  KEY `idx_student` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='入社/任职申请';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `org_member_apply`
--

LOCK TABLES `org_member_apply` WRITE;
/*!40000 ALTER TABLE `org_member_apply` DISABLE KEYS */;
/*!40000 ALTER TABLE `org_member_apply` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `org_unit`
--

DROP TABLE IF EXISTS `org_unit`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `org_unit` (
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
  `uk_unit_code_active` varchar(100) GENERATED ALWAYS AS (if((`deleted` = 0),`unit_code`,NULL)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_unit_code_active` (`uk_unit_code_active`),
  KEY `idx_parent` (`parent_id`),
  KEY `idx_college` (`college_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生组织（社团/学生会）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `org_unit`
--

LOCK TABLES `org_unit` WRITE;
/*!40000 ALTER TABLE `org_unit` DISABLE KEYS */;
/*!40000 ALTER TABLE `org_unit` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `party_dev_material`
--

DROP TABLE IF EXISTS `party_dev_material`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `party_dev_material` (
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
  PRIMARY KEY (`id`),
  KEY `idx_profile_step` (`profile_id`,`step_id`),
  KEY `idx_audit` (`audit_status`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='入党发展材料（图片登记，第 49 课）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `party_dev_material`
--

LOCK TABLES `party_dev_material` WRITE;
/*!40000 ALTER TABLE `party_dev_material` DISABLE KEYS */;
INSERT INTO `party_dev_material` VALUES (1,3,101,'入党申请书','入党申请书','/api-dev/file/view/2026/10/f52f4b65554440108c7400e9c2dadbd2.png',1,17,'2026-10-22 20:14:46',NULL,16,0,'2026-10-22 20:14:14'),(2,3,102,'谈话','谈话','/api-dev/file/view/2026/10/fdeca6e0ac3943dbba159e92f71bd8c7.png',1,17,'2026-10-22 20:14:50',NULL,16,0,'2026-10-22 20:14:17'),(3,3,103,'入党申请人公示','入党申请人公示','/api-dev/file/view/2026/10/aaea625e98814882865eddc7c66c3d02.png',1,17,'2026-10-22 20:14:53',NULL,16,0,'2026-10-22 20:14:20');
/*!40000 ALTER TABLE `party_dev_material` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `party_dev_step`
--

DROP TABLE IF EXISTS `party_dev_step`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `party_dev_step` (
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='入党发展步骤字典（第 49 课）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `party_dev_step`
--

LOCK TABLES `party_dev_step` WRITE;
/*!40000 ALTER TABLE `party_dev_step` DISABLE KEYS */;
INSERT INTO `party_dev_step` VALUES (101,1,'入党申请书',1,1,NULL,0,'2026-10-22 20:04:39'),(102,1,'谈话',2,1,'递交入党申请书后一个月内完成谈话',0,'2026-10-22 20:04:39'),(103,1,'入党申请人公示',3,1,NULL,0,'2026-10-22 20:04:39'),(111,2,'双推会（党员推荐+群众推优）',2,1,NULL,0,'2026-10-22 20:04:39'),(112,2,'群众推优报告单',3,1,NULL,0,'2026-10-22 20:04:39'),(113,2,'拟吸收入党积极分子公示',4,1,NULL,0,'2026-10-22 20:04:39'),(114,2,'支委会研究确定入党积极分子',5,1,'支委会召开时间即确定积极分子时间',0,'2026-10-22 20:04:39'),(115,2,'积极分子备案报告',6,1,NULL,0,'2026-10-22 20:04:39'),(116,2,'积极分子备案批复',7,1,NULL,0,'2026-10-22 20:04:39'),(117,2,'指定培养联系人',8,1,NULL,0,'2026-10-22 20:04:39'),(118,2,'入党积极分子的培养考察',9,1,'含参加基层党校培训等；培养考察满1年后方可确定发展对象',0,'2026-10-22 20:04:39'),(120,3,'发展对象座谈会',1,1,NULL,0,'2026-10-22 20:04:39'),(121,3,'支委会讨论确定发展对象',2,1,NULL,0,'2026-10-22 20:04:39'),(122,3,'发展对象备案',3,1,NULL,0,'2026-10-22 20:04:39'),(123,3,'发展对象党委批复',4,1,'批复时间即确定发展对象时间',0,'2026-10-22 20:04:39'),(124,3,'确定入党介绍人',5,1,NULL,0,'2026-10-22 20:04:39'),(125,3,'写自传',6,1,'确定发展对象之后、政审之前',0,'2026-10-22 20:04:39'),(126,3,'函调政审',7,1,NULL,0,'2026-10-22 20:04:39'),(127,3,'发展对象公示',8,1,NULL,0,'2026-10-22 20:04:39'),(128,3,'政审综合报告',9,1,NULL,0,'2026-10-22 20:04:39'),(129,3,'集中培训',10,1,NULL,0,'2026-10-22 20:04:39'),(130,4,'支委会审查',1,1,NULL,0,'2026-10-22 20:04:39'),(131,4,'拟吸收预备党员的公示',2,1,NULL,0,'2026-10-22 20:04:39'),(132,4,'公示结果报告单',3,1,NULL,0,'2026-10-22 20:04:39'),(133,4,'预备预审请示',4,1,NULL,0,'2026-10-22 20:04:39'),(134,4,'预备预审意见',5,1,NULL,0,'2026-10-22 20:04:39'),(135,4,'写入党志愿书',6,1,NULL,0,'2026-10-22 20:04:39'),(136,4,'吸收预备党员支部党员大会',7,1,NULL,0,'2026-10-22 20:04:39'),(137,4,'宣誓',8,1,NULL,0,'2026-10-22 20:04:39'),(140,5,'预备期',1,0,'预备期一年，期满方可申请转正',0,'2026-10-22 20:04:39'),(141,5,'延长预备期',2,0,'可选：发生延长情况时上传决议材料',0,'2026-10-22 20:04:39'),(142,5,'继续教育考察',3,0,'有继续考察安排时上传',0,'2026-10-22 20:04:39'),(143,5,'转正申请书',4,1,NULL,0,'2026-10-22 20:04:39'),(144,5,'政审考察期内预备党员的情况',5,1,NULL,0,'2026-10-22 20:04:39'),(145,5,'支委会提前讨论党员转正情况',6,1,NULL,0,'2026-10-22 20:04:39'),(146,5,'转正公示',7,1,NULL,0,'2026-10-22 20:04:39'),(147,5,'预备党员转正支部党员大会',8,1,NULL,0,'2026-10-22 20:04:39'),(148,5,'党委审批',9,1,'批复日期即转正为正式党员日期',0,'2026-10-22 20:04:39');
/*!40000 ALTER TABLE `party_dev_step` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `party_process`
--

DROP TABLE IF EXISTS `party_process`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `party_process` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint NOT NULL COMMENT '学生档案ID（→stu_student.id）',
  `stage` tinyint NOT NULL COMMENT '阶段：1入党申请人 2积极分子 3发展对象 4预备党员 5正式党员',
  `stage_status` tinyint NOT NULL DEFAULT '0' COMMENT '阶段状态：0进行中 1已完成',
  `enter_date` date DEFAULT NULL COMMENT '进入本阶段的日期',
  `complete_date` date DEFAULT NULL COMMENT '完成日期（完成时回填）',
  `approver_id` bigint DEFAULT NULL COMMENT '操作人ID（→sys_user.id）',
  `opinion` varchar(500) DEFAULT NULL COMMENT '阶段意见',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_student_status` (`student_id`,`stage_status`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='入党流程推进记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `party_process`
--

LOCK TABLES `party_process` WRITE;
/*!40000 ALTER TABLE `party_process` DISABLE KEYS */;
INSERT INTO `party_process` VALUES (1,12,1,2,'2026-10-22','2026-10-22',17,NULL,'2026-10-22 19:59:06'),(2,12,2,0,'2026-10-22',NULL,NULL,NULL,'2026-10-22 20:14:57');
/*!40000 ALTER TABLE `party_process` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `party_profile`
--

DROP TABLE IF EXISTS `party_profile`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `party_profile` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `student_id` bigint DEFAULT NULL COMMENT '学生档案ID（→stu_student.id；教师档案为 NULL）',
  `person_type` tinyint NOT NULL DEFAULT '2' COMMENT '人员类型：1教师 2学生',
  `user_id` bigint DEFAULT NULL COMMENT '登录账号ID（→sys_user.id；教师档案必填）',
  `profile_type` tinyint NOT NULL DEFAULT '1' COMMENT '档案类型：1入党流程（第 58 课起唯一；2预备党员为存量废弃值）',
  `current_stage` tinyint DEFAULT NULL COMMENT '教师档案起始/当前阶段（1~6；学生档案走 party_process）',
  `branch_name` varchar(100) DEFAULT NULL COMMENT '所在支部，如 计算机学院学生第一党支部',
  `join_date` date DEFAULT NULL COMMENT '入团/入党日期',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `uk_student_active` varchar(64) GENERATED ALWAYS AS (if(((`deleted` = 0) and (`student_id` is not null)),concat(`student_id`,_utf8mb4'-',`profile_type`),NULL)) VIRTUAL,
  `uk_user_active` bigint GENERATED ALWAYS AS (if((`deleted` = 0),`user_id`,NULL)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_active` (`uk_student_active`),
  UNIQUE KEY `uk_user_active` (`uk_user_active`)
) ENGINE=InnoDB AUTO_INCREMENT=10 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='党团员档案表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `party_profile`
--

LOCK TABLES `party_profile` WRITE;
/*!40000 ALTER TABLE `party_profile` DISABLE KEYS */;
INSERT INTO `party_profile` (`id`, `student_id`, `person_type`, `user_id`, `profile_type`, `current_stage`, `branch_name`, `join_date`, `remark`, `deleted`, `create_time`) VALUES (3,12,2,NULL,1,NULL,'信息学院第三党支部',NULL,NULL,0,'2026-10-22 19:59:06'),(5,NULL,1,17,1,6,'信息学院第三党支部',NULL,NULL,1,'2026-10-22 20:15:29'),(6,NULL,1,17,1,1,'信息学院第三党支部',NULL,NULL,0,'2026-10-22 20:18:31');
/*!40000 ALTER TABLE `party_profile` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `stu_profile_change`
--

DROP TABLE IF EXISTS `stu_profile_change`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `stu_profile_change` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `student_id` bigint NOT NULL,
  `name` varchar(50) DEFAULT NULL,
  `gender` tinyint DEFAULT NULL,
  `birth_date` date DEFAULT NULL,
  `id_card` varchar(18) DEFAULT NULL,
  `phone` varchar(20) DEFAULT NULL,
  `email` varchar(100) DEFAULT NULL,
  `native_place` varchar(100) DEFAULT NULL,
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
  `status` tinyint NOT NULL DEFAULT '0',
  `reviewer_id` bigint DEFAULT NULL,
  `review_remark` varchar(255) DEFAULT NULL,
  `submit_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `review_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_profile_change_student` (`student_id`,`status`),
  KEY `idx_profile_change_status` (`status`,`submit_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生个人信息变更申请';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `stu_profile_change`
--

LOCK TABLES `stu_profile_change` WRITE;
/*!40000 ALTER TABLE `stu_profile_change` DISABLE KEYS */;
/*!40000 ALTER TABLE `stu_profile_change` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `stu_student`
--

DROP TABLE IF EXISTS `stu_student`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `stu_student` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '登录账号ID（→sys_user.id，一学生一账号）',
  `name` varchar(50) NOT NULL COMMENT '姓名',
  `gender` tinyint NOT NULL DEFAULT '0' COMMENT '性别：0未知 1男 2女',
  `birth_date` date DEFAULT NULL COMMENT '出生日期',
  `id_card` varchar(18) DEFAULT NULL COMMENT '身份证号（接口输出脱敏）',
  `phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
  `native_place` varchar(100) DEFAULT NULL COMMENT '籍贯',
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
  `class_id` bigint DEFAULT NULL COMMENT '所在班级（→edu_class.id；NULL=未分班）',
  `enroll_year` varchar(10) DEFAULT NULL COMMENT '入学年份，如 2024',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '学籍状态：0在读 1休学 2退学 3毕业 4入伍保留学籍',
  `dorm_building` varchar(50) DEFAULT NULL COMMENT '宿舍楼',
  `dorm_room` varchar(50) DEFAULT NULL COMMENT '宿舍号',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id` (`user_id`),
  KEY `idx_class` (`class_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB AUTO_INCREMENT=64 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生档案表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `stu_student`
--

LOCK TABLES `stu_student` WRITE;
/*!40000 ALTER TABLE `stu_student` DISABLE KEYS */;
INSERT INTO `stu_student` VALUES (12,16,'张三',1,NULL,'370102200601011234','13800000000','山东济南',NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,1,'2024',0,NULL,NULL,0,'2026-10-22 16:24:15');
/*!40000 ALTER TABLE `stu_student` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_config`
--

DROP TABLE IF EXISTS `sys_config`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `config_key` varchar(50) NOT NULL COMMENT '参数键（唯一），如 system.name',
  `config_value` varchar(500) DEFAULT NULL COMMENT '参数值',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_key` (`config_key`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统参数表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_config`
--

LOCK TABLES `sys_config` WRITE;
/*!40000 ALTER TABLE `sys_config` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_config` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_dict_data`
--

DROP TABLE IF EXISTS `sys_dict_data`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_dict_data` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `dict_code` varchar(50) NOT NULL COMMENT '所属类型编码（关联 sys_dict_type.dict_code）',
  `dict_label` varchar(100) NOT NULL COMMENT '展示标签（如 男）',
  `dict_value` varchar(100) NOT NULL COMMENT '存储值（如 0、1）',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_code_value` (`dict_code`,`dict_value`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典数据表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_dict_data`
--

LOCK TABLES `sys_dict_data` WRITE;
/*!40000 ALTER TABLE `sys_dict_data` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_dict_data` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_dict_type`
--

DROP TABLE IF EXISTS `sys_dict_type`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_dict_type` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `dict_code` varchar(50) NOT NULL COMMENT '字典类型编码（如 gender、leave_type）',
  `dict_name` varchar(100) NOT NULL COMMENT '类型名称（如 性别）',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_code` (`dict_code`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典类型表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_dict_type`
--

LOCK TABLES `sys_dict_type` WRITE;
/*!40000 ALTER TABLE `sys_dict_type` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_dict_type` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_menu`
--

DROP TABLE IF EXISTS `sys_menu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_menu` (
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
) ENGINE=InnoDB AUTO_INCREMENT=139 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='菜单权限表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_menu`
--

LOCK TABLES `sys_menu` WRITE;
/*!40000 ALTER TABLE `sys_menu` DISABLE KEYS */;
INSERT INTO `sys_menu` VALUES (1,0,'系统管理','D','/system',NULL,1,0,'2026-10-22 14:30:44'),(2,1,'用户管理','C','/system/user','system:user:list',1,0,'2026-10-22 14:30:44'),(3,1,'角色管理','C','/system/role','system:role:list',2,0,'2026-10-22 14:30:44'),(4,2,'用户新增','F',NULL,'system:user:add',1,0,'2026-10-22 14:30:44'),(5,2,'用户删除','F',NULL,'system:user:delete',2,0,'2026-10-22 14:30:44'),(6,3,'角色新增','F',NULL,'system:role:add',1,0,'2026-10-22 14:30:44'),(7,3,'角色删除','F',NULL,'system:role:delete',2,0,'2026-10-22 14:30:44'),(11,2,'用户修改','F',NULL,'system:user:update',4,0,'2026-10-22 14:30:44'),(12,1,'字典管理','C','/system/dict','system:dict:list',3,0,'2026-10-22 14:30:44'),(13,12,'字典新增','F',NULL,'system:dict:add',1,0,'2026-10-22 14:30:44'),(14,12,'字典修改','F',NULL,'system:dict:update',2,0,'2026-10-22 14:30:44'),(15,12,'字典删除','F',NULL,'system:dict:delete',3,0,'2026-10-22 14:30:44'),(16,1,'参数管理','C','/system/config','system:config:list',4,0,'2026-10-22 14:30:44'),(17,16,'参数新增','F',NULL,'system:config:add',1,0,'2026-10-22 14:30:44'),(18,16,'参数修改','F',NULL,'system:config:update',2,0,'2026-10-22 14:30:44'),(19,16,'参数删除','F',NULL,'system:config:delete',3,0,'2026-10-22 14:30:44'),(20,1,'日志管理','C','/system/log','system:operlog:list',5,0,'2026-10-22 14:30:44'),(21,1,'学院管理','C','/system/college','system:college:list',6,0,'2026-10-22 14:30:44'),(22,21,'学院新增','F',NULL,'system:college:add',1,0,'2026-10-22 14:30:44'),(23,21,'学院修改','F',NULL,'system:college:update',2,0,'2026-10-22 14:30:44'),(24,21,'学院删除','F',NULL,'system:college:delete',3,0,'2026-10-22 14:30:44'),(25,1,'专业管理','C','/system/major','system:major:list',7,0,'2026-10-22 14:30:44'),(26,25,'专业新增','F',NULL,'system:major:add',1,0,'2026-10-22 14:30:44'),(27,25,'专业修改','F',NULL,'system:major:update',2,0,'2026-10-22 14:30:44'),(28,25,'专业删除','F',NULL,'system:major:delete',3,0,'2026-10-22 14:30:44'),(29,1,'班级管理','C','/system/class','system:class:list',8,0,'2026-10-22 14:30:44'),(30,29,'班级新增','F',NULL,'system:class:add',1,0,'2026-10-22 14:30:44'),(31,29,'班级修改','F',NULL,'system:class:update',2,0,'2026-10-22 14:30:44'),(32,29,'班级删除','F',NULL,'system:class:delete',3,0,'2026-10-22 14:30:44'),(33,1,'学生管理','C','/system/student','system:student:list',9,0,'2026-10-22 14:30:44'),(34,33,'学生新增','F',NULL,'system:student:add',1,0,'2026-10-22 14:30:44'),(35,33,'学生修改','F',NULL,'system:student:update',2,0,'2026-10-22 14:30:44'),(36,33,'学生删除','F',NULL,'system:student:delete',3,0,'2026-10-22 14:30:44'),(37,0,'请假管理','C','/leave','leave:apply',2,0,'2026-10-22 14:30:44'),(38,37,'请假审批','F',NULL,'leave:approve',1,0,'2026-10-22 14:30:44'),(39,0,'违纪管理','C','/disc','disc:case:list',3,0,'2026-10-22 14:30:44'),(40,39,'事件登记','F',NULL,'disc:case:add',1,0,'2026-10-22 14:30:44'),(41,39,'处分决定','F',NULL,'disc:decision:add',2,0,'2026-10-22 14:30:44'),(42,39,'申诉提交','F',NULL,'disc:appeal:add',3,0,'2026-10-22 14:30:44'),(43,39,'解除审批','F',NULL,'disc:remove:approve',4,0,'2026-10-22 14:30:44'),(44,39,'解除申请','F',NULL,'disc:remove:add',5,0,'2026-10-22 14:30:44'),(45,39,'申诉处理','F',NULL,'disc:appeal:handle',6,0,'2026-10-22 14:30:44'),(46,0,'资助管理','C','/aid','aid:fund:list',4,0,'2026-10-22 14:30:44'),(47,46,'项目新增','F',NULL,'aid:fund:add',1,0,'2026-10-22 14:30:44'),(48,46,'项目编辑','F',NULL,'aid:fund:update',2,0,'2026-10-22 14:30:44'),(49,46,'项目删除','F',NULL,'aid:fund:delete',3,0,'2026-10-22 14:30:44'),(50,46,'项目操作','F',NULL,'aid:fund:operate',4,0,'2026-10-22 14:30:44'),(51,46,'认定申请','F',NULL,'aid:difficulty:apply',5,0,'2026-10-22 14:30:44'),(52,46,'认定列表','F',NULL,'aid:difficulty:list',6,0,'2026-10-22 14:30:44'),(53,46,'资助申请','F',NULL,'aid:apply:apply',7,0,'2026-10-22 14:30:44'),(54,46,'申请列表','F',NULL,'aid:apply:list',8,0,'2026-10-22 14:30:44'),(55,46,'资助评审','F',NULL,'aid:review:add',9,0,'2026-10-22 14:30:44'),(56,0,'党员管理','C','/party','party:profile:list',5,0,'2026-10-22 14:30:44'),(57,56,'档案管理','F',NULL,'party:profile:add',1,0,'2026-10-22 14:30:44'),(58,56,'流程推进','F',NULL,'party:process:advance',2,0,'2026-10-22 14:30:44'),(59,0,'综合素质测评','C','/assess','assess:scheme:list',6,0,'2026-10-22 14:30:44'),(60,59,'方案管理','F',NULL,'assess:scheme:manage',1,0,'2026-10-22 14:30:44'),(61,59,'指标维护','F',NULL,'assess:indicator:manage',2,0,'2026-10-22 14:30:44'),(62,59,'打分录入','F',NULL,'assess:record:add',3,0,'2026-10-22 14:30:44'),(63,59,'结果查询','F',NULL,'assess:result:list',4,0,'2026-10-22 14:30:44'),(64,59,'结果发布','F',NULL,'assess:result:publish',5,0,'2026-10-22 14:30:44'),(65,0,'评奖评优','C','/award','award:item:list',7,0,'2026-10-22 14:30:44'),(66,65,'奖项管理','F',NULL,'award:item:manage',1,0,'2026-10-22 14:30:44'),(67,65,'申请推荐','F',NULL,'award:apply:add',2,0,'2026-10-22 14:30:44'),(68,65,'审核','F',NULL,'award:review:handle',3,0,'2026-10-22 14:30:44'),(69,65,'结果查询','F',NULL,'award:result:list',4,0,'2026-10-22 14:30:44'),(70,65,'结果发布','F',NULL,'award:result:publish',5,0,'2026-10-22 14:30:44'),(71,0,'危机处理','C','/crisis','crisis:incident:list',8,0,'2026-10-22 14:30:45'),(72,71,'事件上报','F',NULL,'crisis:incident:add',1,0,'2026-10-22 14:30:45'),(73,71,'处置记录','F',NULL,'crisis:action:add',2,0,'2026-10-22 14:30:45'),(74,71,'处置流转','F',NULL,'crisis:incident:handle',3,0,'2026-10-22 14:30:45'),(75,71,'总结复盘','F',NULL,'crisis:summary:add',4,0,'2026-10-22 14:30:45'),(76,71,'统计分析','F',NULL,'crisis:incident:stats',5,0,'2026-10-22 14:30:45'),(77,3,'角色修改','F',NULL,'system:role:update',3,0,'2026-10-22 14:30:45'),(78,3,'分配菜单','F',NULL,'system:role:assign',4,0,'2026-10-22 14:30:45'),(79,2,'分配角色','F',NULL,'system:user:assign',3,0,'2026-10-22 14:30:45'),(80,56,'编辑档案','F',NULL,'party:profile:update',3,0,'2026-10-22 14:30:51'),(81,56,'删除档案','F',NULL,'party:profile:delete',4,0,'2026-10-22 14:30:51'),(82,0,'活动管理','C','/activity','activity:list',6,0,'2026-10-22 14:30:53'),(83,82,'活动维护','F',NULL,'activity:manage',1,0,'2026-10-22 14:30:53'),(84,82,'报名名单','F',NULL,'activity:signup:list',2,0,'2026-10-22 14:30:53'),(85,0,'我的活动','C','/my-activity','activity:signup',7,0,'2026-10-22 14:30:53'),(86,0,'社团学生会管理','C','/org','org:list',8,0,'2026-10-22 14:30:54'),(87,86,'组织维护','F',NULL,'org:manage',1,0,'2026-10-22 14:30:54'),(88,86,'成员名单','F',NULL,'org:member:list',2,0,'2026-10-22 14:30:54'),(89,86,'成员维护','F',NULL,'org:member:manage',3,0,'2026-10-22 14:30:54'),(90,0,'我的组织','C','/my-org','org:my',9,0,'2026-10-22 14:30:54'),(91,86,'组织申请','F',NULL,'org:apply',4,0,'2026-10-22 14:30:54'),(92,86,'组织审批','F',NULL,'org:approve',5,0,'2026-10-22 14:30:54'),(93,0,'重点关注','C','/keyed','keyed:case:list',10,0,'2026-10-22 14:30:58'),(94,93,'建档','F',NULL,'keyed:case:add',1,0,'2026-10-22 14:30:58'),(95,93,'编辑','F',NULL,'keyed:case:update',2,0,'2026-10-22 14:30:58'),(96,93,'解除','F',NULL,'keyed:case:resolve',3,0,'2026-10-22 14:30:58'),(97,93,'跟踪记录','F',NULL,'keyed:record:add',4,0,'2026-10-22 14:30:58'),(98,93,'删除','F',NULL,'keyed:case:delete',5,0,'2026-10-22 14:30:58'),(99,0,'征兵入伍','C','/enlist','enlist:apply',11,0,'2026-10-22 14:30:58'),(100,0,'征兵管理','C','/enlist-admin','enlist:record:list',12,0,'2026-10-22 14:30:58'),(101,100,'初审','F',NULL,'enlist:record:confirm',1,0,'2026-10-22 14:30:58'),(102,100,'终审/驳回','F',NULL,'enlist:record:audit',2,0,'2026-10-22 14:30:58'),(103,100,'标记入伍','F',NULL,'enlist:record:complete',3,0,'2026-10-22 14:30:58'),(104,0,'媒体宣传','C','/media','media:article:list',13,0,'2026-10-22 14:30:58'),(106,104,'登记作品','F',NULL,'media:article:add',1,0,'2026-10-22 14:30:58'),(107,104,'编辑作品','F',NULL,'media:article:edit',2,0,'2026-10-22 14:30:58'),(108,104,'删除作品','F',NULL,'media:article:delete',3,0,'2026-10-22 14:30:58'),(109,0,'就业升学填报','C','/employment','employment:fill',15,0,'2026-10-22 14:30:58'),(110,0,'就业升学管理','C','/employment-admin','employment:list',16,0,'2026-10-22 14:30:58'),(111,110,'确认','F',NULL,'employment:confirm',1,0,'2026-10-22 14:30:58'),(112,104,'平台查看','F',NULL,'media:platform:list',4,0,'2026-10-22 14:30:59'),(113,0,'公告通知','C','/notice','notice:list',17,0,'2026-10-22 14:30:59'),(114,113,'公告管理','F',NULL,'notice:manage',1,0,'2026-10-22 14:30:59'),(115,104,'平台删除','F',NULL,'media:platform:delete',7,0,'2026-10-22 14:30:59'),(116,104,'平台新增','F',NULL,'media:platform:add',5,0,'2026-10-22 14:30:59'),(117,104,'平台编辑','F',NULL,'media:platform:edit',6,0,'2026-10-22 14:30:59'),(119,0,'我的入党','C','/my-party','party:my:develop',6,0,'2026-10-22 14:30:59'),(121,56,'材料上传','F',NULL,'party:material:add',10,0,'2026-10-22 14:30:59'),(122,56,'材料编辑','F',NULL,'party:material:edit',11,0,'2026-10-22 14:30:59'),(123,56,'材料删除','F',NULL,'party:material:delete',12,0,'2026-10-22 14:30:59'),(124,56,'材料审核','F',NULL,'party:material:audit',13,0,'2026-10-22 14:30:59'),(125,119,'提交阶段审核','F',NULL,'party:process:apply',1,0,'2026-10-22 14:30:59'),(126,119,'递交入党申请书','F',NULL,'party:apply:submit',2,0,'2026-10-22 14:30:59'),(127,1,'教师管理','C','/teacher','system:teacher:list',10,0,'2026-10-22 14:30:59'),(128,127,'教师新增','F',NULL,'system:teacher:add',1,0,'2026-10-22 14:30:59'),(129,127,'教师编辑','F',NULL,'system:teacher:update',2,0,'2026-10-22 14:30:59'),(130,127,'教师删除','F',NULL,'system:teacher:delete',3,0,'2026-10-22 14:30:59'),(131,127,'教师导入','F',NULL,'system:teacher:import',4,0,'2026-10-22 14:30:59'),(132,127,'教师导出','F',NULL,'system:teacher:export',5,0,'2026-10-22 14:30:59'),(133,1,'公寓管理','C','/apartment','apartment:list',11,0,'2026-10-22 14:30:59'),(134,133,'公寓维护','F',NULL,'apartment:manage',1,0,'2026-10-22 14:30:59'),(135,133,'入住办理','F',NULL,'apartment:assign',2,0,'2026-10-22 14:30:59'),(136,1,'活动PU档位','C','/pu-role','activity:pu:role',20,0,'2026-10-22 16:16:42'),(138,59,'结果导出','F',NULL,'assess:result:export',6,0,'2026-10-25 18:03:13');
/*!40000 ALTER TABLE `sys_menu` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_message`
--

DROP TABLE IF EXISTS `sys_message`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_message` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '接收人ID（→sys_user.id）',
  `title` varchar(100) NOT NULL COMMENT '标题',
  `content` varchar(500) DEFAULT NULL COMMENT '内容',
  `is_read` tinyint NOT NULL DEFAULT '0' COMMENT '是否已读：0未读 1已读',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_read` (`user_id`,`is_read`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内消息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_message`
--

LOCK TABLES `sys_message` WRITE;
/*!40000 ALTER TABLE `sys_message` DISABLE KEYS */;
INSERT INTO `sys_message` VALUES (1,16,'入党流程推进','你已进入第 2 阶段：入党积极分子的确定和培养教育',1,'2026-10-22 20:14:57');
/*!40000 ALTER TABLE `sys_message` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_notice`
--

DROP TABLE IF EXISTS `sys_notice`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_notice` (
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
  PRIMARY KEY (`id`),
  KEY `idx_college` (`college_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='公告通知';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_notice`
--

LOCK TABLES `sys_notice` WRITE;
/*!40000 ALTER TABLE `sys_notice` DISABLE KEYS */;
INSERT INTO `sys_notice` VALUES (9,'123','123',1,1,1,NULL,'2026-10-24 16:40:43',0,'2026-10-24 16:40:43'),(10,'testFile','TestFile',1,1,1,NULL,'2026-10-24 16:45:03',0,'2026-10-24 16:45:03'),(11,'IT001','123',1,1,17,1,'2026-10-24 16:46:49',0,'2026-10-24 16:46:49');
/*!40000 ALTER TABLE `sys_notice` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_notice_attachment`
--

DROP TABLE IF EXISTS `sys_notice_attachment`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_notice_attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `notice_id` bigint NOT NULL COMMENT '公告 ID（sys_notice.id）',
  `file_name` varchar(200) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '原始文件名（仅展示与下载名）',
  `file_url` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '访问地址',
  `file_size` bigint NOT NULL DEFAULT '0' COMMENT '文件大小（字节）',
  `sort_no` int NOT NULL DEFAULT '0' COMMENT '展示顺序',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_notice` (`notice_id`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='公告附件';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_notice_attachment`
--

LOCK TABLES `sys_notice_attachment` WRITE;
/*!40000 ALTER TABLE `sys_notice_attachment` DISABLE KEYS */;
INSERT INTO `sys_notice_attachment` VALUES (5,10,'屏幕截图 2026-10-22 134928.png','/api-dev/file/view/2026/10/38e4b0dabd0843c2a5e5a338345e35a1.png',18064,0,'2026-10-24 16:45:03'),(6,10,'组织架构导入模板.xlsx','/api-dev/file/view/2026/10/ccbc0eaa8d384ddc8e7b701570eab217.xlsx',13804,1,'2026-10-24 16:45:03');
/*!40000 ALTER TABLE `sys_notice_attachment` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_oper_log`
--

DROP TABLE IF EXISTS `sys_oper_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oper_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint DEFAULT NULL COMMENT '操作人ID（未登录如登录动作可为空）',
  `username` varchar(50) DEFAULT NULL COMMENT '操作人账号（冗余存，便于检索）',
  `module` varchar(50) NOT NULL COMMENT '模块名，如 用户管理',
  `action` varchar(100) NOT NULL COMMENT '动作，如 新增用户',
  `method` varchar(200) DEFAULT NULL COMMENT '被调用的类.方法',
  `params` varchar(2000) DEFAULT NULL COMMENT '参数摘要（截断 2000）',
  `ip` varchar(50) DEFAULT NULL COMMENT '来源 IP',
  `result` tinyint NOT NULL DEFAULT '1' COMMENT '结果：1成功 0失败',
  `error_msg` varchar(500) DEFAULT NULL COMMENT '失败原因',
  `cost_time` bigint NOT NULL DEFAULT '0' COMMENT '耗时（毫秒）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=329 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_oper_log`
--

LOCK TABLES `sys_oper_log` WRITE;
/*!40000 ALTER TABLE `sys_oper_log` DISABLE KEYS */;
INSERT INTO `sys_oper_log` VALUES (1,1,'admin','角色管理','彻底删除角色','SysRoleController.deleteHard','[5]','127.0.0.1',1,NULL,9,'2026-10-22 14:32:26'),(2,1,'admin','学院管理','新增学院','EduCollegeController.create','[{\"collegeCode\":\"GSIT\",\"collegeName\":\"信息学院\",\"sort\":null,\"status\":0}]','127.0.0.1',0,'DataIntegrityViolationException',9,'2026-10-22 14:34:57'),(3,1,'admin','学院管理','新增学院','EduCollegeController.create','[{\"collegeCode\":\"GSIT\",\"collegeName\":\"信息学院\",\"sort\":null,\"status\":0}]','127.0.0.1',0,'DataIntegrityViolationException',6,'2026-10-22 14:35:16'),(4,1,'admin','学院管理','新增学院','EduCollegeController.create','[{\"collegeCode\":\"GSIT\",\"collegeName\":\"信息学院\",\"sort\":null,\"status\":0}]','127.0.0.1',0,'DataIntegrityViolationException',4,'2026-10-22 14:35:55'),(5,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,143,'2026-10-22 14:37:28'),(6,1,'admin','学院管理','新增学院','EduCollegeController.create','[{\"collegeCode\":\"GSIT\",\"collegeName\":\"信息学院\",\"sort\":null,\"status\":0}]','127.0.0.1',1,NULL,12,'2026-10-22 14:37:39'),(7,1,'admin','专业管理','新增专业','EduMajorController.create','[{\"collegeId\":1,\"majorCode\":\"310201\",\"majorName\":\"计算机应用工程\",\"sort\":null,\"status\":0}]','127.0.0.1',1,NULL,13,'2026-10-22 14:38:41'),(8,1,'admin','专业管理','新增专业','EduMajorController.create','[{\"collegeId\":1,\"majorCode\":\"310203\",\"majorName\":\"软件工程技术\",\"sort\":null,\"status\":0}]','127.0.0.1',1,NULL,12,'2026-10-22 14:38:58'),(9,1,'admin','专业管理','新增专业','EduMajorController.create','[{\"collegeId\":1,\"majorCode\":\"350103\",\"majorName\":\"数字媒体艺术\",\"sort\":null,\"status\":0}]','127.0.0.1',1,NULL,12,'2026-10-22 14:39:12'),(10,1,'admin','教师管理','批量导入教师','TeacherController.importExcel','[]','127.0.0.1',1,NULL,279,'2026-10-22 14:41:52'),(11,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,138,'2026-10-22 14:45:26'),(12,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,208,'2026-10-22 14:46:37'),(13,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','127.0.0.1',1,NULL,833,'2026-10-22 14:48:36'),(14,1,'admin','班级管理','批量导入','EduClassController.importExcel','[]','127.0.0.1',1,NULL,117,'2026-10-22 14:48:44'),(15,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','127.0.0.1',1,NULL,172,'2026-10-22 14:48:50'),(16,1,'admin','学生档案','编辑学生','StuStudentController.update','[1,{\"birthDate\":null,\"bloodType\":null,\"candidateNo\":null,\"classCode\":null,\"classId\":1,\"contactAddress\":null,\"dormBuilding\":\"\",\"dormRoom\":\"\",\"educationLevel\":null,\"email\":null,\"englishName\":null,\"enrollYear\":\"2024\",\"enrollmentDate\":null,\"enrollmentType\":null,\"formerName\":null,\"gender\":1,\"healthStatus\":null,\"heightCm\":null,\"highSchool\":null,\"homePhone\":null,\"householdAddress\":null,\"idCard\":\"******\",\"maritalStatus\":null,\"name\":\"张三\",\"nationality\":null,\"nativePlace\":\"山东济南\",\"password\":null,\"phone\":\"******\",\"politicalJoinDate\":null,\"politicalStatus\":null,\"postalCode\":null,\"qq\":null,\"religion\":null,\"sourceProvince\":null,\"status\":0,\"studentCategory\":null,\"studentNo\":\"20240001\",\"studyLength\":null,\"weightKg\":null}]','127.0.0.1',1,NULL,27,'2026-10-22 14:49:32'),(17,1,'admin','学生档案','编辑学生','StuStudentController.update','[1,{\"birthDate\":null,\"bloodType\":null,\"candidateNo\":null,\"classCode\":null,\"classId\":1,\"contactAddress\":null,\"dormBuilding\":\"\",\"dormRoom\":\"\",\"educationLevel\":null,\"email\":null,\"englishName\":null,\"enrollYear\":\"2024\",\"enrollmentDate\":null,\"enrollmentType\":null,\"formerName\":null,\"gender\":1,\"healthStatus\":null,\"heightCm\":null,\"highSchool\":null,\"homePhone\":null,\"householdAddress\":null,\"idCard\":\"******\",\"maritalStatus\":null,\"name\":\"张三\",\"nationality\":null,\"nativePlace\":\"山东济南\",\"password\":null,\"phone\":\"******\",\"politicalJoinDate\":null,\"politicalStatus\":null,\"postalCode\":null,\"qq\":null,\"religion\":null,\"sourceProvince\":null,\"status\":0,\"studentCategory\":null,\"studentNo\":\"20240001\",\"studyLength\":null,\"weightKg\":null}]','127.0.0.1',1,NULL,15,'2026-10-22 14:49:50'),(18,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,107,'2026-10-22 14:54:51'),(19,1,'admin','学生档案','编辑学生','StuStudentController.update','[1,{\"birthDate\":null,\"bloodType\":null,\"candidateNo\":null,\"classCode\":null,\"classId\":null,\"contactAddress\":null,\"dormBuilding\":null,\"dormRoom\":\"999\",\"educationLevel\":null,\"email\":null,\"englishName\":null,\"enrollYear\":null,\"enrollmentDate\":null,\"enrollmentType\":null,\"formerName\":null,\"gender\":null,\"healthStatus\":null,\"heightCm\":null,\"highSchool\":null,\"homePhone\":null,\"householdAddress\":null,\"idCard\":null,\"maritalStatus\":null,\"name\":\"ZhangSan\",\"nationality\":null,\"nativePlace\":null,\"password\":null,\"phone\":null,\"politicalJoinDate\":null,\"politicalStatus\":null,\"postalCode\":null,\"qq\":null,\"religion\":null,\"sourceProvince\":null,\"status\":null,\"studentCategory\":null,\"studentNo\":\"20240001\",\"studyLength\":null,\"weightKg\":null}]','0:0:0:0:0:0:0:1',1,NULL,21,'2026-10-22 14:57:44'),(20,1,'admin','学生档案','编辑学生','StuStudentController.update','[1,{\"birthDate\":null,\"bloodType\":null,\"candidateNo\":null,\"classCode\":null,\"classId\":1,\"contactAddress\":null,\"dormBuilding\":\"1号楼\",\"dormRoom\":\"303\",\"educationLevel\":null,\"email\":null,\"englishName\":null,\"enrollYear\":\"2024\",\"enrollmentDate\":null,\"enrollmentType\":null,\"formerName\":null,\"gender\":1,\"healthStatus\":null,\"heightCm\":null,\"highSchool\":null,\"homePhone\":null,\"householdAddress\":null,\"idCard\":\"******\",\"maritalStatus\":null,\"name\":\"张三\",\"nationality\":null,\"nativePlace\":\"山东济南\",\"password\":null,\"phone\":\"******\",\"politicalJoinDate\":null,\"politicalStatus\":null,\"postalCode\":null,\"qq\":null,\"religion\":null,\"sourceProvince\":null,\"status\":0,\"studentCategory\":null,\"studentNo\":\"20240001\",\"studyLength\":null,\"weightKg\":null}]','0:0:0:0:0:0:0:1',1,NULL,24,'2026-10-22 14:58:58'),(21,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,144,'2026-10-22 15:13:48'),(22,1,'admin','学生档案','编辑学生','StuStudentController.update','[1,{\"birthDate\":null,\"bloodType\":null,\"candidateNo\":null,\"classCode\":null,\"classId\":1,\"contactAddress\":null,\"dormBuilding\":\"1号楼\",\"dormRoom\":\"777\",\"educationLevel\":null,\"email\":null,\"englishName\":null,\"enrollYear\":\"2024\",\"enrollmentDate\":null,\"enrollmentType\":null,\"formerName\":null,\"gender\":1,\"healthStatus\":null,\"heightCm\":null,\"highSchool\":null,\"homePhone\":null,\"householdAddress\":null,\"idCard\":\"******\",\"maritalStatus\":null,\"name\":\"张三\",\"nationality\":null,\"nativePlace\":\"山东济南\",\"password\":null,\"phone\":\"******\",\"politicalJoinDate\":null,\"politicalStatus\":null,\"postalCode\":null,\"qq\":null,\"religion\":null,\"sourceProvince\":null,\"status\":0,\"studentCategory\":null,\"studentNo\":\"20240001\",\"studyLength\":null,\"weightKg\":null}]','127.0.0.1',1,NULL,17,'2026-10-22 15:13:53'),(23,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,182,'2026-10-22 15:14:44'),(24,1,'admin','学生档案','编辑学生','StuStudentController.update','[1,{\"birthDate\":\"2006-01-02\",\"bloodType\":\"A\",\"candidateNo\":\"1234567890\",\"classCode\":null,\"classId\":1,\"contactAddress\":\"addr-contact\",\"dormBuilding\":\"1号楼\",\"dormRoom\":\"302\",\"educationLevel\":\"本科\",\"email\":\"test@example.com\",\"englishName\":\"ZhangSan\",\"enrollYear\":\"2024\",\"enrollmentDate\":\"2024-09-01\",\"enrollmentType\":\"高考\",\"formerName\":\"ZengYong\",\"gender\":1,\"healthStatus\":\"良好\",\"heightCm\":175,\"highSchool\":\"济南一中\",\"homePhone\":\"0531-1234567\",\"householdAddress\":\"addr-household\",\"idCard\":\"******\",\"maritalStatus\":\"未婚\",\"name\":\"张三\",\"nationality\":\"Han\",\"nativePlace\":\"山东济南\",\"password\":null,\"phone\":\"******\",\"politicalJoinDate\":\"2020-05-04\",\"politicalStatus\":\"群众\",\"postalCode\":\"250000\",\"qq\":\"123456\",\"religion\":\"无\",\"sourceProvince\":\"山东\",\"status\":0,\"studentCategory\":\"本科\",\"studentNo\":\"20240001\",\"studyLength\":\"4\",\"weightKg\":65}]','127.0.0.1',1,NULL,37,'2026-10-22 15:14:49'),(25,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,102,'2026-10-22 15:20:59'),(26,1,'admin','学生档案','编辑学生','StuStudentController.update','[1,{\"birthDate\":null,\"bloodType\":null,\"candidateNo\":null,\"classCode\":null,\"classId\":null,\"contactAddress\":null,\"dormBuilding\":null,\"dormRoom\":null,\"educationLevel\":null,\"email\":null,\"englishName\":null,\"enrollYear\":null,\"enrollmentDate\":null,\"enrollmentType\":null,\"formerName\":null,\"gender\":null,\"healthStatus\":null,\"heightCm\":null,\"highSchool\":null,\"homePhone\":null,\"householdAddress\":null,\"idCard\":null,\"maritalStatus\":null,\"name\":\"张三\",\"nationality\":null,\"nativePlace\":null,\"password\":null,\"phone\":null,\"politicalJoinDate\":null,\"politicalStatus\":null,\"postalCode\":null,\"qq\":null,\"religion\":null,\"sourceProvince\":null,\"status\":null,\"studentCategory\":null,\"studentNo\":\"20240001\",\"studyLength\":null,\"weightKg\":null}]','0:0:0:0:0:0:0:1',1,NULL,18,'2026-10-22 15:21:32'),(27,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,106,'2026-10-22 15:31:39'),(28,1,'admin','学生档案','编辑学生','StuStudentController.update','[1,{\"birthDate\":null,\"bloodType\":\"\",\"candidateNo\":\"\",\"classCode\":null,\"classId\":1,\"contactAddress\":\"\",\"dormBuilding\":\"\",\"dormRoom\":\"\",\"educationLevel\":\"\",\"email\":\"\",\"englishName\":\"\",\"enrollYear\":\"\",\"enrollmentDate\":null,\"enrollmentType\":\"\",\"formerName\":\"\",\"gender\":1,\"healthStatus\":\"\",\"heightCm\":null,\"highSchool\":\"\",\"homePhone\":\"\",\"householdAddress\":\"\",\"idCard\":\"******\",\"maritalStatus\":\"\",\"name\":\"张三\",\"nationality\":\"\",\"nativePlace\":\"\",\"password\":null,\"phone\":\"******\",\"politicalJoinDate\":null,\"politicalStatus\":\"\",\"postalCode\":\"\",\"qq\":\"\",\"religion\":\"\",\"sourceProvince\":\"\",\"status\":0,\"studentCategory\":\"\",\"studentNo\":\"20240001\",\"studyLength\":\"\",\"weightKg\":null}]','0:0:0:0:0:0:0:1',1,NULL,34,'2026-10-22 15:31:39'),(29,1,'admin','学生档案','编辑学生','StuStudentController.update','[1,{\"birthDate\":null,\"bloodType\":null,\"candidateNo\":null,\"classCode\":null,\"classId\":null,\"contactAddress\":null,\"dormBuilding\":null,\"dormRoom\":null,\"educationLevel\":null,\"email\":null,\"englishName\":null,\"enrollYear\":null,\"enrollmentDate\":null,\"enrollmentType\":null,\"formerName\":null,\"gender\":null,\"healthStatus\":null,\"heightCm\":null,\"highSchool\":null,\"homePhone\":null,\"householdAddress\":null,\"idCard\":null,\"maritalStatus\":null,\"name\":\"张三\",\"nationality\":null,\"nativePlace\":null,\"password\":null,\"phone\":null,\"politicalJoinDate\":null,\"politicalStatus\":null,\"postalCode\":null,\"qq\":null,\"religion\":null,\"sourceProvince\":null,\"status\":0,\"studentCategory\":null,\"studentNo\":\"20240001\",\"studyLength\":null,\"weightKg\":null}]','0:0:0:0:0:0:0:1',1,NULL,13,'2026-10-22 15:32:48'),(30,1,'admin','学生档案','编辑学生','StuStudentController.update','[1,{\"birthDate\":null,\"bloodType\":\"\",\"candidateNo\":\"\",\"classCode\":null,\"classId\":1,\"contactAddress\":\"\",\"dormBuilding\":\"1号楼\",\"dormRoom\":\"302\",\"educationLevel\":\"\",\"email\":\"\",\"englishName\":\"\",\"enrollYear\":\"2024\",\"enrollmentDate\":null,\"enrollmentType\":\"\",\"formerName\":\"\",\"gender\":1,\"healthStatus\":\"\",\"heightCm\":null,\"highSchool\":\"\",\"homePhone\":\"\",\"householdAddress\":\"\",\"idCard\":\"******\",\"maritalStatus\":\"\",\"name\":\"张三\",\"nationality\":\"\",\"nativePlace\":\"山东济南\",\"password\":null,\"phone\":\"******\",\"politicalJoinDate\":null,\"politicalStatus\":\"\",\"postalCode\":\"\",\"qq\":\"\",\"religion\":\"\",\"sourceProvince\":\"\",\"status\":0,\"studentCategory\":\"\",\"studentNo\":\"20240001\",\"studyLength\":\"\",\"weightKg\":null}]','0:0:0:0:0:0:0:1',1,NULL,11,'2026-10-22 15:33:58'),(31,1,'admin','学生档案','编辑学生','StuStudentController.update','[1,{\"birthDate\":null,\"bloodType\":null,\"candidateNo\":null,\"classCode\":null,\"classId\":1,\"contactAddress\":null,\"dormBuilding\":null,\"dormRoom\":null,\"educationLevel\":null,\"email\":null,\"englishName\":null,\"enrollYear\":null,\"enrollmentDate\":null,\"enrollmentType\":null,\"formerName\":null,\"gender\":null,\"healthStatus\":null,\"heightCm\":null,\"highSchool\":null,\"homePhone\":null,\"householdAddress\":null,\"idCard\":\"******\",\"maritalStatus\":null,\"name\":\"张三\",\"nationality\":null,\"nativePlace\":null,\"password\":null,\"phone\":\"******\",\"politicalJoinDate\":null,\"politicalStatus\":null,\"postalCode\":null,\"qq\":null,\"religion\":null,\"sourceProvince\":null,\"status\":0,\"studentCategory\":null,\"studentNo\":\"20240001\",\"studyLength\":null,\"weightKg\":null}]','0:0:0:0:0:0:0:1',1,NULL,9,'2026-10-22 15:34:32'),(32,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,87,'2026-10-22 15:38:08'),(33,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,183,'2026-10-22 15:48:11'),(34,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,101,'2026-10-22 15:59:09'),(35,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','0:0:0:0:0:0:0:1',1,NULL,477,'2026-10-22 15:59:09'),(36,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','0:0:0:0:0:0:0:1',1,NULL,174,'2026-10-22 16:00:18'),(37,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','0:0:0:0:0:0:0:1',1,NULL,18,'2026-10-22 16:00:55'),(38,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','0:0:0:0:0:0:0:1',1,NULL,18,'2026-10-22 16:00:55'),(39,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','0:0:0:0:0:0:0:1',1,NULL,116,'2026-10-22 16:03:28'),(40,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','0:0:0:0:0:0:0:1',0,'Excel 读取失败，请检查文件格式',150,'2026-10-22 16:03:28'),(41,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','0:0:0:0:0:0:0:1',1,NULL,92,'2026-10-22 16:04:38'),(42,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','0:0:0:0:0:0:0:1',1,NULL,96,'2026-10-22 16:06:59'),(43,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','0:0:0:0:0:0:0:1',1,NULL,129,'2026-10-22 16:08:16'),(44,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,165,'2026-10-22 16:17:51'),(45,1,'admin','学生档案','删除学生','StuStudentController.delete','[1]','127.0.0.1',1,NULL,24,'2026-10-22 16:22:30'),(46,1,'admin','用户管理','彻底删除用户','SysUserController.deleteHard','[4]','127.0.0.1',1,NULL,15,'2026-10-22 16:22:49'),(47,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','127.0.0.1',1,NULL,300,'2026-10-22 16:23:09'),(48,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,148,'2026-10-22 16:23:50'),(49,1,'admin','学生档案','删除学生','StuStudentController.delete','[11]','127.0.0.1',1,NULL,16,'2026-10-22 16:23:53'),(50,1,'admin','学生档案','彻底删除学生','StuStudentController.deleteHard','[11]','127.0.0.1',1,NULL,14,'2026-10-22 16:23:59'),(51,1,'admin','学生档案','彻底删除学生','StuStudentController.deleteHard','[1]','127.0.0.1',1,NULL,9,'2026-10-22 16:23:59'),(52,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','127.0.0.1',1,NULL,761,'2026-10-22 16:24:15'),(53,1,'admin','公寓管理','删除楼栋','ApartmentController.deleteBuilding','[4]','127.0.0.1',0,'楼栋下仍有房间，不能删除',7,'2026-10-22 16:24:36'),(54,1,'admin','公寓管理','删除楼栋','ApartmentController.deleteBuilding','[4]','127.0.0.1',0,'楼栋下仍有房间，不能删除',9,'2026-10-22 16:24:40'),(55,1,'admin','公寓管理','办理退宿','ApartmentController.unassign','[17]','127.0.0.1',1,NULL,10,'2026-10-22 16:25:00'),(56,1,'admin','公寓管理','办理入住','ApartmentController.assign','[17,{\"studentId\":12}]','127.0.0.1',1,NULL,13,'2026-10-22 16:25:05'),(57,1,'admin','公寓管理','更换寝室','ApartmentController.relocate','[12,{\"targetBedId\":19}]','127.0.0.1',1,NULL,10,'2026-10-22 16:25:17'),(58,1,'admin','公寓管理','办理退宿','ApartmentController.unassign','[19]','127.0.0.1',1,NULL,11,'2026-10-22 16:25:19'),(59,1,'admin','公寓管理','删除房间','ApartmentController.deleteRoom','[5]','127.0.0.1',1,NULL,10,'2026-10-22 16:25:21'),(60,1,'admin','公寓管理','删除楼栋','ApartmentController.deleteBuilding','[4]','127.0.0.1',1,NULL,8,'2026-10-22 16:25:25'),(61,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,84,'2026-10-22 16:29:21'),(62,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,101,'2026-10-22 16:29:21'),(63,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,80,'2026-10-22 16:30:36'),(64,1,'admin','公寓管理','新增楼栋','ApartmentController.createBuilding','[{\"buildingCode\":\"ZZTESTHARD\",\"buildingName\":\"ZZTestHard\",\"floorCount\":1,\"genderLimit\":0,\"managerName\":null,\"managerPhone\":null,\"sort\":0,\"status\":0}]','0:0:0:0:0:0:0:1',1,NULL,8,'2026-10-22 16:30:36'),(65,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,113,'2026-10-22 16:30:37'),(66,1,'admin','公寓管理','删除楼栋','ApartmentController.deleteBuilding','[5]','0:0:0:0:0:0:0:1',1,NULL,9,'2026-10-22 16:30:37'),(67,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,89,'2026-10-22 16:30:37'),(68,1,'admin','教师管理','新增教师','TeacherController.create','[{\"address\":\"\",\"birthDate\":null,\"classId\":null,\"collegeId\":null,\"department\":\"\",\"education\":\"\",\"email\":\"\",\"emergencyContact\":\"\",\"emergencyPhone\":\"\",\"gender\":0,\"hireDate\":null,\"idCard\":\"******\",\"jobTitle\":\"\",\"officeLocation\":\"\",\"phone\":\"******\",\"realName\":\"王五\",\"roleCode\":\"secretary\",\"specialty\":\"\",\"status\":0,\"userNo\":\"IT002\"}]','127.0.0.1',0,'院长/学工书记必须指定归属学院',10,'2026-10-22 17:48:28'),(69,1,'admin','教师管理','新增教师','TeacherController.create','[{\"address\":\"\",\"birthDate\":null,\"classId\":null,\"collegeId\":null,\"department\":\"\",\"education\":\"\",\"email\":\"\",\"emergencyContact\":\"\",\"emergencyPhone\":\"\",\"gender\":0,\"hireDate\":null,\"idCard\":\"******\",\"jobTitle\":\"\",\"officeLocation\":\"\",\"phone\":\"******\",\"realName\":\"王五\",\"roleCode\":\"secretary\",\"specialty\":\"\",\"status\":0,\"userNo\":\"IT002\"}]','127.0.0.1',0,'院长/学工书记必须指定归属学院',3,'2026-10-22 17:48:31'),(70,1,'admin','教师管理','新增教师','TeacherController.create','[{\"address\":\"\",\"birthDate\":null,\"classId\":null,\"collegeId\":1,\"department\":\"\",\"education\":\"\",\"email\":\"\",\"emergencyContact\":\"\",\"emergencyPhone\":\"\",\"gender\":1,\"hireDate\":null,\"idCard\":\"******\",\"jobTitle\":\"\",\"officeLocation\":\"\",\"phone\":\"******\",\"realName\":\"王五\",\"roleCode\":\"secretary\",\"specialty\":\"\",\"status\":0,\"userNo\":\"IT002\"}]','127.0.0.1',1,NULL,129,'2026-10-22 17:48:57'),(71,1,'admin','教师管理','删除教师','TeacherController.delete','[2]','127.0.0.1',1,NULL,11,'2026-10-22 17:50:07'),(72,1,'admin','教师管理','编辑教师','TeacherController.update','[17,{\"address\":\"\",\"birthDate\":null,\"collegeId\":1,\"department\":\"\",\"education\":\"\",\"email\":\"\",\"emergencyContact\":\"\",\"emergencyPhone\":\"\",\"gender\":1,\"hireDate\":null,\"idCard\":\"******\",\"jobTitle\":\"\",\"officeLocation\":\"\",\"password\":null,\"phone\":\"******\",\"realName\":\"王五\",\"roleCode\":\"secretary\",\"specialty\":\"\",\"status\":0,\"userNo\":\"IT001\",\"username\":\"IT001\"}]','127.0.0.1',0,'该账号/学号/工号属于已删除的账号，可在回收站恢复；请联系管理员，不能重复创建',13,'2026-10-22 17:50:16'),(73,1,'admin','用户管理','彻底删除用户','SysUserController.deleteHard','[2]','127.0.0.1',1,NULL,13,'2026-10-22 17:50:29'),(74,1,'admin','教师管理','编辑教师','TeacherController.update','[17,{\"address\":\"\",\"birthDate\":null,\"collegeId\":1,\"department\":\"\",\"education\":\"\",\"email\":\"\",\"emergencyContact\":\"\",\"emergencyPhone\":\"\",\"gender\":1,\"hireDate\":null,\"idCard\":\"******\",\"jobTitle\":\"\",\"officeLocation\":\"\",\"password\":null,\"phone\":\"******\",\"realName\":\"王五\",\"roleCode\":\"secretary\",\"specialty\":\"\",\"status\":0,\"userNo\":\"IT001\",\"username\":\"IT001\"}]','127.0.0.1',1,NULL,14,'2026-10-22 17:50:42'),(75,1,'admin','班级管理','删除班级','EduClassController.delete','[1]','127.0.0.1',0,'该班级下存在 1 名学生：张三，请先转班或处理后再删除',4,'2026-10-22 17:51:18'),(76,1,'admin','教师管理','批量导入教师','TeacherController.importExcel','[]','127.0.0.1',1,NULL,77,'2026-10-22 17:52:29'),(77,1,'admin','教师管理','批量导入教师','TeacherController.importExcel','[]','127.0.0.1',1,NULL,140,'2026-10-22 17:53:01'),(78,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,107,'2026-10-22 19:40:20'),(79,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,67,'2026-10-22 19:41:02'),(80,1,'admin','组织架构导入','批量导入学院/专业/班级','OrgImportController.commit','[\"CREATE_ONLY\"]','127.0.0.1',1,NULL,28,'2026-10-22 19:41:02'),(81,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,65,'2026-10-22 19:41:18'),(82,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','127.0.0.1',1,NULL,102,'2026-10-22 19:41:19'),(83,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,66,'2026-10-22 19:41:35'),(84,1,'admin','学生档案','批量导入','StuStudentController.importExcel','[]','127.0.0.1',1,NULL,13,'2026-10-22 19:41:35'),(85,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,66,'2026-10-22 19:42:07'),(86,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,67,'2026-10-22 19:42:14'),(87,1,'admin','组织架构导入','批量导入学院/专业/班级','OrgImportController.commit','[\"CREATE_ONLY\"]','127.0.0.1',1,NULL,25,'2026-10-22 19:42:15'),(88,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,64,'2026-10-22 19:42:35'),(89,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,144,'2026-10-22 19:48:44'),(90,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,134,'2026-10-22 19:56:35'),(91,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,84,'2026-10-22 19:57:11'),(92,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,219,'2026-10-22 19:58:38'),(93,1,'admin','党团管理','党团员建档','PartyController.createProfile','[{\"branchName\":\"信息学院第三党支部\",\"currentStage\":1,\"joinDate\":null,\"personType\":2,\"profileType\":1,\"remark\":null,\"studentId\":12,\"userId\":null}]','127.0.0.1',1,NULL,21,'2026-10-22 19:59:06'),(94,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,106,'2026-10-22 20:03:09'),(95,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,71,'2026-10-22 20:03:15'),(96,17,'IT001','党团管理','党团员建档','PartyController.createProfile','[{\"branchName\":\"终态测试支部\",\"currentStage\":6,\"joinDate\":null,\"personType\":2,\"profileType\":1,\"remark\":null,\"studentId\":12,\"userId\":null}]','127.0.0.1',0,'该学生已有入党流程档案',21,'2026-10-22 20:03:16'),(97,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,129,'2026-10-22 20:04:41'),(98,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,4,'2026-10-22 20:04:58'),(99,NULL,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"zhangsan\"}]','127.0.0.1',0,'账号或密码错误',3,'2026-10-22 20:05:03'),(100,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,81,'2026-10-22 20:05:10'),(101,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,3,'2026-10-22 20:05:36'),(102,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,175,'2026-10-22 20:05:41'),(103,16,'20240001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"20240001\"}]','127.0.0.1',1,NULL,95,'2026-10-22 20:05:42'),(104,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-22 20:06:39'),(105,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,122,'2026-10-22 20:06:42'),(106,17,'IT001','党团管理','党团员建档','PartyController.createProfile','[{\"branchName\":\"信息学院第三党支部\",\"currentStage\":6,\"joinDate\":null,\"personType\":2,\"profileType\":1,\"remark\":null,\"studentId\":12,\"userId\":null}]','127.0.0.1',0,'该学生已有入党流程档案',11,'2026-10-22 20:09:27'),(107,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,109,'2026-10-22 20:10:57'),(108,17,'IT001','党团管理','党团员建档','PartyController.createProfile','[{\"branchName\":\"教师测试支部\",\"currentStage\":2,\"joinDate\":null,\"personType\":1,\"profileType\":1,\"remark\":null,\"studentId\":null,\"userId\":18}]','127.0.0.1',1,NULL,10,'2026-10-22 20:10:58'),(109,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,105,'2026-10-22 20:12:13'),(110,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,177,'2026-10-22 20:13:47'),(111,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,6,'2026-10-22 20:14:02'),(112,16,'20240001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"20240001\"}]','127.0.0.1',1,NULL,151,'2026-10-22 20:14:06'),(113,16,'20240001','文件管理','上传文件','FileController.upload','[]','127.0.0.1',1,NULL,18,'2026-10-22 20:14:14'),(114,16,'20240001','党团管理','上传发展材料','PartyController.addMaterial','[{\"imageUrl\":\"/api-dev/file/view/2026/10/f52f4b65554440108c7400e9c2dadbd2.png\",\"profileId\":3,\"stepId\":101,\"title\":\"入党申请书\"}]','127.0.0.1',1,NULL,19,'2026-10-22 20:14:14'),(115,16,'20240001','文件管理','上传文件','FileController.upload','[]','127.0.0.1',1,NULL,13,'2026-10-22 20:14:17'),(116,16,'20240001','党团管理','上传发展材料','PartyController.addMaterial','[{\"imageUrl\":\"/api-dev/file/view/2026/10/fdeca6e0ac3943dbba159e92f71bd8c7.png\",\"profileId\":3,\"stepId\":102,\"title\":\"谈话\"}]','127.0.0.1',1,NULL,21,'2026-10-22 20:14:17'),(117,16,'20240001','文件管理','上传文件','FileController.upload','[]','127.0.0.1',1,NULL,15,'2026-10-22 20:14:20'),(118,16,'20240001','党团管理','上传发展材料','PartyController.addMaterial','[{\"imageUrl\":\"/api-dev/file/view/2026/10/aaea625e98814882865eddc7c66c3d02.png\",\"profileId\":3,\"stepId\":103,\"title\":\"入党申请人公示\"}]','127.0.0.1',1,NULL,15,'2026-10-22 20:14:20'),(119,16,'20240001','党团管理','提交阶段审核','PartyController.submitStage','[3]','127.0.0.1',1,NULL,27,'2026-10-22 20:14:26'),(120,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-22 20:14:34'),(121,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,158,'2026-10-22 20:14:37'),(122,17,'IT001','党团管理','审核发展材料','PartyController.auditMaterial','[1,{\"opinion\":null,\"pass\":true}]','127.0.0.1',1,NULL,15,'2026-10-22 20:14:46'),(123,17,'IT001','党团管理','审核发展材料','PartyController.auditMaterial','[2,{\"opinion\":null,\"pass\":true}]','127.0.0.1',1,NULL,13,'2026-10-22 20:14:50'),(124,17,'IT001','党团管理','审核发展材料','PartyController.auditMaterial','[3,{\"opinion\":null,\"pass\":true}]','127.0.0.1',1,NULL,17,'2026-10-22 20:14:53'),(125,17,'IT001','党团管理','推进入党流程','PartyController.advance','[3]','127.0.0.1',1,NULL,20,'2026-10-22 20:14:57'),(126,17,'IT001','党团管理','党团员建档','PartyController.createProfile','[{\"branchName\":\"信息学院第三党支部\",\"currentStage\":6,\"joinDate\":null,\"personType\":1,\"profileType\":1,\"remark\":null,\"studentId\":null,\"userId\":17}]','127.0.0.1',1,NULL,5,'2026-10-22 20:15:29'),(127,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,134,'2026-10-22 20:17:49'),(128,1,'admin','党团管理','删除档案','PartyController.deleteProfile','[5]','127.0.0.1',1,NULL,20,'2026-10-22 20:18:00'),(129,1,'admin','党团管理','党团员建档','PartyController.createProfile','[{\"branchName\":\"信息学院第三党支部\",\"currentStage\":1,\"joinDate\":null,\"personType\":1,\"profileType\":1,\"remark\":null,\"studentId\":null,\"userId\":17}]','127.0.0.1',1,NULL,8,'2026-10-22 20:18:31'),(130,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,109,'2026-10-22 20:23:39'),(131,17,'IT001','党团管理','党团员建档','PartyController.createProfile','[{\"branchName\":\"材料测试支部\",\"currentStage\":6,\"joinDate\":null,\"personType\":1,\"profileType\":1,\"remark\":null,\"studentId\":null,\"userId\":18}]','127.0.0.1',1,NULL,20,'2026-10-22 20:23:39'),(132,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,109,'2026-10-22 20:25:08'),(133,17,'IT001','党团管理','党团员建档','PartyController.createProfile','[{\"branchName\":\"材料测试支部\",\"currentStage\":6,\"joinDate\":null,\"personType\":1,\"profileType\":1,\"remark\":null,\"studentId\":null,\"userId\":18}]','127.0.0.1',1,NULL,15,'2026-10-22 20:25:08'),(134,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,69,'2026-10-22 20:25:22'),(135,17,'IT001','党团管理','党团员建档','PartyController.createProfile','[{\"branchName\":\"材料测试支部\",\"currentStage\":6,\"joinDate\":null,\"personType\":1,\"profileType\":1,\"remark\":null,\"studentId\":null,\"userId\":18}]','127.0.0.1',1,NULL,8,'2026-10-22 20:25:22'),(136,17,'IT001','文件管理','上传文件','FileController.upload','[]','127.0.0.1',1,NULL,12,'2026-10-22 20:25:25'),(137,17,'IT001','党团管理','上传发展材料','PartyController.addMaterial','[{\"imageUrl\":\"/api-dev/file/view/2026/10/63d9a1c5d074453eaa69d2c0c20f80ad.png\",\"profileId\":9,\"stepId\":101,\"title\":\"入党申请书\"}]','127.0.0.1',1,NULL,11,'2026-10-22 20:25:25'),(138,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,143,'2026-10-22 20:32:21'),(139,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,217,'2026-10-22 20:40:23'),(140,1,'admin','综合素质测评','维护指标','AssessController.indicatorSave','[{\"code\":\"TEST-DIM\",\"id\":null,\"maxScore\":100,\"name\":\"思想品德\",\"parentId\":0,\"sort\":0}]','127.0.0.1',1,NULL,16,'2026-10-22 20:40:25'),(141,1,'admin','综合素质测评','维护指标','AssessController.indicatorSave','[{\"code\":\"TEST-LEAF\",\"id\":null,\"maxScore\":100,\"name\":\"政治表现\",\"parentId\":1,\"sort\":0}]','127.0.0.1',1,NULL,11,'2026-10-22 20:40:25'),(142,1,'admin','综合素质测评','创建测评方案','AssessController.schemeCreate','[{\"academicYear\":\"2026-2027\",\"collegeId\":1,\"endDate\":\"2026-12-31\",\"indicators\":[{\"indicatorId\":2,\"weight\":100}],\"name\":\"测试综测方案\",\"startDate\":\"2026-10-01\",\"term\":1}]','127.0.0.1',1,NULL,33,'2026-10-22 20:40:27'),(143,1,'admin','综合素质测评','启用测评方案','AssessController.schemeEnable','[1]','127.0.0.1',1,NULL,13,'2026-10-22 20:40:28'),(144,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,135,'2026-10-22 20:41:47'),(145,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,127,'2026-10-22 20:42:31'),(146,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,101,'2026-10-22 20:43:04'),(147,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,149,'2026-10-22 20:43:10'),(148,1,'admin','综合素质测评','打分','AssessController.scoreSubmit','[{\"indicatorId\":2,\"remark\":null,\"schemeId\":1,\"score\":88,\"scorerType\":1,\"studentId\":12}]','127.0.0.1',1,NULL,24,'2026-10-22 20:43:15'),(149,16,'20240001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"20240001\"}]','127.0.0.1',1,NULL,150,'2026-10-22 20:43:25'),(150,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,169,'2026-10-23 11:49:31'),(151,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,65,'2026-10-23 11:57:53'),(152,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,70,'2026-10-23 11:57:55'),(153,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,71,'2026-10-23 11:57:57'),(154,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,64,'2026-10-23 11:58:01'),(155,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,67,'2026-10-23 12:03:30'),(156,1,'admin','公告通知','新建公告','NoticeController.create','[{\"content\":\"这是用于验证公告管理页草稿、发布、撤回与删除流程的测试公告。\",\"noticeType\":1,\"publishNow\":false,\"title\":\"接口联调测试公告\"}]','127.0.0.1',1,NULL,9,'2026-10-23 12:03:46'),(157,1,'admin','公告通知','编辑公告','NoticeController.update','[1,{\"content\":\"这是用于验证公告管理页草稿、发布、撤回与删除流程的测试公告。\",\"noticeType\":1,\"publishNow\":false,\"title\":\"接口联调测试公告（已编辑）\"}]','127.0.0.1',1,NULL,6,'2026-10-23 12:04:10'),(158,1,'admin','公告通知','发布公告','NoticeController.publish','[1]','127.0.0.1',1,NULL,7,'2026-10-23 12:04:17'),(159,1,'admin','公告通知','撤回公告','NoticeController.revoke','[1]','127.0.0.1',1,NULL,6,'2026-10-23 12:04:47'),(160,1,'admin','公告通知','删除公告','NoticeController.delete','[1]','127.0.0.1',1,NULL,6,'2026-10-23 12:04:54'),(161,1,'admin','公告通知','新建公告','NoticeController.create','[{\"content\":\"用于验证学生端只读公告列表与详情弹窗。\",\"noticeType\":1,\"publishNow\":true,\"title\":\"学生端可见性测试公告\"}]','127.0.0.1',1,NULL,6,'2026-10-23 12:05:16'),(162,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-23 12:05:26'),(163,16,'20240001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"20240001\"}]','127.0.0.1',1,NULL,63,'2026-10-23 12:05:33'),(164,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-23 12:07:01'),(165,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,169,'2026-10-24 16:04:24'),(166,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,87,'2026-10-24 16:04:28'),(167,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,67,'2026-10-24 16:04:38'),(168,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,84,'2026-10-24 16:04:45'),(169,1,'admin','公告通知','新建公告','NoticeController.create','[{\"content\":\"验证公告软删→恢复→彻底删除\",\"noticeType\":1,\"publishNow\":false,\"title\":\"回收站链路验证-临时\"}]','127.0.0.1',1,NULL,11,'2026-10-24 16:04:45'),(170,1,'admin','公告通知','删除公告','NoticeController.delete','[3]','127.0.0.1',1,NULL,10,'2026-10-24 16:04:45'),(171,1,'admin','公告通知','回收站恢复','NoticeController.restoreNotice','[3]','127.0.0.1',1,NULL,7,'2026-10-24 16:04:45'),(172,1,'admin','公告通知','删除公告','NoticeController.delete','[3]','127.0.0.1',1,NULL,7,'2026-10-24 16:04:45'),(173,1,'admin','公告通知','回收站彻底删除','NoticeController.hardDeleteNotice','[3]','127.0.0.1',1,NULL,6,'2026-10-24 16:04:45'),(174,1,'admin','公告通知','回收站彻底删除','NoticeController.hardDeleteNotice','[3]','127.0.0.1',0,'记录不存在或未被删除: id=3',6,'2026-10-24 16:04:45'),(175,16,'20240001','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"20240001\"}]','127.0.0.1',1,NULL,67,'2026-10-24 16:04:49'),(176,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,66,'2026-10-24 16:04:49'),(177,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,66,'2026-10-24 16:05:45'),(178,1,'admin','公告通知','新建公告','NoticeController.create','[{\"content\":\"用于前端回收站标签验证\",\"noticeType\":2,\"publishNow\":false,\"title\":\"UI验证-公告回收站\"}]','127.0.0.1',1,NULL,7,'2026-10-24 16:05:45'),(179,1,'admin','公告通知','删除公告','NoticeController.delete','[4]','127.0.0.1',1,NULL,9,'2026-10-24 16:05:45'),(180,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,75,'2026-10-24 16:05:53'),(181,1,'admin','公告通知','回收站恢复','NoticeController.restoreNotice','[4]','127.0.0.1',1,NULL,8,'2026-10-24 16:06:05'),(182,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,67,'2026-10-24 16:06:09'),(183,1,'admin','公告通知','删除公告','NoticeController.delete','[4]','127.0.0.1',1,NULL,5,'2026-10-24 16:06:09'),(184,1,'admin','公告通知','回收站彻底删除','NoticeController.hardDeleteNotice','[4]','127.0.0.1',1,NULL,5,'2026-10-24 16:06:20'),(185,1,'admin','公告通知','新建公告','NoticeController.create','[{\"content\":\"验证删除确认提示提到回收站\",\"noticeType\":1,\"publishNow\":false,\"title\":\"删除提示验证-临时\"}]','127.0.0.1',1,NULL,12,'2026-10-24 16:06:31'),(186,1,'admin','公告通知','删除公告','NoticeController.delete','[5]','127.0.0.1',1,NULL,12,'2026-10-24 16:06:38'),(187,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,94,'2026-10-24 16:06:43'),(188,1,'admin','公告通知','回收站彻底删除','NoticeController.hardDeleteNotice','[5]','127.0.0.1',1,NULL,8,'2026-10-24 16:06:43'),(189,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,116,'2026-10-24 16:20:44'),(190,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,72,'2026-10-24 16:20:53'),(191,1,'admin','文件管理','上传文件','FileController.upload','[]','127.0.0.1',1,NULL,11,'2026-10-24 16:20:53'),(192,1,'admin','文件管理','上传文件','FileController.upload','[]','127.0.0.1',1,NULL,11,'2026-10-24 16:20:53'),(193,1,'admin','公告通知','新建公告','NoticeController.create','[{\"attachments\":[{\"name\":\"notice_test.png\",\"size\":70,\"url\":\"/api-dev/file/view/2026/10/40ad6ff39fa04ca390dd97888d6a7bb4.png\"},{\"name\":\"notice_test.pdf\",\"size\":193,\"url\":\"/api-dev/file/view/2026/10/725017c741214a46af50800a776c60fa.pdf\"}],\"content\":\"attachment flow\",\"noticeType\":1,\"publishNow\":false,\"title\":\"Attachment Test\"}]','127.0.0.1',1,NULL,47,'2026-10-24 16:20:54'),(194,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,73,'2026-10-24 16:20:59'),(195,1,'admin','公告通知','编辑公告','NoticeController.update','[6,{\"attachments\":[{\"name\":\"only.png\",\"size\":70,\"url\":\"/api-dev/file/view/2026/10/40ad6ff39fa04ca390dd97888d6a7bb4.png\"}],\"content\":\"replace attachments\",\"noticeType\":2,\"publishNow\":false,\"title\":\"Attachment Test Updated\"}]','127.0.0.1',1,NULL,10,'2026-10-24 16:20:59'),(196,1,'admin','公告通知','新建公告','NoticeController.create','[{\"attachments\":[{\"name\":\"x\",\"size\":1,\"url\":\"javascript:alert(1)\"}],\"content\":\"bad\",\"noticeType\":1,\"publishNow\":null,\"title\":\"Bad\"}]','127.0.0.1',0,'附件地址不合法，请重新上传',7,'2026-10-24 16:20:59'),(197,1,'admin','公告通知','删除公告','NoticeController.delete','[6]','127.0.0.1',1,NULL,7,'2026-10-24 16:20:59'),(198,1,'admin','公告通知','回收站彻底删除','NoticeController.hardDeleteNotice','[6]','127.0.0.1',1,NULL,7,'2026-10-24 16:20:59'),(199,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,74,'2026-10-24 16:21:40'),(200,1,'admin','文件管理','上传文件','FileController.upload','[]','127.0.0.1',1,NULL,8,'2026-10-24 16:21:52'),(201,1,'admin','公告通知','新建公告','NoticeController.create','[{\"attachments\":[{\"name\":\"notice_test.png\",\"size\":70,\"url\":\"/api-dev/file/view/2026/10/306cd433f1414c139fda2cac5d1a81b2.png\"}],\"content\":\"验证公告附件上传、预览与下载\",\"noticeType\":1,\"publishNow\":false,\"title\":\"附件功能验证-临时\"}]','127.0.0.1',1,NULL,10,'2026-10-24 16:21:55'),(202,1,'admin','公告通知','编辑公告','NoticeController.update','[8,{\"attachments\":[],\"content\":\"验证公告附件上传、预览与下载\",\"noticeType\":1,\"publishNow\":false,\"title\":\"附件功能验证-临时\"}]','127.0.0.1',1,NULL,10,'2026-10-24 16:22:24'),(203,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,69,'2026-10-24 16:23:18'),(204,1,'admin','公告通知','删除公告','NoticeController.delete','[8]','127.0.0.1',1,NULL,7,'2026-10-24 16:23:22'),(205,1,'admin','公告通知','回收站彻底删除','NoticeController.hardDeleteNotice','[8]','127.0.0.1',1,NULL,5,'2026-10-24 16:23:22'),(206,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,167,'2026-10-24 16:38:46'),(207,1,'admin','公告通知','新建公告','NoticeController.create','[{\"attachments\":[],\"content\":\"123\",\"noticeType\":1,\"publishNow\":true,\"title\":\"123\"}]','127.0.0.1',1,NULL,11,'2026-10-24 16:40:43'),(208,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,5,'2026-10-24 16:40:46'),(209,16,'20240001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"20240001\"}]','127.0.0.1',1,NULL,111,'2026-10-24 16:40:49'),(210,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,132,'2026-10-24 16:43:49'),(211,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-24 16:44:40'),(212,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,93,'2026-10-24 16:44:43'),(213,1,'admin','文件管理','上传文件','FileController.upload','[]','127.0.0.1',1,NULL,20,'2026-10-24 16:44:57'),(214,1,'admin','文件管理','上传文件','FileController.upload','[]','127.0.0.1',1,NULL,23,'2026-10-24 16:45:02'),(215,1,'admin','公告通知','新建公告','NoticeController.create','[{\"attachments\":[{\"name\":\"屏幕截图 2026-10-22 134928.png\",\"size\":18064,\"url\":\"/api-dev/file/view/2026/10/38e4b0dabd0843c2a5e5a338345e35a1.png\"},{\"name\":\"组织架构导入模板.xlsx\",\"size\":13804,\"url\":\"/api-dev/file/view/2026/10/ccbc0eaa8d384ddc8e7b701570eab217.xlsx\"}],\"content\":\"TestFile\",\"noticeType\":1,\"publishNow\":true,\"title\":\"testFile\"}]','127.0.0.1',1,NULL,16,'2026-10-24 16:45:03'),(216,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-24 16:45:27'),(217,NULL,'dean','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"dean\"}]','127.0.0.1',0,'账号或密码错误',4,'2026-10-24 16:45:33'),(218,16,'20240001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"20240001\"}]','127.0.0.1',1,NULL,85,'2026-10-24 16:45:39'),(219,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-24 16:46:19'),(220,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,95,'2026-10-24 16:46:23'),(221,17,'IT001','公告通知','新建公告','NoticeController.create','[{\"attachments\":[],\"content\":\"123\",\"noticeType\":1,\"publishNow\":true,\"title\":\"IT001\"}]','127.0.0.1',1,NULL,8,'2026-10-24 16:46:49'),(222,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,3,'2026-10-24 16:46:57'),(223,16,'20240001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"20240001\"}]','127.0.0.1',1,NULL,109,'2026-10-24 16:47:01'),(224,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-24 16:47:27'),(225,NULL,'IT002','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT002\"}]','127.0.0.1',0,'账号或密码错误',2,'2026-10-24 16:47:31'),(226,NULL,'IT002','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT002\"}]','127.0.0.1',0,'账号或密码错误',2,'2026-10-24 16:47:34'),(227,NULL,'IT002','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT002\"}]','127.0.0.1',0,'账号或密码错误',2,'2026-10-24 16:47:37'),(228,NULL,'IT002','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT002\"}]','127.0.0.1',0,'账号或密码错误',3,'2026-10-24 16:47:51'),(229,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,84,'2026-10-24 16:47:59'),(230,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,3,'2026-10-24 16:48:06'),(231,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,88,'2026-10-24 16:48:09'),(232,1,'admin','教师管理','编辑教师','TeacherController.update','[18,{\"address\":\"\",\"birthDate\":null,\"collegeId\":1,\"department\":\"\",\"education\":\"\",\"email\":\"teacher@example.edu.cn\",\"emergencyContact\":\"\",\"emergencyPhone\":\"\",\"gender\":0,\"hireDate\":null,\"idCard\":\"******\",\"jobTitle\":\"\",\"officeLocation\":\"\",\"password\":\"******\",\"phone\":\"******\",\"realName\":\"李老师\",\"roleCode\":\"counselor\",\"specialty\":\"\",\"status\":0,\"userNo\":\"T1002\",\"username\":\"T1002\"}]','127.0.0.1',1,NULL,99,'2026-10-24 16:50:12'),(233,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-24 16:50:16'),(234,NULL,'IT002','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT002\"}]','127.0.0.1',0,'账号或密码错误',3,'2026-10-24 16:50:18'),(235,NULL,'IT0002','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT0002\"}]','127.0.0.1',0,'账号或密码错误',2,'2026-10-24 16:50:24'),(236,NULL,'IT0002','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT0002\"}]','127.0.0.1',0,'账号或密码错误',6,'2026-10-24 16:50:31'),(237,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,153,'2026-10-24 16:50:36'),(238,1,'admin','教师管理','编辑教师','TeacherController.update','[18,{\"address\":\"\",\"birthDate\":null,\"collegeId\":1,\"department\":\"\",\"education\":\"\",\"email\":\"teacher@example.edu.cn\",\"emergencyContact\":\"\",\"emergencyPhone\":\"\",\"gender\":0,\"hireDate\":null,\"idCard\":\"******\",\"jobTitle\":\"\",\"officeLocation\":\"\",\"password\":\"******\",\"phone\":\"******\",\"realName\":\"李老师\",\"roleCode\":\"counselor\",\"specialty\":\"\",\"status\":0,\"userNo\":\"T1002\",\"username\":\"T1002\"}]','127.0.0.1',1,NULL,117,'2026-10-24 16:50:49'),(239,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-24 16:51:35'),(240,NULL,'IT002','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT002\"}]','127.0.0.1',0,'账号或密码错误',2,'2026-10-24 16:51:38'),(241,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,93,'2026-10-24 16:51:52'),(242,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,99,'2026-10-24 16:52:31'),(243,1,'admin','文件管理','上传文件','FileController.upload','[]','127.0.0.1',1,NULL,25,'2026-10-24 16:52:33'),(244,1,'admin','文件管理','上传文件','FileController.upload','[]','127.0.0.1',1,NULL,13,'2026-10-24 16:52:33'),(245,1,'admin','用户管理','编辑用户','SysUserController.update','[18,{\"address\":null,\"avatarUrl\":null,\"birthDate\":null,\"collegeId\":null,\"department\":null,\"education\":null,\"email\":null,\"emergencyContact\":null,\"emergencyPhone\":null,\"gender\":null,\"hireDate\":null,\"idCard\":null,\"jobTitle\":null,\"officeLocation\":null,\"password\":\"******\",\"phone\":null,\"realName\":null,\"specialty\":null,\"status\":null,\"userNo\":null,\"userType\":null,\"username\":null}]','127.0.0.1',1,NULL,156,'2026-10-24 16:52:38'),(246,1,'admin','公告通知','新建公告','NoticeController.create','[{\"attachments\":[{\"name\":\"preview_test.docx\",\"size\":84510,\"url\":\"/api-dev/file/view/2026/10/876a67049b4f48b38a3c611686ab8fc5.docx\"},{\"name\":\"preview_test.xlsx\",\"size\":9676,\"url\":\"/api-dev/file/view/2026/10/d82545ccd8054765bbdaab38a78e0744.xlsx\"}],\"content\":\"用于验证 docx / xlsx 在线预览。\",\"noticeType\":1,\"publishNow\":true,\"title\":\"附件预览验证-临时\"}]','127.0.0.1',1,NULL,11,'2026-10-24 16:52:38'),(247,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-24 16:52:42'),(248,NULL,'IT002','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT002\"}]','127.0.0.1',0,'账号或密码错误',2,'2026-10-24 16:52:45'),(249,18,'T1002','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"T1002\"}]','127.0.0.1',1,NULL,102,'2026-10-24 16:53:30'),(250,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-24 16:53:36'),(251,18,'IT002','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT002\"}]','127.0.0.1',1,NULL,122,'2026-10-24 16:53:51'),(252,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,3,'2026-10-24 16:54:05'),(253,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,85,'2026-10-24 16:54:09'),(254,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,1,'2026-10-24 16:54:30'),(255,18,'IT002','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT002\"}]','127.0.0.1',1,NULL,118,'2026-10-24 16:54:32'),(256,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,106,'2026-10-24 16:55:18'),(257,1,'admin','系统管理','新增用户','SysUserController.create','[{\"collegeId\":null,\"email\":null,\"password\":\"******\",\"phone\":null,\"realName\":\"Pwd Test\",\"roleIds\":null,\"status\":0,\"userNo\":\"PWDTEST001\",\"userType\":2,\"username\":\"pwdtest_tmp\"}]','0:0:0:0:0:0:0:1',1,NULL,139,'2026-10-24 16:55:23'),(258,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,1,'2026-10-24 16:55:27'),(259,17,'IT001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"IT001\"}]','127.0.0.1',1,NULL,81,'2026-10-24 16:55:29'),(260,1,'admin','用户管理','编辑用户','SysUserController.update','[20,{\"address\":null,\"avatarUrl\":null,\"birthDate\":null,\"collegeId\":null,\"department\":null,\"education\":null,\"email\":null,\"emergencyContact\":null,\"emergencyPhone\":null,\"gender\":null,\"hireDate\":null,\"idCard\":null,\"jobTitle\":null,\"officeLocation\":null,\"password\":\"******\",\"phone\":null,\"realName\":null,\"specialty\":null,\"status\":null,\"userNo\":null,\"userType\":null,\"username\":null}]','127.0.0.1',1,NULL,102,'2026-10-24 16:55:48'),(261,20,'pwdtest_tmp','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"pwdtest_tmp\"}]','0:0:0:0:0:0:0:1',1,NULL,140,'2026-10-24 16:55:52'),(262,1,'admin','用户管理','删除用户','SysUserController.deleteSoft','[20]','0:0:0:0:0:0:0:1',1,NULL,7,'2026-10-24 16:56:15'),(263,1,'admin','用户管理','彻底删除用户','SysUserController.deleteHard','[20]','0:0:0:0:0:0:0:1',1,NULL,8,'2026-10-24 16:56:15'),(264,1,'admin','公告通知','删除公告','NoticeController.delete','[12]','0:0:0:0:0:0:0:1',0,'已发布的公告不能直接删除，请先撤回',14,'2026-10-24 16:56:15'),(265,1,'admin','公告通知','回收站彻底删除','NoticeController.hardDeleteNotice','[12]','0:0:0:0:0:0:0:1',0,'记录不存在或未被删除: id=12',2,'2026-10-24 16:56:15'),(266,1,'admin','公告通知','撤回公告','NoticeController.revoke','[12]','0:0:0:0:0:0:0:1',1,NULL,9,'2026-10-24 16:56:20'),(267,1,'admin','公告通知','删除公告','NoticeController.delete','[12]','0:0:0:0:0:0:0:1',1,NULL,7,'2026-10-24 16:56:20'),(268,1,'admin','公告通知','回收站彻底删除','NoticeController.hardDeleteNotice','[12]','0:0:0:0:0:0:0:1',1,NULL,5,'2026-10-24 16:56:20'),(269,NULL,NULL,'认证','用户退出','AuthController.logout','[]','0:0:0:0:0:0:0:1',1,NULL,2,'2026-10-24 16:56:36'),(270,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,131,'2026-10-24 16:57:24'),(271,1,'admin','角色管理','新增角色','SysRoleController.create','[{\"menuIds\":null,\"remark\":null,\"roleCode\":\"secretary\",\"roleName\":\"团委书记\",\"sort\":3,\"status\":0}]','127.0.0.1',0,'编码 secretary 已存在，已被角色「学工书记」(id=3)占用，请更换编码或先删除占用记录再恢复',12,'2026-10-24 16:58:04'),(272,1,'admin','活动管理','创建活动','ActivityController.create','[{\"capacity\":0,\"category\":1,\"checkinAdvanceMinutes\":30,\"checkinDelayMinutes\":30,\"checkoutAdvanceMinutes\":0,\"checkoutDelayMinutes\":30,\"collegeId\":1,\"content\":null,\"endTime\":\"2026-10-25T11:00:00\",\"location\":null,\"needCheckout\":0,\"orgUnitId\":null,\"puScore\":0,\"remark\":null,\"signupDeadline\":\"2026-10-25T08:30:00\",\"startTime\":\"2026-10-25T09:00:00\",\"title\":\"TestAct\"}]','127.0.0.1',1,NULL,13,'2026-10-24 16:59:18'),(273,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[1,{\"roles\":[{\"puRoleId\":1,\"puScore\":0.5},{\"puRoleId\":2,\"puScore\":1},{\"puRoleId\":3,\"puScore\":1},{\"puRoleId\":4,\"puScore\":2}]}]','127.0.0.1',1,NULL,28,'2026-10-24 16:59:18'),(274,1,'admin','活动管理','发布活动','ActivityController.publish','[1]','127.0.0.1',1,NULL,11,'2026-10-24 16:59:20'),(275,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,4,'2026-10-24 16:59:23'),(276,16,'20240001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"20240001\"}]','127.0.0.1',1,NULL,105,'2026-10-24 16:59:27'),(277,16,'20240001','活动管理','活动报名','ActivityController.signup','[1,{\"puRoleId\":2}]','127.0.0.1',1,NULL,14,'2026-10-24 16:59:49'),(278,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,1,'2026-10-24 16:59:57'),(279,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,101,'2026-10-24 17:00:00'),(280,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,119,'2026-10-24 17:05:12'),(281,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,128,'2026-10-24 17:07:24'),(282,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,178,'2026-10-24 17:19:57'),(283,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,123,'2026-10-24 17:20:03'),(284,1,'admin','活动管理','创建活动','ActivityController.create','[{\"capacity\":10,\"category\":1,\"checkinAdvanceMinutes\":null,\"checkinDelayMinutes\":null,\"checkoutAdvanceMinutes\":null,\"checkoutDelayMinutes\":null,\"collegeId\":1,\"content\":\"temp verify\",\"endTime\":\"2026-12-01T11:00:00\",\"location\":\"test\",\"needCheckout\":0,\"orgUnitId\":null,\"puScore\":0.5,\"remark\":null,\"signupDeadline\":\"2026-11-30T18:00:00\",\"startTime\":\"2026-12-01T09:00:00\",\"title\":\"ZTEST-custom-role-temp\"}]','0:0:0:0:0:0:0:1',1,NULL,30,'2026-10-24 17:20:06'),(285,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[2,{\"roles\":[{\"puRoleId\":null,\"puScore\":1.5,\"roleName\":\"Actor\"},{\"puRoleId\":null,\"puScore\":0.5,\"roleName\":\"Backstage\"},{\"puRoleId\":4,\"puScore\":2,\"roleName\":\"Organizer\"}]}]','0:0:0:0:0:0:0:1',1,NULL,32,'2026-10-24 17:20:11'),(286,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[2,{\"roles\":[{\"puRoleId\":9,\"puScore\":1.5,\"roleName\":\"Performer\"},{\"puRoleId\":11,\"puScore\":2,\"roleName\":\"Organizer\"},{\"puRoleId\":null,\"puScore\":1,\"roleName\":\"Photographer\"}]}]','0:0:0:0:0:0:0:1',1,NULL,21,'2026-10-24 17:20:15'),(287,1,'admin','活动管理','发布活动','ActivityController.publish','[2]','0:0:0:0:0:0:0:1',1,NULL,11,'2026-10-24 17:20:19'),(288,16,'20240001','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"20240001\"}]','0:0:0:0:0:0:0:1',1,NULL,67,'2026-10-24 17:20:25'),(289,16,'20240001','活动管理','活动报名','ActivityController.signup','[2,{\"puRoleId\":9}]','0:0:0:0:0:0:0:1',1,NULL,11,'2026-10-24 17:20:25'),(290,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[2,{\"roles\":[{\"puRoleId\":9,\"puScore\":2,\"roleName\":\"MainActor\"},{\"puRoleId\":11,\"puScore\":2,\"roleName\":\"Organizer\"}]}]','0:0:0:0:0:0:0:1',1,NULL,10,'2026-10-24 17:20:29'),(291,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[2,{\"roles\":[{\"puRoleId\":11,\"puScore\":2,\"roleName\":\"Organizer\"}]}]','0:0:0:0:0:0:0:1',1,NULL,11,'2026-10-24 17:20:32'),(292,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[2,{\"roles\":[{\"puRoleId\":11,\"puScore\":2,\"roleName\":\"Organizer\"},{\"puRoleId\":9,\"puScore\":2,\"roleName\":\"MainActor\"}]}]','0:0:0:0:0:0:0:1',1,NULL,9,'2026-10-24 17:20:32'),(293,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[2,{\"roles\":[{\"puRoleId\":11,\"puScore\":2,\"roleName\":\"Organizer\"},{\"puRoleId\":9,\"puScore\":2,\"roleName\":\"MainActor\"},{\"puRoleId\":1,\"puScore\":1,\"roleName\":\"Audience\"}]}]','0:0:0:0:0:0:0:1',1,NULL,11,'2026-10-24 17:20:38'),(294,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[2,{\"roles\":[{\"puRoleId\":11,\"puScore\":2,\"roleName\":\"组织者\"},{\"puRoleId\":9,\"puScore\":2.5,\"roleName\":\"主演\"},{\"puRoleId\":13,\"puScore\":1,\"roleName\":\"观众\"}]}]','0:0:0:0:0:0:0:1',1,NULL,11,'2026-10-24 17:20:45'),(295,16,'20240001','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"20240001\"}]','0:0:0:0:0:0:0:1',1,NULL,66,'2026-10-24 17:20:50'),(296,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,64,'2026-10-24 17:21:12'),(297,1,'admin','活动管理','编辑活动','ActivityController.update','[2,{\"capacity\":10,\"category\":1,\"checkinAdvanceMinutes\":30,\"checkinDelayMinutes\":30,\"checkoutAdvanceMinutes\":0,\"checkoutDelayMinutes\":30,\"collegeId\":null,\"content\":\"temp verify\",\"endTime\":\"2026-12-01T11:00:00\",\"location\":\"test\",\"needCheckout\":0,\"orgUnitId\":null,\"puScore\":0.5,\"remark\":null,\"signupDeadline\":\"2026-11-30T18:00:00\",\"startTime\":\"2026-12-01T09:00:00\",\"title\":\"ZTEST-custom-role-temp\"}]','127.0.0.1',1,NULL,5,'2026-10-24 17:22:04'),(298,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[2,{\"roles\":[{\"puRoleId\":11,\"puScore\":2,\"roleName\":\"组织者\"},{\"puRoleId\":9,\"puScore\":3,\"roleName\":\"领衔主演\"},{\"puRoleId\":null,\"puScore\":1.5,\"roleName\":\"摄影\"}]}]','127.0.0.1',1,NULL,12,'2026-10-24 17:22:04'),(299,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,63,'2026-10-24 17:22:09'),(300,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[2,{\"roles\":[{\"puRoleId\":11,\"puScore\":2,\"roleName\":\"组织者\"},{\"puRoleId\":9,\"puScore\":3,\"roleName\":\"领衔主演\"},{\"puRoleId\":14,\"puScore\":2,\"roleName\":\"摄影摄像\"}]}]','127.0.0.1',1,NULL,12,'2026-10-24 17:22:30'),(301,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,162,'2026-10-24 17:25:43'),(302,1,'admin','活动管理','创建活动','ActivityController.create','[{\"capacity\":0,\"category\":1,\"checkinAdvanceMinutes\":30,\"checkinDelayMinutes\":30,\"checkoutAdvanceMinutes\":0,\"checkoutDelayMinutes\":30,\"collegeId\":1,\"content\":null,\"endTime\":\"2026-10-25T11:00:00\",\"location\":null,\"needCheckout\":0,\"orgUnitId\":null,\"puScore\":0,\"remark\":null,\"signupDeadline\":\"2026-10-25T08:30:00\",\"startTime\":\"2026-10-25T09:00:00\",\"title\":\"TestAct\"}]','127.0.0.1',1,NULL,13,'2026-10-24 17:26:18'),(303,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[3,{\"roles\":[{\"puRoleId\":1,\"puScore\":0.5,\"roleName\":\"观众\"},{\"puRoleId\":2,\"puScore\":1,\"roleName\":\"参赛者\"},{\"puRoleId\":3,\"puScore\":1,\"roleName\":\"志愿者\"},{\"puRoleId\":4,\"puScore\":2,\"roleName\":\"组织者\"}]}]','127.0.0.1',1,NULL,23,'2026-10-24 17:26:18'),(304,1,'admin','活动管理','取消活动','ActivityController.cancel','[3]','127.0.0.1',1,NULL,11,'2026-10-24 17:26:25'),(305,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,183,'2026-10-24 17:28:06'),(306,1,'admin','活动管理','创建活动','ActivityController.create','[{\"capacity\":5,\"category\":1,\"checkinAdvanceMinutes\":null,\"checkinDelayMinutes\":null,\"checkoutAdvanceMinutes\":null,\"checkoutDelayMinutes\":null,\"collegeId\":1,\"content\":null,\"endTime\":\"2026-12-05T11:00:00\",\"location\":null,\"needCheckout\":null,\"orgUnitId\":null,\"puScore\":null,\"remark\":null,\"signupDeadline\":\"2026-12-04T18:00:00\",\"startTime\":\"2026-12-05T09:00:00\",\"title\":\"ZTEST-cancel-delete\"}]','0:0:0:0:0:0:0:1',1,NULL,36,'2026-10-24 17:28:06'),(307,1,'admin','活动管理','发布活动','ActivityController.publish','[4]','0:0:0:0:0:0:0:1',1,NULL,16,'2026-10-24 17:28:09'),(308,1,'admin','活动管理','删除活动','ActivityController.delete','[4]','0:0:0:0:0:0:0:1',0,'只有草稿或已取消的活动可以删除；已发布的活动请先取消',8,'2026-10-24 17:28:09'),(309,1,'admin','活动管理','取消活动','ActivityController.cancel','[4]','0:0:0:0:0:0:0:1',1,NULL,9,'2026-10-24 17:28:09'),(310,1,'admin','活动管理','删除活动','ActivityController.delete','[4]','0:0:0:0:0:0:0:1',1,NULL,7,'2026-10-24 17:28:09'),(311,1,'admin','活动管理','彻底删除活动','ActivityController.hardDeleteRecycledActivity','[4]','0:0:0:0:0:0:0:1',1,NULL,20,'2026-10-24 17:28:11'),(312,1,'admin','活动管理','删除活动','ActivityController.delete','[3]','127.0.0.1',0,'只有草稿活动可以删除；已发布的活动请使用取消',9,'2026-10-24 17:36:45'),(313,1,'admin','活动管理','删除活动','ActivityController.delete','[3]','127.0.0.1',0,'只有草稿活动可以删除；已发布的活动请使用取消',8,'2026-10-24 17:36:51'),(314,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,160,'2026-10-24 17:37:58'),(315,1,'admin','活动管理','删除活动','ActivityController.delete','[3]','127.0.0.1',1,NULL,14,'2026-10-24 17:38:00'),(316,1,'admin','活动管理','彻底删除活动','ActivityController.hardDeleteRecycledActivity','[3]','127.0.0.1',1,NULL,17,'2026-10-24 17:38:07'),(317,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,145,'2026-10-25 18:25:13'),(318,1,'admin','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','0:0:0:0:0:0:0:1',1,NULL,116,'2026-10-25 18:29:12'),(319,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,151,'2026-10-25 18:29:38'),(320,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,5,'2026-10-25 18:30:06'),(321,16,'20240001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"20240001\"}]','127.0.0.1',1,NULL,115,'2026-10-25 18:30:14'),(322,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,143,'2026-10-25 18:41:23'),(324,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,104,'2026-10-25 19:13:45'),(325,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,4,'2026-10-25 19:15:10'),(326,16,'20240001','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"20240001\"}]','127.0.0.1',1,NULL,66,'2026-10-25 19:15:16'),(327,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,128,'2026-10-25 19:16:06'),(328,1,'admin','学院管理','新增学院','EduCollegeController.create','[{\"collegeCode\":\"GXAD\",\"collegeName\":\"艺术设计学院\",\"sort\":null,\"status\":0}]','127.0.0.1',1,NULL,10,'2026-10-25 19:18:28');
/*!40000 ALTER TABLE `sys_oper_log` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_role`
--

DROP TABLE IF EXISTS `sys_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_code` varchar(50) NOT NULL COMMENT '角色编码：admin/dean/secretary/counselor/student_admin/student',
  `role_name` varchar(50) NOT NULL COMMENT '角色名称',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `uk_role_code_active` varchar(100) GENERATED ALWAYS AS (if((`deleted` = 0),`role_code`,NULL)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code_active` (`uk_role_code_active`)
) ENGINE=InnoDB AUTO_INCREMENT=12 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_role`
--

LOCK TABLES `sys_role` WRITE;
/*!40000 ALTER TABLE `sys_role` DISABLE KEYS */;
INSERT INTO `sys_role` (`id`, `role_code`, `role_name`, `sort`, `status`, `deleted`, `remark`, `create_time`) VALUES (1,'admin','管理员',1,0,0,'系统管理专用角色：用户/角色/菜单/字典/配置/日志/组织架构','2026-10-22 14:30:44'),(2,'dean','院长',2,0,0,'业务权限最大角色：功能兜底放行，数据范围本院','2026-10-22 14:30:44'),(3,'secretary','学工书记',3,0,0,'学院级业务审核（本院数据范围）','2026-10-22 14:30:44'),(4,'counselor','辅导员',4,0,0,'班级级业务操作（本班数据范围）','2026-10-22 14:30:44'),(6,'student','学生',6,0,0,'学生本人：申请入口与进度查询','2026-10-22 14:30:44'),(7,'club_leader','社团负责人',5,0,0,'社团/学生会负责人：管本组织的事务；数据范围由 org_member.member_role 决定（第 35 课）','2026-10-22 14:30:54');
/*!40000 ALTER TABLE `sys_role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_role_menu`
--

DROP TABLE IF EXISTS `sys_role_menu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role_menu` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `role_id` bigint NOT NULL COMMENT '角色ID（→sys_role.id）',
  `menu_id` bigint NOT NULL COMMENT '菜单ID（→sys_menu.id）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_menu` (`role_id`,`menu_id`)
) ENGINE=InnoDB AUTO_INCREMENT=683 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色-菜单关联表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_role_menu`
--

LOCK TABLES `sys_role_menu` WRITE;
/*!40000 ALTER TABLE `sys_role_menu` DISABLE KEYS */;
INSERT INTO `sys_role_menu` VALUES (1,1,1),(2,1,2),(3,1,3),(4,1,4),(5,1,5),(6,1,6),(7,1,7),(8,1,11),(9,1,12),(10,1,13),(11,1,14),(12,1,15),(13,1,16),(14,1,17),(15,1,18),(16,1,19),(17,1,20),(18,1,21),(19,1,22),(20,1,23),(21,1,24),(22,1,25),(23,1,26),(24,1,27),(25,1,28),(26,1,29),(27,1,30),(28,1,31),(29,1,32),(144,1,33),(145,1,34),(146,1,35),(147,1,36),(139,1,37),(148,1,38),(140,1,39),(149,1,40),(150,1,41),(151,1,42),(152,1,43),(153,1,44),(154,1,45),(141,1,46),(155,1,47),(156,1,48),(157,1,49),(158,1,50),(159,1,51),(160,1,52),(161,1,53),(162,1,54),(163,1,55),(142,1,56),(164,1,57),(165,1,58),(143,1,59),(166,1,60),(167,1,61),(168,1,62),(169,1,63),(170,1,64),(233,1,65),(234,1,66),(235,1,67),(236,1,68),(237,1,69),(238,1,70),(255,1,71),(256,1,72),(257,1,73),(258,1,74),(259,1,75),(260,1,76),(262,1,77),(263,1,78),(264,1,79),(272,1,80),(273,1,81),(317,1,82),(318,1,83),(319,1,84),(320,1,85),(330,1,86),(335,1,87),(341,1,88),(346,1,89),(350,1,90),(354,1,91),(357,1,92),(390,1,93),(393,1,94),(397,1,95),(401,1,96),(405,1,97),(407,1,98),(420,1,99),(424,1,100),(427,1,101),(431,1,102),(434,1,103),(513,1,104),(517,1,106),(520,1,107),(523,1,108),(482,1,109),(486,1,110),(488,1,111),(527,1,112),(501,1,113),(504,1,114),(530,1,115),(533,1,116),(536,1,117),(543,1,119),(549,1,121),(555,1,122),(561,1,123),(565,1,124),(568,1,125),(571,1,126),(575,1,127),(578,1,128),(582,1,129),(585,1,130),(588,1,131),(591,1,132),(606,1,133),(609,1,134),(613,1,135),(619,1,136),(674,1,138),(32,2,33),(33,2,34),(34,2,35),(35,2,36),(36,2,37),(37,2,38),(38,2,39),(39,2,40),(40,2,41),(41,2,42),(42,2,43),(43,2,44),(44,2,45),(45,2,46),(46,2,47),(47,2,48),(48,2,49),(49,2,50),(50,2,51),(51,2,52),(52,2,53),(53,2,54),(54,2,55),(55,2,56),(56,2,57),(57,2,58),(112,2,59),(113,2,60),(114,2,61),(118,2,62),(122,2,63),(124,2,64),(205,2,65),(206,2,66),(209,2,67),(211,2,68),(215,2,69),(217,2,70),(242,2,71),(244,2,72),(247,2,73),(250,2,74),(252,2,75),(254,2,76),(267,2,80),(270,2,81),(314,2,82),(329,2,86),(334,2,87),(340,2,88),(345,2,89),(356,2,92),(389,2,93),(392,2,94),(396,2,95),(400,2,96),(404,2,97),(406,2,98),(423,2,100),(426,2,101),(430,2,102),(433,2,103),(512,2,104),(516,2,106),(519,2,107),(522,2,108),(485,2,110),(526,2,112),(500,2,113),(503,2,114),(529,2,115),(532,2,116),(535,2,117),(548,2,121),(554,2,122),(560,2,123),(564,2,124),(574,2,127),(577,2,128),(581,2,129),(584,2,130),(587,2,131),(590,2,132),(605,2,133),(608,2,134),(612,2,135),(675,2,138),(63,3,33),(297,3,34),(298,3,35),(300,3,36),(64,3,38),(65,3,39),(275,3,40),(66,3,41),(67,3,43),(68,3,45),(69,3,46),(277,3,47),(279,3,48),(280,3,49),(281,3,50),(70,3,52),(71,3,54),(72,3,55),(73,3,56),(74,3,57),(75,3,58),(111,3,59),(121,3,63),(123,3,64),(204,3,65),(210,3,68),(214,3,69),(216,3,70),(241,3,71),(246,3,73),(249,3,74),(251,3,75),(253,3,76),(266,3,80),(269,3,81),(315,3,82),(328,3,86),(333,3,87),(339,3,88),(344,3,89),(355,3,92),(388,3,93),(395,3,95),(399,3,96),(403,3,97),(422,3,100),(429,3,102),(432,3,103),(511,3,104),(515,3,106),(518,3,107),(521,3,108),(484,3,110),(525,3,112),(499,3,113),(502,3,114),(528,3,115),(531,3,116),(534,3,117),(547,3,121),(553,3,122),(559,3,123),(563,3,124),(573,3,127),(576,3,128),(580,3,129),(583,3,130),(586,3,131),(589,3,132),(604,3,133),(607,3,134),(611,3,135),(676,3,138),(622,4,33),(623,4,34),(624,4,35),(625,4,36),(626,4,38),(627,4,39),(628,4,40),(629,4,46),(630,4,47),(631,4,48),(632,4,52),(633,4,54),(634,4,55),(635,4,56),(636,4,57),(637,4,59),(638,4,62),(639,4,63),(640,4,65),(641,4,67),(642,4,69),(643,4,71),(644,4,72),(645,4,73),(646,4,74),(647,4,80),(648,4,81),(649,4,86),(650,4,88),(651,4,93),(652,4,94),(653,4,95),(654,4,96),(655,4,97),(656,4,100),(657,4,101),(658,4,102),(659,4,104),(660,4,106),(661,4,110),(662,4,111),(663,4,112),(672,4,113),(673,4,114),(664,4,121),(665,4,122),(666,4,123),(667,4,124),(668,4,127),(669,4,129),(670,4,133),(671,4,135),(93,6,33),(94,6,37),(95,6,39),(96,6,42),(97,6,44),(98,6,46),(99,6,51),(100,6,52),(101,6,53),(102,6,54),(108,6,59),(115,6,62),(119,6,63),(202,6,65),(207,6,67),(212,6,69),(304,6,82),(305,6,85),(325,6,86),(348,6,90),(352,6,91),(418,6,99),(480,6,109),(496,6,113),(541,6,119),(544,6,121),(550,6,122),(556,6,123),(566,6,125),(569,6,126),(618,7,83),(324,7,86),(331,7,87),(336,7,88),(342,7,89),(347,7,90),(351,7,91),(495,7,113);
/*!40000 ALTER TABLE `sys_role_menu` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_user`
--

DROP TABLE IF EXISTS `sys_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` varchar(50) NOT NULL COMMENT '登录账号',
  `password` varchar(100) NOT NULL COMMENT '登录密码（BCrypt 密文）',
  `real_name` varchar(50) DEFAULT NULL COMMENT '真实姓名',
  `user_type` tinyint NOT NULL DEFAULT '2' COMMENT '用户身份：1教师/管理岗 2学生',
  `user_no` varchar(50) DEFAULT NULL COMMENT '工号(教师/管理岗)或学号(学生)，学生入学后回填',
  `college_id` bigint DEFAULT NULL COMMENT '所属学院ID（→edu_college.id；教师/管理岗归属，"本院"数据权限来源）',
  `phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
  `email` varchar(100) DEFAULT NULL COMMENT '邮箱',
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
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0正常 1停用',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0正常 1已删除（软删进回收站，不可登录）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  UNIQUE KEY `uk_user_no` (`user_no`),
  KEY `idx_user_type` (`user_type`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB AUTO_INCREMENT=143 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_user`
--

LOCK TABLES `sys_user` WRITE;
/*!40000 ALTER TABLE `sys_user` DISABLE KEYS */;
INSERT INTO `sys_user` VALUES (1,'admin','$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu','系统管理员',1,'T0001',NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,0,'2026-10-22 14:30:44'),(16,'20240001','$2a$10$/1EfXwzeiTx1sKXBAXcTUONYN9qks8H9TxDoWtRMaBqc6Sxqlw0D2','张三',2,'20240001',1,'13800000000',NULL,NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,0,'2026-10-22 16:24:15'),(17,'IT001','$2a$10$dQ8JWtsw09XphtfcCh5v5.Pyu4c/HxqfizIlwxEbxrjTkJmdZZp7a','王五',1,'IT001',1,NULL,NULL,NULL,1,NULL,'','','',NULL,'','','','','','',0,0,'2026-10-22 17:48:57'),(18,'IT002','$2a$10$vZd45Ig82QzGsckoL3oXS.B.fJbwfu0Lhn/LBbyqBSNTjCENN7U1W','李老师',1,'T1002',1,'13800000000','teacher@example.edu.cn',NULL,0,NULL,'','','',NULL,'','','','','','',0,0,'2026-10-22 17:53:00');
/*!40000 ALTER TABLE `sys_user` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_user_role`
--

DROP TABLE IF EXISTS `sys_user_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户ID（→sys_user.id）',
  `role_id` bigint NOT NULL COMMENT '角色ID（→sys_role.id）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`,`role_id`)
) ENGINE=InnoDB AUTO_INCREMENT=128 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户-角色关联表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_user_role`
--

LOCK TABLES `sys_user_role` WRITE;
/*!40000 ALTER TABLE `sys_user_role` DISABLE KEYS */;
INSERT INTO `sys_user_role` VALUES (1,1,1),(15,16,6),(16,17,3),(17,18,4);
/*!40000 ALTER TABLE `sys_user_role` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-10-26  8:57:35
