-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: localhost    Database: stuwork_manager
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
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生活动';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `act_activity`
--

LOCK TABLES `act_activity` WRITE;
/*!40000 ALTER TABLE `act_activity` DISABLE KEYS */;
INSERT INTO `act_activity` VALUES (6,'1233',1,NULL,NULL,'2026-10-23 09:00:00','2026-10-23 11:00:00','2026-10-23 08:30:00',0,0,1,5,NULL,'2026-10-22 12:57:09','2026-10-22 12:57:11',0,1,4,0.0,0,30,30,0,30);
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
) ENGINE=InnoDB AUTO_INCREMENT=15 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动开放的 PU 角色档位';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `act_activity_pu_role`
--

LOCK TABLES `act_activity_pu_role` WRITE;
/*!40000 ALTER TABLE `act_activity_pu_role` DISABLE KEYS */;
INSERT INTO `act_activity_pu_role` VALUES (11,6,1,0.5),(12,6,2,1.0),(13,6,3,1.0),(14,6,4,2.0);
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
) ENGINE=InnoDB AUTO_INCREMENT=17 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动签到/签退二维码 token';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `act_checkin_token`
--

LOCK TABLES `act_checkin_token` WRITE;
/*!40000 ALTER TABLE `act_checkin_token` DISABLE KEYS */;
INSERT INTO `act_checkin_token` VALUES (4,6,'a980570d47524737a424f29fd63f6ebc',1,'2026-10-22 12:58:17',2,5,'2026-10-22 12:57:17'),(5,6,'97ec1e572a0c4317882ea24bdc0c292d',1,'2026-10-22 12:58:35',2,5,'2026-10-22 12:57:35'),(6,6,'6bbaa0c002b341cb813195e931f24700',1,'2026-10-22 12:59:26',2,5,'2026-10-22 12:58:26'),(7,6,'a565f217a5f24581a88f12d0c808e254',1,'2026-10-22 13:02:40',2,5,'2026-10-22 13:01:40'),(8,6,'78d3024537ea426382de37c4f042cecd',1,'2026-10-22 13:03:38',2,5,'2026-10-22 13:02:38'),(9,6,'232949b25dd148c6b104db88d1700dd8',1,'2026-10-22 13:03:54',2,5,'2026-10-22 13:02:54'),(10,6,'52feeb2b37284c7f822c0b53816d8cae',1,'2026-10-22 13:04:36',2,5,'2026-10-22 13:03:36'),(11,6,'51b3b1897d794f0abdef2d6019ac4647',1,'2026-10-22 13:04:40',2,5,'2026-10-22 13:03:40'),(12,6,'aeea6c035803435d91404c89228ba440',1,'2026-10-22 13:04:59',2,5,'2026-10-22 13:03:59'),(13,6,'411471454bed4e3f8bd48dd81abf5879',1,'2026-10-22 13:08:29',2,5,'2026-10-22 13:07:29'),(14,6,'a2ba4923932a42e6b6cb436f2eed6860',1,'2026-10-22 13:12:07',2,5,'2026-10-22 13:11:07'),(15,6,'bd1b12b7b2a1471d89efb0ffb3655340',1,'2026-10-22 13:32:52',2,5,'2026-10-22 13:31:52'),(16,6,'574582f096f647ca8d36c1979d3757e8',1,'2026-10-22 13:32:56',1,5,'2026-10-22 13:31:56');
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source` (`source_type`,`source_id`,`student_id`),
  KEY `idx_student_year` (`student_id`,`academic_year`,`status`),
  KEY `idx_source_status` (`source_type`,`source_id`,`status`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='PU 流水（待发放→已到账；撤销用负值冲正）';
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
  `role_code` varchar(30) NOT NULL COMMENT '角色编码，如 audience/player/organizer',
  `role_name` varchar(30) NOT NULL COMMENT '角色名称：观众/参赛者/组织者',
  `default_pu` decimal(4,1) NOT NULL DEFAULT '0.0' COMMENT '默认 PU（活动未覆盖时用它）',
  `sort` int NOT NULL DEFAULT '0' COMMENT '显示排序',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0启用 1停用',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`role_code`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动 PU 角色档位（管理员配置）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `act_pu_role`
--

LOCK TABLES `act_pu_role` WRITE;
/*!40000 ALTER TABLE `act_pu_role` DISABLE KEYS */;
INSERT INTO `act_pu_role` VALUES (1,'audience','观众',0.5,1,0,'到场观赛/旁听','2026-10-22 11:47:44'),(2,'player','参赛者',1.0,2,0,'上场参赛/登台演出','2026-10-22 11:47:44'),(3,'volunteer','志愿者',1.0,3,0,'现场服务与保障','2026-10-22 11:47:44'),(4,'organizer','组织者',2.0,4,0,'策划与执行（含社团干事）','2026-10-22 11:47:44');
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生公寓床位';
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生公寓楼栋';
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生公寓房间';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `apt_room`
--

LOCK TABLES `apt_room` WRITE;
/*!40000 ALTER TABLE `apt_room` DISABLE KEYS */;
/*!40000 ALTER TABLE `apt_room` ENABLE KEYS */;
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
) ENGINE=InnoDB AUTO_INCREMENT=43 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='测评指标表（树形）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_indicator`
--

LOCK TABLES `assess_indicator` WRITE;
/*!40000 ALTER TABLE `assess_indicator` DISABLE KEYS */;
INSERT INTO `assess_indicator` VALUES (1,0,'思想品德','IDEO',1,100.00,1,0,0,'2026-10-22 11:09:17'),(2,0,'学业成绩','ACAD',1,100.00,2,0,0,'2026-10-22 11:09:17'),(3,0,'身心素质','BODY',1,100.00,3,0,0,'2026-10-22 11:09:17'),(4,0,'实践能力','PRAC',1,100.00,4,0,0,'2026-10-22 11:09:17'),(11,1,'政治表现','IDEO-11',2,100.00,1,0,0,'2026-10-22 11:09:17'),(12,1,'道德修养','IDEO-12',2,100.00,2,0,0,'2026-10-22 11:09:17'),(13,1,'集体观念','IDEO-13',2,100.00,3,0,0,'2026-10-22 11:09:17'),(21,2,'课程成绩','ACAD-21',2,100.00,1,0,0,'2026-10-22 11:09:17'),(22,2,'学习态度','ACAD-22',2,100.00,2,0,0,'2026-10-22 11:09:17'),(31,3,'体质健康','BODY-31',2,100.00,1,0,0,'2026-10-22 11:09:17'),(32,3,'心理素质','BODY-32',2,100.00,2,0,0,'2026-10-22 11:09:17'),(41,4,'社会实践','PRAC-41',2,100.00,1,0,0,'2026-10-22 11:09:17'),(42,4,'创新创业','PRAC-42',2,100.00,2,0,0,'2026-10-22 11:09:17');
/*!40000 ALTER TABLE `assess_indicator` ENABLE KEYS */;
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='测评打分记录表';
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
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scheme_student` (`scheme_id`,`student_id`),
  KEY `idx_scheme_score` (`scheme_id`,`total_score`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='测评结果表（含排名）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_result`
--

LOCK TABLES `assess_result` WRITE;
/*!40000 ALTER TABLE `assess_result` DISABLE KEYS */;
/*!40000 ALTER TABLE `assess_result` ENABLE KEYS */;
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
  PRIMARY KEY (`id`),
  KEY `idx_year_term` (`academic_year`,`term`),
  KEY `idx_college` (`college_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='测评方案表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `assess_scheme`
--

LOCK TABLES `assess_scheme` WRITE;
/*!40000 ALTER TABLE `assess_scheme` DISABLE KEYS */;
/*!40000 ALTER TABLE `assess_scheme` ENABLE KEYS */;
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='方案-指标-权重表';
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评奖评优奖项表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `award_item`
--

LOCK TABLES `award_item` WRITE;
/*!40000 ALTER TABLE `award_item` DISABLE KEYS */;
INSERT INTO `award_item` VALUES (1,'2025-2026学年国家奖学金',1,1,8000.00,2,'2025-2026','2026-09-01','2026-10-31',NULL,NULL,NULL,1,0,1,'要求学年内无未解除处分；综测排名要求由学院按当年方案配置',0,'2026-10-22 11:09:17',1),(2,'2025-2026学年校级三好学生',2,3,0.00,5,'2025-2026','2026-09-01','2026-10-31',NULL,NULL,NULL,1,0,1,'德智体美劳全面发展，无未解除处分',0,'2026-10-22 11:09:17',1),(3,'2025-2026学年国家励志奖学金',1,1,5000.00,3,'2025-2026','2026-09-01','2026-10-31',NULL,NULL,NULL,1,1,1,'品学兼优且家庭经济困难（需已通过困难认定）',0,'2026-10-22 11:09:17',1);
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='危机处置过程表（时间线）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `crisis_action`
--

LOCK TABLES `crisis_action` WRITE;
/*!40000 ALTER TABLE `crisis_action` DISABLE KEYS */;
INSERT INTO `crisis_action` VALUES (1,1,'2026-09-01 16:00:00','陪同学生前往校心理咨询中心，安排每周一次面谈',2,'学生情绪初步稳定，同意接受辅导','2026-10-22 11:09:17'),(2,1,'2026-09-02 10:00:00','联系家长沟通情况，建立家校联动机制',2,'家长知情并配合，约定每周反馈','2026-10-22 11:09:17'),(3,2,'2026-09-03 10:30:00','在班级群发布澄清说明，并电话联系主要传播者',2,'传言停止扩散，学生情绪平稳','2026-10-22 11:09:17');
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='突发事件表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `crisis_incident`
--

LOCK TABLES `crisis_incident` WRITE;
/*!40000 ALTER TABLE `crisis_incident` DISABLE KEYS */;
INSERT INTO `crisis_incident` VALUES (1,'CJ20260901001',2,2,'某生情绪异常需心理干预','2026-09-01 14:20:00','学生宿舍 3 号楼','辅导员走访时发现某生连续多日情绪低落、拒绝交流，初步判断存在心理危机风险，已第一时间联系心理咨询中心。',1,1,1,'1',2,'2026-09-01 15:05:00',1,NULL,0,'2026-10-22 11:09:17'),(2,'CJ20260903001',3,1,'班级群内出现不实信息传播','2026-09-03 09:40:00','线上（班级群）','班级群内出现未经证实的校园管理传言，已由辅导员第一时间澄清并引导，未造成扩散。',NULL,1,1,NULL,2,'2026-09-03 10:10:00',2,NULL,0,'2026-10-22 11:09:17');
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
INSERT INTO `ddl_migration_done` VALUES ('lesson49_stage_migrate','2026-10-22 11:10:08'),('lesson49_status_normalize','2026-10-22 11:10:08');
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
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='班级表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `edu_class`
--

LOCK TABLES `edu_class` WRITE;
/*!40000 ALTER TABLE `edu_class` DISABLE KEYS */;
INSERT INTO `edu_class` (`id`, `class_code`, `college_id`, `major_id`, `counselor_id`, `grade`, `class_name`, `sort`, `status`, `deleted`, `create_time`) VALUES (1,'SE2401',1,1,NULL,'2024','2024级软件工程1班',1,0,0,'2026-10-22 11:09:16'),(2,'SE2402',1,1,NULL,'2024','2024级软件工程2班',2,0,0,'2026-10-22 11:09:16'),(3,'CS2401',1,2,NULL,'2024','2024级计算机科学与技术1班',3,0,0,'2026-10-22 11:09:16'),(4,'EN2401',2,3,NULL,'2024','2024级英语1班',4,0,0,'2026-10-22 11:09:16');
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学院表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `edu_college`
--

LOCK TABLES `edu_college` WRITE;
/*!40000 ALTER TABLE `edu_college` DISABLE KEYS */;
INSERT INTO `edu_college` (`id`, `college_code`, `college_name`, `sort`, `status`, `deleted`, `create_time`) VALUES (1,'CS','计算机学院',1,0,0,'2026-10-22 11:09:16'),(2,'FL','外国语学院',2,0,0,'2026-10-22 11:09:16'),(3,'BS','商学院',3,0,0,'2026-10-22 11:09:16');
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
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='专业表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `edu_major`
--

LOCK TABLES `edu_major` WRITE;
/*!40000 ALTER TABLE `edu_major` DISABLE KEYS */;
INSERT INTO `edu_major` (`id`, `major_code`, `major_name`, `college_id`, `sort`, `status`, `deleted`, `create_time`) VALUES (1,'SE','软件工程',1,1,0,0,'2026-10-22 11:09:16'),(2,'CS','计算机科学与技术',1,2,0,0,'2026-10-22 11:09:16'),(3,'EN','英语',2,1,0,0,'2026-10-22 11:09:16'),(4,'JP','日语',2,2,0,0,'2026-10-22 11:09:16'),(5,'AC','会计学',3,1,0,0,'2026-10-22 11:09:16'),(6,'MK','市场营销',3,2,0,0,'2026-10-22 11:09:16');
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='就业升学信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `employment_info`
--

LOCK TABLES `employment_info` WRITE;
/*!40000 ALTER TABLE `employment_info` DISABLE KEYS */;
INSERT INTO `employment_info` VALUES (1,1,1,1,'2025',1,'华为技术有限公司','Java开发工程师',NULL,NULL,18000.00,1,3,'2025-06-01 10:00:00',NULL,NULL,0,'2026-10-22 11:09:56',NULL),(2,2,1,1,'2025',2,NULL,NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,NULL,0,'2026-10-22 11:09:56',NULL),(3,3,1,1,'2025',3,'某市税务局','科员',NULL,NULL,NULL,1,3,'2025-06-02 14:00:00',NULL,NULL,0,'2026-10-22 11:09:56',NULL);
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='应征登记表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `enlist_record`
--

LOCK TABLES `enlist_record` WRITE;
/*!40000 ALTER TABLE `enlist_record` DISABLE KEYS */;
INSERT INTO `enlist_record` VALUES (1,1,1,1,'2025',3,'13800000001',NULL,3,3,'2025-06-10 10:00:00','视力与体能达标，同意推荐',2,'2025-06-15 14:00:00','符合应征条件，同意',NULL,NULL,NULL,'2025-09-01 09:00:00',0,'2026-10-22 11:09:53'),(2,1,1,1,'2026',1,'13800000001',NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,'2026-10-22 11:09:53'),(3,1,1,1,'2024',2,'13800000001',NULL,9,NULL,NULL,NULL,NULL,NULL,NULL,3,'2024-07-01 10:00:00','年龄不符合当年征集要求',NULL,0,'2026-10-22 11:09:53');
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='重点学生跟踪帮扶记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `keyed_record`
--

LOCK TABLES `keyed_record` WRITE;
/*!40000 ALTER TABLE `keyed_record` DISABLE KEYS */;
INSERT INTO `keyed_record` VALUES (1,1,'2026-09-02 15:00:00','与该生首次面谈，了解近期情绪状态与家庭情况',2,'学生愿意表达，同意每周一次面谈','2026-10-22 11:09:51'),(2,1,'2026-09-09 14:30:00','陪同学生前往校心理咨询中心，建立咨询档案',2,'咨询中心安排每周固定咨询','2026-10-22 11:09:51'),(3,2,'2026-06-20 10:00:00','组建学习帮扶小组，安排两门课程结对辅导',2,'辅导计划已开始执行','2026-10-22 11:09:51');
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='重点关注学生表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `keyed_student`
--

LOCK TABLES `keyed_student` WRITE;
/*!40000 ALTER TABLE `keyed_student` DISABLE KEYS */;
INSERT INTO `keyed_student` VALUES (1,1,1,1,1,2,'连续两周情绪低落、缺勤增多，已联系心理咨询中心介入，需持续跟踪观察。',0,NULL,NULL,NULL,2,0,'2026-10-22 11:09:51'),(2,1,1,1,2,1,'上学期两门课程不及格，已安排学习帮扶小组结对辅导，期末成绩回升后解除。',1,'期末两门课程全部通过，学业风险解除',2,'2026-07-05 10:00:00',2,0,'2026-10-22 11:09:51');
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='请假审批层级配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `leave_flow_level`
--

LOCK TABLES `leave_flow_level` WRITE;
/*!40000 ALTER TABLE `leave_flow_level` DISABLE KEYS */;
INSERT INTO `leave_flow_level` VALUES (1,1,'counselor',3.0,'默认一级审批：辅导员（≤3 天）','2026-10-22 11:09:16'),(2,2,'secretary',NULL,'默认二级审批：学工书记（超过 3 天，不设上限）','2026-10-22 11:09:16');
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学院宣传作品登记表（第 48 课）';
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
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='媒体平台字典表（第 48 课，替代旧 MediaPlatform 枚举）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `media_platform`
--

LOCK TABLES `media_platform` WRITE;
/*!40000 ALTER TABLE `media_platform` DISABLE KEYS */;
INSERT INTO `media_platform` (`id`, `name`, `sort_order`, `status`, `deleted`, `create_time`, `update_time`) VALUES (1,'外媒',1,1,0,'2026-10-22 11:10:05','2026-10-22 11:10:05'),(2,'学校网站',2,1,0,'2026-10-22 11:10:05','2026-10-22 11:10:05'),(3,'微信原创',3,1,0,'2026-10-22 11:10:05','2026-10-22 11:10:05'),(4,'抖音、视频号',4,1,0,'2026-10-22 11:10:05','2026-10-22 11:10:05'),(5,'云尚信息原创推文',5,1,0,'2026-10-22 11:10:05','2026-10-22 11:10:05');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='组织成立/解散申请';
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
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='组织成员';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `org_member`
--

LOCK TABLES `org_member` WRITE;
/*!40000 ALTER TABLE `org_member` DISABLE KEYS */;
INSERT INTO `org_member` VALUES (1,1,9,1,'2024-09-01',NULL,1,NULL,'2026-10-22 11:09:38',0),(2,1,2,1,'2024-09-01',NULL,1,NULL,'2026-10-22 11:09:38',0),(3,1,3,1,'2024-09-01',NULL,1,NULL,'2026-10-22 11:09:38',0),(4,1,10,3,'2024-09-01',NULL,1,NULL,'2026-10-22 11:09:38',0),(5,2,4,1,'2024-10-01',NULL,1,NULL,'2026-10-22 11:09:38',0),(6,2,5,2,'2024-10-01',NULL,1,NULL,'2026-10-22 11:09:38',0),(7,3,10,1,'2024-10-01',NULL,1,NULL,'2026-10-22 11:09:38',0),(8,4,1,1,'2026-09-01',NULL,1,NULL,'2026-10-22 11:09:38',0),(9,4,9,5,'2026-09-01',NULL,1,NULL,'2026-10-22 11:09:38',0);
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='入社/任职申请';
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
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生组织（社团/学生会）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `org_unit`
--

LOCK TABLES `org_unit` WRITE;
/*!40000 ALTER TABLE `org_unit` DISABLE KEYS */;
INSERT INTO `org_unit` (`id`, `unit_code`, `unit_name`, `unit_type`, `parent_id`, `college_id`, `advisor`, `description`, `founded_date`, `status`, `sort`, `create_time`, `update_time`, `deleted`) VALUES (1,'SU_CS','计算机学院学生会',2,0,1,'周书记',NULL,'2024-09-01',1,1,'2026-10-22 11:09:37','2026-10-22 11:09:37',0),(2,'SU_CS_ORG','组织部',2,1,1,'周书记',NULL,'2024-09-01',1,1,'2026-10-22 11:09:37','2026-10-22 11:09:37',0),(3,'SU_CS_PUB','宣传部',2,1,1,'周书记',NULL,'2024-09-01',1,2,'2026-10-22 11:09:37','2026-10-22 11:09:37',0),(4,'CLUB_CS','计算机协会',1,0,1,'张老师',NULL,'2023-09-01',1,3,'2026-10-22 11:09:37','2026-10-22 11:09:37',0),(5,'CLUB_BASKETBALL','篮球社',1,0,1,'赵老师',NULL,'2024-03-01',1,4,'2026-10-22 11:09:37','2026-10-22 11:09:37',0),(6,'LEAGUE_CS','计算机学院团委',3,0,1,'周书记','党委领导下的青年群团组织，统领学生会与社团工作，负责团员发展、推优入党。','2024-09-01',1,0,'2026-10-22 11:10:04','2026-10-22 11:10:04',0),(7,'LEAGUE_CS_ORG','团委组织部',3,6,1,NULL,'团员发展、团籍团费与推优入党材料初审。','2024-09-15',1,1,'2026-10-22 11:10:04','2026-10-22 11:10:04',0),(8,'LEAGUE_CS_VOL','志愿者工作部',3,6,1,NULL,'志愿服务组织与工时认定，承接公益类实践活动。','2024-09-15',1,2,'2026-10-22 11:10:04','2026-10-22 11:10:04',0);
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='入党发展材料（图片登记，第 49 课）';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `party_dev_material`
--

LOCK TABLES `party_dev_material` WRITE;
/*!40000 ALTER TABLE `party_dev_material` DISABLE KEYS */;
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
INSERT INTO `party_dev_step` VALUES (101,1,'入党申请书',1,1,NULL,0,'2026-10-22 11:10:08'),(102,1,'谈话',2,1,'递交入党申请书后一个月内完成谈话',0,'2026-10-22 11:10:08'),(103,1,'入党申请人公示',3,1,NULL,0,'2026-10-22 11:10:08'),(111,2,'双推会（党员推荐+群众推优）',2,1,NULL,0,'2026-10-22 11:10:08'),(112,2,'群众推优报告单',3,1,NULL,0,'2026-10-22 11:10:08'),(113,2,'拟吸收入党积极分子公示',4,1,NULL,0,'2026-10-22 11:10:08'),(114,2,'支委会研究确定入党积极分子',5,1,'支委会召开时间即确定积极分子时间',0,'2026-10-22 11:10:08'),(115,2,'积极分子备案报告',6,1,NULL,0,'2026-10-22 11:10:08'),(116,2,'积极分子备案批复',7,1,NULL,0,'2026-10-22 11:10:08'),(117,2,'指定培养联系人',8,1,NULL,0,'2026-10-22 11:10:08'),(118,2,'入党积极分子的培养考察',9,1,'含参加基层党校培训等；培养考察满1年后方可确定发展对象',0,'2026-10-22 11:10:08'),(120,3,'发展对象座谈会',1,1,NULL,0,'2026-10-22 11:10:08'),(121,3,'支委会讨论确定发展对象',2,1,NULL,0,'2026-10-22 11:10:08'),(122,3,'发展对象备案',3,1,NULL,0,'2026-10-22 11:10:08'),(123,3,'发展对象党委批复',4,1,'批复时间即确定发展对象时间',0,'2026-10-22 11:10:08'),(124,3,'确定入党介绍人',5,1,NULL,0,'2026-10-22 11:10:08'),(125,3,'写自传',6,1,'确定发展对象之后、政审之前',0,'2026-10-22 11:10:08'),(126,3,'函调政审',7,1,NULL,0,'2026-10-22 11:10:08'),(127,3,'发展对象公示',8,1,NULL,0,'2026-10-22 11:10:08'),(128,3,'政审综合报告',9,1,NULL,0,'2026-10-22 11:10:08'),(129,3,'集中培训',10,1,NULL,0,'2026-10-22 11:10:08'),(130,4,'支委会审查',1,1,NULL,0,'2026-10-22 11:10:08'),(131,4,'拟吸收预备党员的公示',2,1,NULL,0,'2026-10-22 11:10:08'),(132,4,'公示结果报告单',3,1,NULL,0,'2026-10-22 11:10:08'),(133,4,'预备预审请示',4,1,NULL,0,'2026-10-22 11:10:08'),(134,4,'预备预审意见',5,1,NULL,0,'2026-10-22 11:10:08'),(135,4,'写入党志愿书',6,1,NULL,0,'2026-10-22 11:10:08'),(136,4,'吸收预备党员支部党员大会',7,1,NULL,0,'2026-10-22 11:10:08'),(137,4,'宣誓',8,1,NULL,0,'2026-10-22 11:10:08'),(140,5,'预备期',1,0,'预备期一年，期满方可申请转正',0,'2026-10-22 11:10:08'),(141,5,'延长预备期',2,0,'可选：发生延长情况时上传决议材料',0,'2026-10-22 11:10:08'),(142,5,'继续教育考察',3,0,'可选：有继续考察安排时上传',0,'2026-10-22 11:10:08'),(143,5,'转正申请书',4,1,NULL,0,'2026-10-22 11:10:08'),(144,5,'政审考察期内预备党员的情况',5,1,NULL,0,'2026-10-22 11:10:08'),(145,5,'支委会提前讨论党员转正情况',6,1,NULL,0,'2026-10-22 11:10:08'),(146,5,'转正公示',7,1,NULL,0,'2026-10-22 11:10:08'),(147,5,'预备党员转正支部党员大会',8,1,NULL,0,'2026-10-22 11:10:08'),(148,5,'党委审批',9,1,'批复日期即转正为正式党员日期',0,'2026-10-22 11:10:08');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='入党流程推进记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `party_process`
--

LOCK TABLES `party_process` WRITE;
/*!40000 ALTER TABLE `party_process` DISABLE KEYS */;
INSERT INTO `party_process` VALUES (1,9,1,0,'2026-10-02',NULL,NULL,NULL,'2026-10-22 11:10:08');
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
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='党团员档案表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `party_profile`
--

LOCK TABLES `party_profile` WRITE;
/*!40000 ALTER TABLE `party_profile` DISABLE KEYS */;
INSERT INTO `party_profile` (`id`, `student_id`, `person_type`, `user_id`, `profile_type`, `branch_name`, `join_date`, `remark`, `deleted`, `create_time`) VALUES (1,9,2,3,1,'计算机学生第一党支部',NULL,'第49课E2E种子：入党流程档案',0,'2026-10-22 11:10:08');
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
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学生档案表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `stu_student`
--

LOCK TABLES `stu_student` WRITE;
/*!40000 ALTER TABLE `stu_student` DISABLE KEYS */;
INSERT INTO `stu_student` VALUES (1,5,'测试社团负责人',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,1,'2025',0,NULL,NULL,0,'2026-10-22 11:09:37'),(2,6,'王小明',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,1,'2024',0,NULL,NULL,0,'2026-10-22 11:09:37'),(3,7,'刘洋',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,1,'2024',0,NULL,NULL,0,'2026-10-22 11:09:37'),(4,8,'陈静',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,1,'2024',0,NULL,NULL,0,'2026-10-22 11:09:37'),(5,9,'赵蕾',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,1,'2024',0,NULL,NULL,0,'2026-10-22 11:09:37'),(9,3,'张三',1,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,1,'2024',0,NULL,NULL,0,'2026-10-22 11:09:37'),(10,4,'李四',2,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,2,'2024',0,NULL,NULL,0,'2026-10-22 11:09:37');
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
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统参数表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_config`
--

LOCK TABLES `sys_config` WRITE;
/*!40000 ALTER TABLE `sys_config` DISABLE KEYS */;
INSERT INTO `sys_config` VALUES (1,'system.name','学工管理系统','系统名称（登录页/顶栏展示）','2026-10-22 11:09:16'),(2,'system.pageSize','10','前端分页默认条数','2026-10-22 11:09:16'),(3,'student.profile.edit.enabled','false','是否允许学生提交个人信息变更申请','2026-10-22 11:10:14');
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
) ENGINE=InnoDB AUTO_INCREMENT=18 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典数据表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_dict_data`
--

LOCK TABLES `sys_dict_data` WRITE;
/*!40000 ALTER TABLE `sys_dict_data` DISABLE KEYS */;
INSERT INTO `sys_dict_data` VALUES (1,'gender','未知','0',1,0,NULL,'2026-10-22 11:09:16'),(2,'gender','男','1',2,0,NULL,'2026-10-22 11:09:16'),(3,'gender','女','2',3,0,NULL,'2026-10-22 11:09:16'),(4,'user_status','正常','0',1,0,NULL,'2026-10-22 11:09:16'),(5,'user_status','停用','1',2,0,NULL,'2026-10-22 11:09:16'),(6,'leave_type','病假','sick',1,0,NULL,'2026-10-22 11:09:16'),(7,'leave_type','事假','personal',2,0,NULL,'2026-10-22 11:09:16'),(8,'leave_type','公假','official',3,0,NULL,'2026-10-22 11:09:16'),(9,'fund_type','助学金','grant',1,0,NULL,'2026-10-22 11:09:16'),(10,'fund_type','励志奖学金','inspire',2,0,NULL,'2026-10-22 11:09:16'),(11,'fund_type','困难补助','subsidy',3,0,NULL,'2026-10-22 11:09:16'),(12,'fund_type','学费减免','reduction',4,0,NULL,'2026-10-22 11:09:16'),(13,'fund_type','助学贷款','loan',5,0,NULL,'2026-10-22 11:09:16'),(14,'difficulty_level','特别困难','special',1,0,NULL,'2026-10-22 11:09:16'),(15,'difficulty_level','比较困难','comparative',2,0,NULL,'2026-10-22 11:09:16'),(16,'difficulty_level','一般困难','general',3,0,NULL,'2026-10-22 11:09:16');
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
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='字典类型表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_dict_type`
--

LOCK TABLES `sys_dict_type` WRITE;
/*!40000 ALTER TABLE `sys_dict_type` DISABLE KEYS */;
INSERT INTO `sys_dict_type` VALUES (1,'gender','性别',0,'通用性别字典','2026-10-22 11:09:16'),(2,'user_status','用户状态',0,'0正常 1停用','2026-10-22 11:09:16'),(3,'leave_type','请假类型',0,'学生请假业务','2026-10-22 11:09:16'),(4,'fund_type','资助项目类型',0,'资助工作模块','2026-10-22 11:09:16'),(5,'difficulty_level','困难等级',0,'困难认定结果等级','2026-10-22 11:09:16');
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
) ENGINE=InnoDB AUTO_INCREMENT=137 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='菜单权限表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_menu`
--

LOCK TABLES `sys_menu` WRITE;
/*!40000 ALTER TABLE `sys_menu` DISABLE KEYS */;
INSERT INTO `sys_menu` VALUES (1,0,'系统管理','D','/system',NULL,1,0,'2026-10-22 11:09:16'),(2,1,'用户管理','C','/system/user','system:user:list',1,0,'2026-10-22 11:09:16'),(3,1,'角色管理','C','/system/role','system:role:list',2,0,'2026-10-22 11:09:16'),(4,2,'用户新增','F',NULL,'system:user:add',1,0,'2026-10-22 11:09:16'),(5,2,'用户删除','F',NULL,'system:user:delete',2,0,'2026-10-22 11:09:16'),(6,3,'角色新增','F',NULL,'system:role:add',1,0,'2026-10-22 11:09:16'),(7,3,'角色删除','F',NULL,'system:role:delete',2,0,'2026-10-22 11:09:16'),(11,2,'用户修改','F',NULL,'system:user:update',4,0,'2026-10-22 11:09:16'),(12,1,'字典管理','C','/system/dict','system:dict:list',3,0,'2026-10-22 11:09:16'),(13,12,'字典新增','F',NULL,'system:dict:add',1,0,'2026-10-22 11:09:16'),(14,12,'字典修改','F',NULL,'system:dict:update',2,0,'2026-10-22 11:09:16'),(15,12,'字典删除','F',NULL,'system:dict:delete',3,0,'2026-10-22 11:09:16'),(16,1,'参数管理','C','/system/config','system:config:list',4,0,'2026-10-22 11:09:16'),(17,16,'参数新增','F',NULL,'system:config:add',1,0,'2026-10-22 11:09:16'),(18,16,'参数修改','F',NULL,'system:config:update',2,0,'2026-10-22 11:09:16'),(19,16,'参数删除','F',NULL,'system:config:delete',3,0,'2026-10-22 11:09:16'),(20,1,'日志管理','C','/system/log','system:operlog:list',5,0,'2026-10-22 11:09:16'),(21,1,'学院管理','C','/system/college','system:college:list',6,0,'2026-10-22 11:09:16'),(22,21,'学院新增','F',NULL,'system:college:add',1,0,'2026-10-22 11:09:16'),(23,21,'学院修改','F',NULL,'system:college:update',2,0,'2026-10-22 11:09:16'),(24,21,'学院删除','F',NULL,'system:college:delete',3,0,'2026-10-22 11:09:16'),(25,1,'专业管理','C','/system/major','system:major:list',7,0,'2026-10-22 11:09:16'),(26,25,'专业新增','F',NULL,'system:major:add',1,0,'2026-10-22 11:09:16'),(27,25,'专业修改','F',NULL,'system:major:update',2,0,'2026-10-22 11:09:16'),(28,25,'专业删除','F',NULL,'system:major:delete',3,0,'2026-10-22 11:09:16'),(29,1,'班级管理','C','/system/class','system:class:list',8,0,'2026-10-22 11:09:16'),(30,29,'班级新增','F',NULL,'system:class:add',1,0,'2026-10-22 11:09:16'),(31,29,'班级修改','F',NULL,'system:class:update',2,0,'2026-10-22 11:09:16'),(32,29,'班级删除','F',NULL,'system:class:delete',3,0,'2026-10-22 11:09:16'),(33,1,'学生管理','C','/system/student','system:student:list',9,0,'2026-10-22 11:09:16'),(34,33,'学生新增','F',NULL,'system:student:add',1,0,'2026-10-22 11:09:16'),(35,33,'学生修改','F',NULL,'system:student:update',2,0,'2026-10-22 11:09:16'),(36,33,'学生删除','F',NULL,'system:student:delete',3,0,'2026-10-22 11:09:16'),(37,0,'请假管理','C','/leave','leave:apply',2,0,'2026-10-22 11:09:16'),(38,37,'请假审批','F',NULL,'leave:approve',1,0,'2026-10-22 11:09:16'),(39,0,'违纪管理','C','/disc','disc:case:list',3,0,'2026-10-22 11:09:16'),(40,39,'事件登记','F',NULL,'disc:case:add',1,0,'2026-10-22 11:09:16'),(41,39,'处分决定','F',NULL,'disc:decision:add',2,0,'2026-10-22 11:09:16'),(42,39,'申诉提交','F',NULL,'disc:appeal:add',3,0,'2026-10-22 11:09:16'),(43,39,'解除审批','F',NULL,'disc:remove:approve',4,0,'2026-10-22 11:09:16'),(44,39,'解除申请','F',NULL,'disc:remove:add',5,0,'2026-10-22 11:09:16'),(45,39,'申诉处理','F',NULL,'disc:appeal:handle',6,0,'2026-10-22 11:09:16'),(46,0,'资助管理','C','/aid','aid:fund:list',4,0,'2026-10-22 11:09:16'),(47,46,'项目新增','F',NULL,'aid:fund:add',1,0,'2026-10-22 11:09:16'),(48,46,'项目编辑','F',NULL,'aid:fund:update',2,0,'2026-10-22 11:09:16'),(49,46,'项目删除','F',NULL,'aid:fund:delete',3,0,'2026-10-22 11:09:16'),(50,46,'项目操作','F',NULL,'aid:fund:operate',4,0,'2026-10-22 11:09:16'),(51,46,'认定申请','F',NULL,'aid:difficulty:apply',5,0,'2026-10-22 11:09:16'),(52,46,'认定列表','F',NULL,'aid:difficulty:list',6,0,'2026-10-22 11:09:16'),(53,46,'资助申请','F',NULL,'aid:apply:apply',7,0,'2026-10-22 11:09:16'),(54,46,'申请列表','F',NULL,'aid:apply:list',8,0,'2026-10-22 11:09:16'),(55,46,'资助评审','F',NULL,'aid:review:add',9,0,'2026-10-22 11:09:16'),(56,0,'党员管理','C','/party','party:profile:list',5,0,'2026-10-22 11:09:16'),(57,56,'档案管理','F',NULL,'party:profile:add',1,0,'2026-10-22 11:09:16'),(58,56,'流程推进','F',NULL,'party:process:advance',2,0,'2026-10-22 11:09:16'),(59,0,'综合素质测评','C','/assess','assess:scheme:list',6,0,'2026-10-22 11:09:17'),(60,59,'方案管理','F',NULL,'assess:scheme:manage',1,0,'2026-10-22 11:09:17'),(61,59,'指标维护','F',NULL,'assess:indicator:manage',2,0,'2026-10-22 11:09:17'),(62,59,'打分录入','F',NULL,'assess:record:add',3,0,'2026-10-22 11:09:17'),(63,59,'结果查询','F',NULL,'assess:result:list',4,0,'2026-10-22 11:09:17'),(64,59,'结果发布','F',NULL,'assess:result:publish',5,0,'2026-10-22 11:09:17'),(65,0,'评奖评优','C','/award','award:item:list',7,0,'2026-10-22 11:09:17'),(66,65,'奖项管理','F',NULL,'award:item:manage',1,0,'2026-10-22 11:09:17'),(67,65,'申请推荐','F',NULL,'award:apply:add',2,0,'2026-10-22 11:09:17'),(68,65,'审核','F',NULL,'award:review:handle',3,0,'2026-10-22 11:09:17'),(69,65,'结果查询','F',NULL,'award:result:list',4,0,'2026-10-22 11:09:17'),(70,65,'结果发布','F',NULL,'award:result:publish',5,0,'2026-10-22 11:09:17'),(71,0,'危机处理','C','/crisis','crisis:incident:list',8,0,'2026-10-22 11:09:17'),(72,71,'事件上报','F',NULL,'crisis:incident:add',1,0,'2026-10-22 11:09:17'),(73,71,'处置记录','F',NULL,'crisis:action:add',2,0,'2026-10-22 11:09:17'),(74,71,'处置流转','F',NULL,'crisis:incident:handle',3,0,'2026-10-22 11:09:17'),(75,71,'总结复盘','F',NULL,'crisis:summary:add',4,0,'2026-10-22 11:09:17'),(76,71,'统计分析','F',NULL,'crisis:incident:stats',5,0,'2026-10-22 11:09:17'),(77,3,'角色修改','F',NULL,'system:role:update',3,0,'2026-10-22 11:09:17'),(78,3,'分配菜单','F',NULL,'system:role:assign',4,0,'2026-10-22 11:09:17'),(79,2,'分配角色','F',NULL,'system:user:assign',3,0,'2026-10-22 11:09:17'),(80,56,'编辑档案','F',NULL,'party:profile:update',3,0,'2026-10-22 11:09:31'),(81,56,'删除档案','F',NULL,'party:profile:delete',4,0,'2026-10-22 11:09:31'),(82,0,'活动管理','C','/activity','activity:list',6,0,'2026-10-22 11:09:35'),(83,82,'活动维护','F',NULL,'activity:manage',1,0,'2026-10-22 11:09:35'),(84,82,'报名名单','F',NULL,'activity:signup:list',2,0,'2026-10-22 11:09:35'),(85,0,'我的活动','C','/my-activity','activity:signup',7,0,'2026-10-22 11:09:35'),(86,0,'社团学生会管理','C','/org','org:list',8,0,'2026-10-22 11:09:37'),(87,86,'组织维护','F',NULL,'org:manage',1,0,'2026-10-22 11:09:37'),(88,86,'成员名单','F',NULL,'org:member:list',2,0,'2026-10-22 11:09:37'),(89,86,'成员维护','F',NULL,'org:member:manage',3,0,'2026-10-22 11:09:37'),(90,0,'我的组织','C','/my-org','org:my',9,0,'2026-10-22 11:09:37'),(91,86,'组织申请','F',NULL,'org:apply',4,0,'2026-10-22 11:09:37'),(92,86,'组织审批','F',NULL,'org:approve',5,0,'2026-10-22 11:09:37'),(93,0,'重点关注','C','/keyed','keyed:case:list',10,0,'2026-10-22 11:09:51'),(94,93,'建档','F',NULL,'keyed:case:add',1,0,'2026-10-22 11:09:51'),(95,93,'编辑','F',NULL,'keyed:case:update',2,0,'2026-10-22 11:09:51'),(96,93,'解除','F',NULL,'keyed:case:resolve',3,0,'2026-10-22 11:09:51'),(97,93,'跟踪记录','F',NULL,'keyed:record:add',4,0,'2026-10-22 11:09:51'),(98,93,'删除','F',NULL,'keyed:case:delete',5,0,'2026-10-22 11:09:51'),(99,0,'征兵入伍','C','/enlist','enlist:apply',11,0,'2026-10-22 11:09:53'),(100,0,'征兵管理','C','/enlist-admin','enlist:record:list',12,0,'2026-10-22 11:09:53'),(101,100,'初审','F',NULL,'enlist:record:confirm',1,0,'2026-10-22 11:09:53'),(102,100,'终审/驳回','F',NULL,'enlist:record:audit',2,0,'2026-10-22 11:09:53'),(103,100,'标记入伍','F',NULL,'enlist:record:complete',3,0,'2026-10-22 11:09:53'),(104,0,'媒体宣传','C','/media','media:article:list',13,0,'2026-10-22 11:09:55'),(106,104,'登记作品','F',NULL,'media:article:add',1,0,'2026-10-22 11:09:55'),(107,104,'编辑作品','F',NULL,'media:article:edit',2,0,'2026-10-22 11:09:55'),(108,104,'删除作品','F',NULL,'media:article:delete',3,0,'2026-10-22 11:09:55'),(109,0,'就业升学填报','C','/employment','employment:fill',15,0,'2026-10-22 11:09:56'),(110,0,'就业升学管理','C','/employment-admin','employment:list',16,0,'2026-10-22 11:09:56'),(111,110,'确认','F',NULL,'employment:confirm',1,0,'2026-10-22 11:09:56'),(112,104,'平台查看','F',NULL,'media:platform:list',4,0,'2026-10-22 11:10:05'),(113,0,'公告通知','C','/notice','notice:list',17,0,'2026-10-22 11:10:02'),(114,113,'公告管理','F',NULL,'notice:manage',1,0,'2026-10-22 11:10:02'),(115,104,'平台删除','F',NULL,'media:platform:delete',7,0,'2026-10-22 11:10:05'),(116,104,'平台新增','F',NULL,'media:platform:add',5,0,'2026-10-22 11:10:05'),(117,104,'平台编辑','F',NULL,'media:platform:edit',6,0,'2026-10-22 11:10:05'),(119,0,'我的入党','C','/my-party','party:my:develop',6,0,'2026-10-22 11:10:08'),(121,56,'材料上传','F',NULL,'party:material:add',10,0,'2026-10-22 11:10:08'),(122,56,'材料编辑','F',NULL,'party:material:edit',11,0,'2026-10-22 11:10:08'),(123,56,'材料删除','F',NULL,'party:material:delete',12,0,'2026-10-22 11:10:08'),(124,56,'材料审核','F',NULL,'party:material:audit',13,0,'2026-10-22 11:10:08'),(125,119,'提交阶段审核','F',NULL,'party:process:apply',1,0,'2026-10-22 11:10:08'),(126,119,'递交入党申请书','F',NULL,'party:apply:submit',2,0,'2026-10-22 11:10:08'),(127,1,'教师管理','C','/teacher','system:teacher:list',10,0,'2026-10-22 11:10:14'),(128,127,'教师新增','F',NULL,'system:teacher:add',1,0,'2026-10-22 11:10:14'),(129,127,'教师编辑','F',NULL,'system:teacher:update',2,0,'2026-10-22 11:10:14'),(130,127,'教师删除','F',NULL,'system:teacher:delete',3,0,'2026-10-22 11:10:14'),(131,127,'教师导入','F',NULL,'system:teacher:import',4,0,'2026-10-22 11:10:14'),(132,127,'教师导出','F',NULL,'system:teacher:export',5,0,'2026-10-22 11:10:14'),(133,1,'公寓管理','C','/apartment','apartment:list',11,0,'2026-10-22 11:10:14'),(134,133,'公寓维护','F',NULL,'apartment:manage',1,0,'2026-10-22 11:10:14'),(135,133,'入住办理','F',NULL,'apartment:assign',2,0,'2026-10-22 11:10:14'),(136,1,'活动PU档位','C','/pu-role','activity:pu:role',20,0,'2026-10-22 11:47:45');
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内消息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_message`
--

LOCK TABLES `sys_message` WRITE;
/*!40000 ALTER TABLE `sys_message` DISABLE KEYS */;
INSERT INTO `sys_message` VALUES (1,3,'组织成立申请已通过','你的组织成立申请（ID=1，联调审批测试社团）已通过，你已被设为该组织负责人。',1,'2026-10-22 12:11:45'),(2,5,'入社申请已通过','你的入社申请（ID=1，篮球社）已通过，你已成为该组织成员。',0,'2026-10-22 12:13:01');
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='公告通知';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_notice`
--

LOCK TABLES `sys_notice` WRITE;
/*!40000 ALTER TABLE `sys_notice` DISABLE KEYS */;
INSERT INTO `sys_notice` VALUES (1,'欢迎使用学工管理系统','系统已上线请假、违纪、资助、党团、综测、评奖、危机、活动、组织等模块，请按需使用。',1,1,1,NULL,'2026-10-22 11:10:03',0,'2026-10-22 11:10:03'),(2,'计算机学院本学期评奖通知','请符合条件同学在申报期内通过\"评奖评优\"提交申请，逾期不再受理。',2,1,267,1,'2026-10-22 11:10:03',0,'2026-10-22 11:10:03');
/*!40000 ALTER TABLE `sys_notice` ENABLE KEYS */;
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
) ENGINE=InnoDB AUTO_INCREMENT=153 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_oper_log`
--

LOCK TABLES `sys_oper_log` WRITE;
/*!40000 ALTER TABLE `sys_oper_log` DISABLE KEYS */;
INSERT INTO `sys_oper_log` VALUES (1,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,132,'2026-10-22 11:10:29'),(2,NULL,'stuadmin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"stuadmin\"}]','127.0.0.1',0,'账号或密码错误',2,'2026-10-22 11:44:17'),(3,NULL,'stuadmin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"stuadmin\"}]','127.0.0.1',0,'账号或密码错误',2,'2026-10-22 11:44:38'),(4,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,106,'2026-10-22 11:45:21'),(5,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,144,'2026-10-22 11:45:28'),(6,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,116,'2026-10-22 11:46:45'),(7,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,129,'2026-10-22 11:47:17'),(8,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,89,'2026-10-22 11:48:15'),(9,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,96,'2026-10-22 11:48:24'),(10,1,'admin','活动管理','创建活动','ActivityController.create','[{\"capacity\":20,\"category\":1,\"checkinAdvanceMinutes\":30,\"checkinDelayMinutes\":30,\"checkoutAdvanceMinutes\":0,\"checkoutDelayMinutes\":30,\"collegeId\":1,\"content\":null,\"endTime\":\"2026-10-23T11:00:00\",\"location\":\"测试场地\",\"needCheckout\":1,\"orgUnitId\":null,\"puScore\":0,\"remark\":null,\"signupDeadline\":\"2026-10-23T08:30:00\",\"startTime\":\"2026-10-23T09:00:00\",\"title\":\"前端联调测试活动\"}]','127.0.0.1',1,NULL,16,'2026-10-22 11:48:25'),(11,1,'admin','活动管理','发布活动','ActivityController.publish','[1]','127.0.0.1',1,NULL,7,'2026-10-22 11:48:26'),(12,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,9,'2026-10-22 11:52:07'),(13,2,'dean','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"dean\"}]','127.0.0.1',1,NULL,89,'2026-10-22 11:52:14'),(14,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,3,'2026-10-22 11:52:23'),(15,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,105,'2026-10-22 11:52:29'),(16,1,'admin','教师管理','新增教师','TeacherController.create','[{\"address\":\"\",\"birthDate\":null,\"collegeId\":1,\"department\":\"\",\"education\":\"\",\"email\":\"\",\"emergencyContact\":\"\",\"emergencyPhone\":\"\",\"gender\":0,\"hireDate\":null,\"idCard\":\"******\",\"jobTitle\":\"\",\"officeLocation\":\"\",\"phone\":\"******\",\"realName\":\"lisi\",\"roleCode\":\"counselor\",\"specialty\":\"\",\"status\":0,\"userNo\":\"D0002\"}]','127.0.0.1',1,NULL,125,'2026-10-22 11:53:22'),(17,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,1,'2026-10-22 11:53:32'),(18,4,'lisi','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"lisi\"}]','127.0.0.1',1,NULL,164,'2026-10-22 11:53:37'),(19,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-22 11:54:01'),(20,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,154,'2026-10-22 11:54:08'),(21,1,'admin','用户管理','彻底删除用户','SysUserController.deleteHard','[4]','127.0.0.1',1,NULL,14,'2026-10-22 11:54:28'),(22,1,'admin','用户管理','编辑用户','SysUserController.update','[10,{\"address\":null,\"avatarUrl\":null,\"birthDate\":null,\"collegeId\":1,\"department\":null,\"education\":null,\"email\":null,\"emergencyContact\":null,\"emergencyPhone\":null,\"gender\":null,\"hireDate\":null,\"idCard\":null,\"jobTitle\":null,\"officeLocation\":null,\"password\":null,\"phone\":null,\"realName\":\"李四\",\"specialty\":null,\"status\":0,\"userNo\":\"D0002\",\"userType\":1,\"username\":null}]','127.0.0.1',1,NULL,14,'2026-10-22 11:54:41'),(23,1,'admin','用户管理','编辑用户','SysUserController.update','[5,{\"address\":null,\"avatarUrl\":null,\"birthDate\":null,\"collegeId\":1,\"department\":null,\"education\":null,\"email\":null,\"emergencyContact\":null,\"emergencyPhone\":null,\"gender\":null,\"hireDate\":null,\"idCard\":null,\"jobTitle\":null,\"officeLocation\":null,\"password\":null,\"phone\":\"******\",\"realName\":\"测试社团负责人\",\"specialty\":null,\"status\":0,\"userNo\":\"club\",\"userType\":2,\"username\":null}]','127.0.0.1',1,NULL,5,'2026-10-22 11:55:09'),(24,1,'admin','用户管理','编辑用户','SysUserController.update','[5,{\"address\":null,\"avatarUrl\":null,\"birthDate\":null,\"collegeId\":1,\"department\":null,\"education\":null,\"email\":null,\"emergencyContact\":null,\"emergencyPhone\":null,\"gender\":null,\"hireDate\":null,\"idCard\":null,\"jobTitle\":null,\"officeLocation\":null,\"password\":null,\"phone\":\"******\",\"realName\":\"测试社团负责人\",\"specialty\":null,\"status\":0,\"userNo\":\"clubleader\",\"userType\":2,\"username\":null}]','127.0.0.1',1,NULL,5,'2026-10-22 11:56:34'),(25,1,'admin','用户管理','分配角色','SysUserController.assignRoles','[3,[6]]','127.0.0.1',1,NULL,11,'2026-10-22 11:56:59'),(26,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,1,'2026-10-22 11:57:34'),(27,5,'clubleader','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"clubleader\"}]','127.0.0.1',1,NULL,162,'2026-10-22 11:57:41'),(28,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,1,'2026-10-22 11:57:54'),(29,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,182,'2026-10-22 11:57:59'),(30,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,1,'2026-10-22 11:58:33'),(31,5,'clubleader','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"clubleader\"}]','127.0.0.1',1,NULL,132,'2026-10-22 11:58:36'),(32,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-22 11:59:01'),(33,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,124,'2026-10-22 11:59:04'),(34,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,148,'2026-10-22 12:05:36'),(35,3,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"zhangsan\"}]','127.0.0.1',1,NULL,98,'2026-10-22 12:06:21'),(36,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,717,'2026-10-22 12:06:33'),(37,1,'admin','活动管理','创建活动','ActivityController.create','[{\"capacity\":20,\"category\":1,\"checkinAdvanceMinutes\":null,\"checkinDelayMinutes\":null,\"checkoutAdvanceMinutes\":null,\"checkoutDelayMinutes\":null,\"collegeId\":1,\"content\":\"用于验证我的活动报名流程\",\"endTime\":\"2026-10-23T10:06:32\",\"location\":\"联调场地\",\"needCheckout\":0,\"orgUnitId\":null,\"puScore\":0.5,\"remark\":null,\"signupDeadline\":\"2026-10-23T04:06:32\",\"startTime\":\"2026-10-23T06:06:32\",\"title\":\"E2E联调活动\"}]','127.0.0.1',1,NULL,7,'2026-10-22 12:06:33'),(38,1,'admin','活动管理','发布活动','ActivityController.publish','[2]','127.0.0.1',1,NULL,9,'2026-10-22 12:06:33'),(39,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[2,{\"roles\":[{\"puRoleId\":1,\"puScore\":1}]}]','127.0.0.1',1,NULL,17,'2026-10-22 12:06:33'),(40,3,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"zhangsan\"}]','127.0.0.1',1,NULL,137,'2026-10-22 12:06:34'),(41,3,'zhangsan','活动管理','活动报名','ActivityController.signup','[2,{\"puRoleId\":1}]','127.0.0.1',1,NULL,19,'2026-10-22 12:06:36'),(42,3,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"zhangsan\"}]','127.0.0.1',1,NULL,131,'2026-10-22 12:07:05'),(43,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,611,'2026-10-22 12:08:18'),(44,1,'admin','社团与学生会','新建组织','OrgController.createUnit','[{\"advisor\":null,\"collegeId\":1,\"description\":null,\"foundedDate\":null,\"parentId\":6,\"sort\":null,\"unitCode\":null,\"unitName\":\"页面联调测试组织\",\"unitType\":1}]','127.0.0.1',0,'社团不支持上级组织',12,'2026-10-22 12:08:19'),(45,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,88,'2026-10-22 12:09:39'),(46,1,'admin','社团与学生会','新建组织','OrgController.createUnit','[{\"advisor\":null,\"collegeId\":1,\"description\":null,\"foundedDate\":null,\"parentId\":null,\"sort\":null,\"unitCode\":null,\"unitName\":\"页面联调测试组织\",\"unitType\":1}]','127.0.0.1',1,NULL,11,'2026-10-22 12:09:41'),(47,1,'admin','社团与学生会','添加组织成员','OrgController.addMember','[9,{\"joinDate\":null,\"memberRole\":5,\"remark\":null,\"studentId\":9}]','127.0.0.1',1,NULL,14,'2026-10-22 12:09:44'),(48,5,'clubleader','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"clubleader\"}]','127.0.0.1',1,NULL,217,'2026-10-22 12:10:55'),(49,5,'clubleader','活动管理','创建活动','ActivityController.create','[{\"capacity\":0,\"category\":1,\"checkinAdvanceMinutes\":30,\"checkinDelayMinutes\":30,\"checkoutAdvanceMinutes\":0,\"checkoutDelayMinutes\":30,\"collegeId\":null,\"content\":null,\"endTime\":\"2026-10-23T11:00:00\",\"location\":null,\"needCheckout\":0,\"orgUnitId\":4,\"puScore\":0,\"remark\":null,\"signupDeadline\":\"2026-10-23T08:30:00\",\"startTime\":\"2026-10-23T09:00:00\",\"title\":\"社团负责人草稿测试\"}]','127.0.0.1',1,NULL,31,'2026-10-22 12:10:57'),(50,3,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"zhangsan\"}]','127.0.0.1',1,NULL,139,'2026-10-22 12:11:13'),(51,3,'zhangsan','社团与学生会','提交组织申请','OrgController.submitApply','[{\"advisor\":null,\"applyType\":1,\"parentId\":null,\"reason\":\"用于验证成立审批链路\",\"targetUnitId\":null,\"unitName\":\"联调审批测试社团\",\"unitType\":1}]','127.0.0.1',1,NULL,15,'2026-10-22 12:11:15'),(52,NULL,'secretary','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"secretary\"}]','127.0.0.1',0,'账号或密码错误',4,'2026-10-22 12:11:17'),(53,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,111,'2026-10-22 12:11:43'),(54,1,'admin','社团与学生会','审批组织申请','OrgController.approveApply','[1]','127.0.0.1',1,NULL,31,'2026-10-22 12:11:45'),(55,3,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"zhangsan\"}]','127.0.0.1',1,NULL,95,'2026-10-22 12:12:02'),(56,5,'clubleader','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"clubleader\"}]','127.0.0.1',1,NULL,123,'2026-10-22 12:12:56'),(57,5,'clubleader','社团与学生会','提交入社任职申请','OrgController.submitMemberApply','[{\"applyType\":1,\"reason\":\"希望加入篮球社\",\"targetRole\":null,\"unitId\":5}]','127.0.0.1',1,NULL,18,'2026-10-22 12:12:58'),(58,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,117,'2026-10-22 12:13:00'),(59,1,'admin','社团与学生会','审批成员申请','OrgController.approveMemberApply','[1]','127.0.0.1',1,NULL,17,'2026-10-22 12:13:01'),(60,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,149,'2026-10-22 12:21:25'),(61,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,6,'2026-10-22 12:21:40'),(62,5,'clubleader','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"clubleader\"}]','127.0.0.1',1,NULL,130,'2026-10-22 12:21:45'),(63,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,3,'2026-10-22 12:22:26'),(64,3,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"zhangsan\"}]','127.0.0.1',1,NULL,151,'2026-10-22 12:22:33'),(65,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,99,'2026-10-22 12:23:01'),(66,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-22 12:23:43'),(67,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,104,'2026-10-22 12:23:46'),(68,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"admin\"}]','127.0.0.1',1,NULL,137,'2026-10-22 12:26:40'),(69,1,'admin','活动PU档位','新增档位','PuRoleController.create','[{\"defaultPu\":1.5,\"remark\":\"联调验证用，稍后删除\",\"roleCode\":\"test_verify\",\"roleName\":\"联调测试档位\",\"sort\":99,\"status\":0}]','127.0.0.1',1,NULL,8,'2026-10-22 12:27:04'),(70,1,'admin','活动PU档位','编辑档位','PuRoleController.update','[5,{\"defaultPu\":1.5,\"remark\":\"联调验证用，稍后删除\",\"roleCode\":\"test_verify\",\"roleName\":\"联调测试档位-改\",\"sort\":99,\"status\":0}]','127.0.0.1',1,NULL,6,'2026-10-22 12:27:09'),(71,1,'admin','活动PU档位','删除档位','PuRoleController.delete','[5]','127.0.0.1',1,NULL,13,'2026-10-22 12:27:14'),(72,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-22 12:27:25'),(73,3,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"zhangsan\"}]','127.0.0.1',1,NULL,121,'2026-10-22 12:27:30'),(74,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"admin\"}]','127.0.0.1',1,NULL,123,'2026-10-22 12:27:51'),(75,1,'admin','活动管理','创建活动','ActivityController.create','[{\"capacity\":0,\"category\":1,\"checkinAdvanceMinutes\":120,\"checkinDelayMinutes\":180,\"checkoutAdvanceMinutes\":120,\"checkoutDelayMinutes\":180,\"collegeId\":1,\"content\":\"用于验证扫码签到与 PU 发放闭环，验证后取消。\",\"endTime\":\"2026-10-22T15:30:00\",\"location\":\"计算机学院一楼大厅\",\"needCheckout\":0,\"orgUnitId\":null,\"puScore\":2,\"remark\":null,\"signupDeadline\":\"2026-10-22T13:30:00\",\"startTime\":\"2026-10-22T12:00:00\",\"title\":\"【联调】PU 签到闭环验证\"}]','127.0.0.1',0,'报名截止时间不能晚于活动开始时间',6,'2026-10-22 12:28:02'),(76,1,'admin','活动管理','创建活动','ActivityController.create','[{\"capacity\":0,\"category\":1,\"checkinAdvanceMinutes\":120,\"checkinDelayMinutes\":180,\"checkoutAdvanceMinutes\":120,\"checkoutDelayMinutes\":180,\"collegeId\":1,\"content\":\"用于验证扫码签到与 PU 发放闭环，验证后取消。\",\"endTime\":\"2026-10-22T16:30:00\",\"location\":\"计算机学院一楼大厅\",\"needCheckout\":0,\"orgUnitId\":null,\"puScore\":2,\"remark\":null,\"signupDeadline\":\"2026-10-22T13:20:00\",\"startTime\":\"2026-10-22T13:30:00\",\"title\":\"【联调】PU 签到闭环验证\"}]','127.0.0.1',1,NULL,9,'2026-10-22 12:28:05'),(77,1,'admin','活动管理','发布活动','ActivityController.publish','[4]','127.0.0.1',1,NULL,8,'2026-10-22 12:28:09'),(78,1,'admin','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[4,{\"roles\":[{\"puRoleId\":1,\"puScore\":null},{\"puRoleId\":2,\"puScore\":1.5}]}]','127.0.0.1',1,NULL,13,'2026-10-22 12:28:13'),(79,3,'zhangsan','活动管理','活动报名','ActivityController.signup','[4,{\"puRoleId\":2}]','127.0.0.1',1,NULL,16,'2026-10-22 12:28:23'),(80,1,'admin','活动管理','生成签到码','ActivityCheckinController.checkinCode','[4,{\"purpose\":1}]','127.0.0.1',1,NULL,267,'2026-10-22 12:28:26'),(81,3,'zhangsan','活动管理','扫码签到','ActivityCheckinController.checkin','[{\"token\":\"97c6a8cb11a04b63b88c55d0ff32f3e4\"}]','127.0.0.1',1,NULL,13,'2026-10-22 12:28:32'),(82,1,'admin','活动管理','发放PU(多选)','ActivityPuController.issue','[4,{\"remark\":\"联调验证发放\",\"signupIds\":[2]}]','127.0.0.1',1,NULL,14,'2026-10-22 12:28:41'),(83,1,'admin','活动管理','编辑活动','ActivityController.update','[4,{\"capacity\":0,\"category\":1,\"checkinAdvanceMinutes\":120,\"checkinDelayMinutes\":180,\"checkoutAdvanceMinutes\":120,\"checkoutDelayMinutes\":180,\"collegeId\":1,\"content\":\"用于验证扫码签到与签退、PU 发放闭环，验证后清理。\",\"endTime\":\"2026-10-22T16:30:00\",\"location\":\"计算机学院一楼大厅\",\"needCheckout\":1,\"orgUnitId\":null,\"puScore\":2,\"remark\":null,\"signupDeadline\":\"2026-10-22T13:20:00\",\"startTime\":\"2026-10-22T13:30:00\",\"title\":\"【联调】PU 签到闭环验证\"}]','127.0.0.1',1,NULL,11,'2026-10-22 12:29:41'),(84,1,'admin','活动管理','生成签到码','ActivityCheckinController.checkinCode','[4,{\"purpose\":2}]','127.0.0.1',1,NULL,64,'2026-10-22 12:29:41'),(85,3,'zhangsan','活动管理','扫码签退','ActivityCheckinController.checkout','[{\"token\":\"cf06e53aff7449b5b254d0bf42ca6ffb\"}]','127.0.0.1',0,'当前不在签退时间内',4,'2026-10-22 12:29:47'),(86,1,'admin','活动管理','编辑活动','ActivityController.update','[4,{\"capacity\":0,\"category\":1,\"checkinAdvanceMinutes\":120,\"checkinDelayMinutes\":180,\"checkoutAdvanceMinutes\":120,\"checkoutDelayMinutes\":180,\"collegeId\":1,\"content\":\"用于验证扫码签到与签退、PU 发放闭环，验证后清理。\",\"endTime\":\"2026-10-22T12:35:00\",\"location\":\"计算机学院一楼大厅\",\"needCheckout\":1,\"orgUnitId\":null,\"puScore\":2,\"remark\":null,\"signupDeadline\":\"2026-10-22T11:50:00\",\"startTime\":\"2026-10-22T12:00:00\",\"title\":\"【联调】PU 签到闭环验证\"}]','127.0.0.1',1,NULL,8,'2026-10-22 12:29:51'),(87,1,'admin','活动管理','生成签到码','ActivityCheckinController.checkinCode','[4,{\"purpose\":2}]','127.0.0.1',1,NULL,69,'2026-10-22 12:29:51'),(88,3,'zhangsan','活动管理','扫码签退','ActivityCheckinController.checkout','[{\"token\":\"b2e67c501ea94f91a21c1eb18de0dbf8\"}]','127.0.0.1',1,NULL,6,'2026-10-22 12:29:56'),(89,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-22 12:40:08'),(90,5,'clubleader','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"clubleader\"}]','127.0.0.1',1,NULL,79,'2026-10-22 12:40:16'),(91,5,'clubleader','活动管理','创建活动','ActivityController.create','[{\"capacity\":0,\"category\":1,\"checkinAdvanceMinutes\":30,\"checkinDelayMinutes\":30,\"checkoutAdvanceMinutes\":0,\"checkoutDelayMinutes\":30,\"collegeId\":null,\"content\":null,\"endTime\":\"2026-10-23T11:00:00\",\"location\":null,\"needCheckout\":0,\"orgUnitId\":4,\"puScore\":0,\"remark\":null,\"signupDeadline\":\"2026-10-23T08:30:00\",\"startTime\":\"2026-10-23T09:00:00\",\"title\":\"PU档位联调测试活动\"}]','127.0.0.1',1,NULL,9,'2026-10-22 12:41:38'),(92,5,'clubleader','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[5,{\"roles\":[{\"puRoleId\":1,\"puScore\":0.5},{\"puRoleId\":2,\"puScore\":1.5},{\"puRoleId\":3,\"puScore\":1},{\"puRoleId\":4,\"puScore\":2}]}]','127.0.0.1',1,NULL,17,'2026-10-22 12:41:38'),(93,5,'clubleader','活动管理','编辑活动','ActivityController.update','[5,{\"capacity\":0,\"category\":1,\"checkinAdvanceMinutes\":30,\"checkinDelayMinutes\":30,\"checkoutAdvanceMinutes\":0,\"checkoutDelayMinutes\":30,\"collegeId\":null,\"content\":null,\"endTime\":\"2026-10-23T11:00:00\",\"location\":null,\"needCheckout\":0,\"orgUnitId\":4,\"puScore\":0,\"remark\":null,\"signupDeadline\":\"2026-10-23T08:30:00\",\"startTime\":\"2026-10-23T09:00:00\",\"title\":\"PU档位联调测试活动\"}]','127.0.0.1',1,NULL,14,'2026-10-22 12:42:11'),(94,5,'clubleader','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[5,{\"roles\":[{\"puRoleId\":1,\"puScore\":0.5},{\"puRoleId\":2,\"puScore\":1.5},{\"puRoleId\":3,\"puScore\":1}]}]','127.0.0.1',1,NULL,18,'2026-10-22 12:42:11'),(95,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,1,'2026-10-22 12:42:29'),(96,3,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"zhangsan\"}]','127.0.0.1',1,NULL,120,'2026-10-22 12:42:36'),(97,3,'zhangsan','社团与学生会','提交入社任职申请','OrgController.submitMemberApply','[{\"applyType\":1,\"reason\":\"非成员入社联调测试：希望加入篮球社参加日常训练。\",\"targetRole\":null,\"unitId\":5}]','127.0.0.1',1,NULL,11,'2026-10-22 12:42:49'),(98,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,156,'2026-10-22 12:45:47'),(99,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,5,'2026-10-22 12:46:34'),(100,NULL,'24软工3班班主任','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"24软工3班班主任\"}]','127.0.0.1',0,'账号或密码错误',4,'2026-10-22 12:46:39'),(101,3,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"zhangsan\"}]','127.0.0.1',1,NULL,88,'2026-10-22 12:46:50'),(102,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-22 12:54:17'),(103,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,98,'2026-10-22 12:54:20'),(104,1,'admin','用户管理','分配角色','SysUserController.assignRoles','[3,[6]]','127.0.0.1',1,NULL,7,'2026-10-22 12:54:29'),(105,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,1,'2026-10-22 12:54:32'),(106,3,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"zhangsan\"}]','127.0.0.1',1,NULL,85,'2026-10-22 12:54:35'),(107,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,3,'2026-10-22 12:54:50'),(108,3,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":false,\"username\":\"zhangsan\"}]','127.0.0.1',1,NULL,100,'2026-10-22 12:54:50'),(109,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,88,'2026-10-22 12:54:54'),(110,1,'admin','用户管理','分配角色','SysUserController.assignRoles','[3,[6,7]]','127.0.0.1',1,NULL,7,'2026-10-22 12:55:12'),(111,1,'admin','用户管理','分配角色','SysUserController.assignRoles','[3,[6]]','127.0.0.1',1,NULL,9,'2026-10-22 12:56:39'),(112,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,1,'2026-10-22 12:56:57'),(113,5,'clubleader','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"clubleader\"}]','127.0.0.1',1,NULL,108,'2026-10-22 12:56:59'),(114,5,'clubleader','活动管理','创建活动','ActivityController.create','[{\"capacity\":0,\"category\":1,\"checkinAdvanceMinutes\":30,\"checkinDelayMinutes\":30,\"checkoutAdvanceMinutes\":0,\"checkoutDelayMinutes\":30,\"collegeId\":null,\"content\":null,\"endTime\":\"2026-10-23T11:00:00\",\"location\":null,\"needCheckout\":0,\"orgUnitId\":4,\"puScore\":0,\"remark\":null,\"signupDeadline\":\"2026-10-23T08:30:00\",\"startTime\":\"2026-10-23T09:00:00\",\"title\":\"1233\"}]','127.0.0.1',1,NULL,13,'2026-10-22 12:57:09'),(115,5,'clubleader','活动管理','配置PU档位','PuRoleController.assignActivityRoles','[6,{\"roles\":[{\"puRoleId\":1,\"puScore\":0.5},{\"puRoleId\":2,\"puScore\":1},{\"puRoleId\":3,\"puScore\":1},{\"puRoleId\":4,\"puScore\":2}]}]','127.0.0.1',1,NULL,16,'2026-10-22 12:57:09'),(116,5,'clubleader','活动管理','发布活动','ActivityController.publish','[6]','127.0.0.1',1,NULL,10,'2026-10-22 12:57:12'),(117,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,145,'2026-10-22 12:57:18'),(118,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,77,'2026-10-22 12:57:35'),(119,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,35,'2026-10-22 12:58:26'),(120,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-22 12:59:55'),(121,5,'clubleader','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"clubleader\"}]','127.0.0.1',1,NULL,112,'2026-10-22 13:00:02'),(122,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,61,'2026-10-22 13:01:40'),(123,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,39,'2026-10-22 13:02:38'),(124,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,63,'2026-10-22 13:02:54'),(125,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,54,'2026-10-22 13:03:36'),(126,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,72,'2026-10-22 13:03:40'),(127,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,44,'2026-10-22 13:03:59'),(128,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,54,'2026-10-22 13:07:30'),(129,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,72,'2026-10-22 13:11:07'),(130,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,66,'2026-10-22 13:31:52'),(131,5,'clubleader','活动管理','生成签到码','ActivityCheckinController.checkinCode','[6,{\"purpose\":1}]','127.0.0.1',1,NULL,58,'2026-10-22 13:31:56'),(132,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,18,'2026-10-22 13:37:14'),(133,3,'zhangsan','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"zhangsan\"}]','127.0.0.1',1,NULL,95,'2026-10-22 13:37:18'),(134,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,1,'2026-10-22 13:37:33'),(135,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,86,'2026-10-22 13:37:36'),(136,3,'zhangsan','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"zhangsan\"}]','0:0:0:0:0:0:0:1',1,NULL,97,'2026-10-22 13:37:38'),(137,3,'zhangsan','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"zhangsan\"}]','0:0:0:0:0:0:0:1',1,NULL,106,'2026-10-22 13:37:41'),(138,3,'zhangsan','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"zhangsan\"}]','0:0:0:0:0:0:0:1',1,NULL,104,'2026-10-22 13:37:44'),(139,3,'zhangsan','认证','小程序登录','AuthController.loginToken','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":null,\"username\":\"zhangsan\"}]','0:0:0:0:0:0:0:1',1,NULL,92,'2026-10-22 13:37:47'),(140,1,'admin','社团与学生会','编辑组织成员','OrgController.updateMember','[8,{\"memberRole\":5,\"remark\":null,\"status\":1}]','127.0.0.1',1,NULL,16,'2026-10-22 13:37:55'),(141,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-22 13:38:01'),(142,5,'clubleader','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"clubleader\"}]','127.0.0.1',1,NULL,107,'2026-10-22 13:38:05'),(143,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,3,'2026-10-22 13:38:36'),(144,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,152,'2026-10-22 13:38:40'),(145,1,'admin','用户管理','分配角色','SysUserController.assignRoles','[5,[7,6]]','127.0.0.1',1,NULL,9,'2026-10-22 13:38:58'),(146,1,'admin','社团与学生会','编辑组织成员','OrgController.updateMember','[8,{\"memberRole\":1,\"remark\":null,\"status\":1}]','127.0.0.1',1,NULL,9,'2026-10-22 13:39:09'),(147,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,3,'2026-10-22 13:39:20'),(148,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,100,'2026-10-22 13:39:23'),(149,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,2,'2026-10-22 13:39:26'),(150,5,'clubleader','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"clubleader\"}]','127.0.0.1',1,NULL,117,'2026-10-22 13:39:31'),(151,NULL,NULL,'认证','用户退出','AuthController.logout','[]','127.0.0.1',1,NULL,1,'2026-10-22 13:40:04'),(152,1,'admin','认证','用户登录','AuthController.login','[{\"keyId\":null,\"nonce\":null,\"password\":\"******\",\"rememberMe\":true,\"username\":\"admin\"}]','127.0.0.1',1,NULL,84,'2026-10-22 13:40:23');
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
) ENGINE=InnoDB AUTO_INCREMENT=8 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_role`
--

LOCK TABLES `sys_role` WRITE;
/*!40000 ALTER TABLE `sys_role` DISABLE KEYS */;
INSERT INTO `sys_role` (`id`, `role_code`, `role_name`, `sort`, `status`, `deleted`, `remark`, `create_time`) VALUES (1,'admin','管理员',1,0,0,'系统管理专用角色：用户/角色/菜单/字典/配置/日志/组织架构','2026-10-22 11:09:16'),(2,'dean','院长',2,0,0,'业务权限最大角色：功能兜底放行，数据范围本院','2026-10-22 11:09:16'),(3,'secretary','学工书记',3,0,0,'学院级业务审核（本院数据范围）','2026-10-22 11:09:16'),(4,'counselor','辅导员',4,0,0,'班级级业务操作（本班数据范围）','2026-10-22 11:09:16'),(5,'student_admin','学生管理员',5,0,0,'学生岗管理员（本质仍是学生，本人数据范围）','2026-10-22 11:09:16'),(6,'student','学生',6,0,0,'学生本人：申请入口与进度查询','2026-10-22 11:09:16'),(7,'club_leader','社团负责人',5,0,0,'社团/学生会负责人：管本组织的事务；数据范围由 org_member.member_role 决定（第 35 课）','2026-10-22 11:09:37');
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
) ENGINE=InnoDB AUTO_INCREMENT=632 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色-菜单关联表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_role_menu`
--

LOCK TABLES `sys_role_menu` WRITE;
/*!40000 ALTER TABLE `sys_role_menu` DISABLE KEYS */;
INSERT INTO `sys_role_menu` VALUES (1,1,1),(2,1,2),(3,1,3),(4,1,4),(5,1,5),(6,1,6),(7,1,7),(8,1,11),(9,1,12),(10,1,13),(11,1,14),(12,1,15),(13,1,16),(14,1,17),(15,1,18),(16,1,19),(17,1,20),(18,1,21),(19,1,22),(20,1,23),(21,1,24),(22,1,25),(23,1,26),(24,1,27),(25,1,28),(26,1,29),(27,1,30),(28,1,31),(29,1,32),(144,1,33),(145,1,34),(146,1,35),(147,1,36),(139,1,37),(148,1,38),(140,1,39),(149,1,40),(150,1,41),(151,1,42),(152,1,43),(153,1,44),(154,1,45),(141,1,46),(155,1,47),(156,1,48),(157,1,49),(158,1,50),(159,1,51),(160,1,52),(161,1,53),(162,1,54),(163,1,55),(142,1,56),(164,1,57),(165,1,58),(143,1,59),(166,1,60),(167,1,61),(168,1,62),(169,1,63),(170,1,64),(233,1,65),(234,1,66),(235,1,67),(236,1,68),(237,1,69),(238,1,70),(255,1,71),(256,1,72),(257,1,73),(258,1,74),(259,1,75),(260,1,76),(262,1,77),(263,1,78),(264,1,79),(272,1,80),(273,1,81),(317,1,82),(318,1,83),(319,1,84),(320,1,85),(330,1,86),(335,1,87),(341,1,88),(346,1,89),(350,1,90),(354,1,91),(357,1,92),(390,1,93),(393,1,94),(397,1,95),(401,1,96),(405,1,97),(407,1,98),(420,1,99),(424,1,100),(427,1,101),(431,1,102),(434,1,103),(513,1,104),(517,1,106),(520,1,107),(523,1,108),(482,1,109),(486,1,110),(488,1,111),(527,1,112),(501,1,113),(504,1,114),(530,1,115),(533,1,116),(536,1,117),(543,1,119),(549,1,121),(555,1,122),(561,1,123),(565,1,124),(568,1,125),(571,1,126),(575,1,127),(578,1,128),(582,1,129),(585,1,130),(588,1,131),(591,1,132),(606,1,133),(609,1,134),(613,1,135),(619,1,136),(32,2,33),(33,2,34),(34,2,35),(35,2,36),(36,2,37),(37,2,38),(38,2,39),(39,2,40),(40,2,41),(41,2,42),(42,2,43),(43,2,44),(44,2,45),(45,2,46),(46,2,47),(47,2,48),(48,2,49),(49,2,50),(50,2,51),(51,2,52),(52,2,53),(53,2,54),(54,2,55),(55,2,56),(56,2,57),(57,2,58),(112,2,59),(113,2,60),(114,2,61),(118,2,62),(122,2,63),(124,2,64),(205,2,65),(206,2,66),(209,2,67),(211,2,68),(215,2,69),(217,2,70),(242,2,71),(244,2,72),(247,2,73),(250,2,74),(252,2,75),(254,2,76),(267,2,80),(270,2,81),(314,2,82),(329,2,86),(334,2,87),(340,2,88),(345,2,89),(356,2,92),(389,2,93),(392,2,94),(396,2,95),(400,2,96),(404,2,97),(406,2,98),(423,2,100),(426,2,101),(430,2,102),(433,2,103),(512,2,104),(516,2,106),(519,2,107),(522,2,108),(485,2,110),(526,2,112),(500,2,113),(503,2,114),(529,2,115),(532,2,116),(535,2,117),(548,2,121),(554,2,122),(560,2,123),(564,2,124),(574,2,127),(577,2,128),(581,2,129),(584,2,130),(587,2,131),(590,2,132),(605,2,133),(608,2,134),(612,2,135),(63,3,33),(297,3,34),(298,3,35),(300,3,36),(64,3,38),(65,3,39),(275,3,40),(66,3,41),(67,3,43),(68,3,45),(69,3,46),(277,3,47),(279,3,48),(280,3,49),(281,3,50),(70,3,52),(71,3,54),(72,3,55),(73,3,56),(74,3,57),(75,3,58),(111,3,59),(121,3,63),(123,3,64),(204,3,65),(210,3,68),(214,3,69),(216,3,70),(241,3,71),(246,3,73),(249,3,74),(251,3,75),(253,3,76),(266,3,80),(269,3,81),(315,3,82),(328,3,86),(333,3,87),(339,3,88),(344,3,89),(355,3,92),(388,3,93),(395,3,95),(399,3,96),(403,3,97),(422,3,100),(429,3,102),(432,3,103),(511,3,104),(515,3,106),(518,3,107),(521,3,108),(484,3,110),(525,3,112),(499,3,113),(502,3,114),(528,3,115),(531,3,116),(534,3,117),(547,3,121),(553,3,122),(559,3,123),(563,3,124),(573,3,127),(576,3,128),(580,3,129),(583,3,130),(586,3,131),(589,3,132),(604,3,133),(607,3,134),(611,3,135),(78,4,33),(79,4,34),(80,4,35),(299,4,36),(81,4,38),(82,4,39),(83,4,40),(84,4,46),(276,4,47),(278,4,48),(85,4,52),(86,4,54),(87,4,55),(88,4,56),(89,4,57),(110,4,59),(117,4,62),(120,4,63),(203,4,65),(208,4,67),(213,4,69),(240,4,71),(243,4,72),(245,4,73),(248,4,74),(265,4,80),(268,4,81),(316,4,82),(327,4,86),(338,4,88),(387,4,93),(391,4,94),(394,4,95),(398,4,96),(402,4,97),(421,4,100),(425,4,101),(428,4,102),(510,4,104),(514,4,106),(483,4,110),(487,4,111),(524,4,112),(498,4,113),(546,4,121),(552,4,122),(558,4,123),(562,4,124),(572,4,127),(579,4,129),(603,4,133),(610,4,135),(282,5,33),(283,5,37),(284,5,39),(285,5,42),(286,5,44),(287,5,46),(288,5,51),(289,5,52),(290,5,53),(291,5,54),(109,5,59),(116,5,62),(293,5,63),(294,5,65),(295,5,67),(296,5,69),(307,5,82),(308,5,83),(309,5,84),(310,5,85),(326,5,86),(332,5,87),(337,5,88),(343,5,89),(349,5,90),(353,5,91),(419,5,99),(481,5,109),(497,5,113),(542,5,119),(545,5,121),(551,5,122),(557,5,123),(567,5,125),(570,5,126),(93,6,33),(94,6,37),(95,6,39),(96,6,42),(97,6,44),(98,6,46),(99,6,51),(100,6,52),(101,6,53),(102,6,54),(108,6,59),(115,6,62),(119,6,63),(202,6,65),(207,6,67),(212,6,69),(304,6,82),(305,6,85),(325,6,86),(348,6,90),(352,6,91),(418,6,99),(480,6,109),(496,6,113),(541,6,119),(544,6,121),(550,6,122),(556,6,123),(566,6,125),(569,6,126),(627,7,82),(620,7,83),(628,7,84),(631,7,85),(621,7,86),(622,7,87),(623,7,88),(624,7,89),(625,7,90),(626,7,91),(629,7,113),(630,7,114);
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
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_user`
--

LOCK TABLES `sys_user` WRITE;
/*!40000 ALTER TABLE `sys_user` DISABLE KEYS */;
INSERT INTO `sys_user` VALUES (1,'admin','$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu','系统管理员',1,'T0001',NULL,NULL,NULL,NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,0,'2026-10-22 11:09:16'),(2,'dean','$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu','院长',1,'D0001',1,NULL,NULL,NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,0,'2026-10-22 11:09:16'),(3,'zhangsan','$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu','张三',2,'20230001',1,NULL,NULL,NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,0,'2026-10-22 11:09:16'),(5,'clubleader','$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu','测试社团负责人',2,'clubleader',1,'13800000004',NULL,NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,0,'2026-10-22 11:09:37'),(6,'stux1','$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu','王小明',2,'STUX001',1,'13800000101',NULL,NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,0,'2026-10-22 11:09:37'),(7,'stux2','$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu','刘洋',2,'STUX002',1,'13800000102',NULL,NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,0,'2026-10-22 11:09:37'),(8,'stux3','$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu','陈静',2,'STUX003',1,'13800000103',NULL,NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,0,'2026-10-22 11:09:37'),(9,'stux4','$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu','赵蕾',2,'STUX004',1,'13800000104',NULL,NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,0,'2026-10-22 11:09:37'),(10,'D0002','$2a$10$LLcLnAavUOlnakyC5Iwlu.j6rwlMBbUpU1O7mI2A4HB3oWPyo0PGq','李四',1,'D0002',1,NULL,NULL,NULL,0,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,0,'2026-10-22 11:53:22');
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
) ENGINE=InnoDB AUTO_INCREMENT=23 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户-角色关联表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_user_role`
--

LOCK TABLES `sys_user_role` WRITE;
/*!40000 ALTER TABLE `sys_user_role` DISABLE KEYS */;
INSERT INTO `sys_user_role` VALUES (1,1,1),(2,2,2),(20,3,6),(22,5,6),(21,5,7),(8,6,7),(9,7,7),(11,8,7),(12,9,7),(14,10,4);
/*!40000 ALTER TABLE `sys_user_role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping routines for database 'stuwork_manager'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-10-22 13:44:09
