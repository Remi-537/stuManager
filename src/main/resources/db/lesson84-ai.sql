-- =============================================================================
-- 第 84 课：AI 智能辅助模块（模型配置 / 知识库 / 向量分块）
-- =============================================================================
-- 目标库：stuwork_manager（MySQL 8.0+）
-- 幂等：建表 IF NOT EXISTS；种子显式主键 + INSERT IGNORE；可重复执行。
-- 说明：
--   ① 模型调用配置集中落在 ai_provider，支持三类协议：
--      CHAT_COMPLETIONS（OpenAI 兼容 / DeepSeek）、RESPONSES（OpenAI Responses）、
--      DASHSCOPE（阿里百炼原生 SSE 协议）。
--   ② 向量不落 MySQL 主存储：ai_knowledge_chunk 只保存分块原文与 ALTER 兜底向量
--      （Redis 8 可用时以 Redis Vector Set 为准，Redis 不可用时用本地余弦相似度降级）。
--   ③ 审计：知识库文档软删 + 分块随文档级联软删，不物理删除检索历史。
-- =============================================================================

USE stuwork_manager_test;

-- -----------------------------------------------------------------------------
-- 1. 模型调用配置（系统管理 → 模型管理）
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ai_provider` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `provider_code` varchar(50) NOT NULL COMMENT '调用标识（业务唯一，如 deepseek / qwen）',
  `provider_name` varchar(50) NOT NULL COMMENT '显示名称',
  `api_type` varchar(20) NOT NULL DEFAULT 'CHAT_COMPLETIONS' COMMENT '协议类型：CHAT_COMPLETIONS/RESPONSES/DASHSCOPE',
  `base_url` varchar(200) NOT NULL COMMENT '对话接口基址（不含 /chat/completions 等路径）',
  `api_key` varchar(500) DEFAULT NULL COMMENT '对话 API Key（Jasypt 可用时加密存储，接口永不回传明文）',
  `chat_model` varchar(100) DEFAULT NULL COMMENT '对话模型名（如 deepseek-v4-flash）',
  `embedding_base_url` varchar(200) DEFAULT NULL COMMENT '向量接口基址（如百炼 compatible-mode）',
  `embedding_api_key` varchar(500) DEFAULT NULL COMMENT '向量 API Key（与对话 Key 可不同）',
  `embedding_model` varchar(100) DEFAULT NULL COMMENT '向量模型名（如 text-embedding-v4）',
  `embedding_dim` int NOT NULL DEFAULT 1024 COMMENT '向量维度（必须与向量模型输出一致）',
  `default_thinking` varchar(10) NOT NULL DEFAULT 'high' COMMENT '默认思考强度：none/low/high/max',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '启用：0停用 1启用',
  `is_default` tinyint NOT NULL DEFAULT 0 COMMENT '默认调用：0否 1是（全局最多一条为 1）',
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

-- -----------------------------------------------------------------------------
-- 2. 知识库文档（系统管理 → 知识库管理）
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ai_knowledge_doc` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `doc_name` varchar(200) NOT NULL COMMENT '文档显示名称（默认取上传文件名去扩展名）',
  `file_name` varchar(200) NOT NULL COMMENT '原始文件名',
  `file_ext` varchar(20) NOT NULL COMMENT '扩展名（小写，不含点）',
  `file_size` bigint NOT NULL DEFAULT 0 COMMENT '文件字节数',
  `content_hash` char(64) DEFAULT NULL COMMENT 'SHA-256（重复上传检测）',
  `chunk_count` int NOT NULL DEFAULT 0 COMMENT '分块数',
  `char_count` int NOT NULL DEFAULT 0 COMMENT '正文字符数',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0待处理 1解析中 2已入库 3失败',
  `error_msg` varchar(500) DEFAULT NULL COMMENT '失败原因（status=3 时）',
  `uploader_id` bigint NOT NULL COMMENT '上传人（sys_user.id）',
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_status` (`status`),
  KEY `idx_hash` (`content_hash`),
  KEY `idx_uploader` (`uploader_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI 知识库文档表';

-- -----------------------------------------------------------------------------
-- 3. 知识库分块（原文 + 兜底向量）
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `ai_knowledge_chunk` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `doc_id` bigint NOT NULL COMMENT '所属文档（→ai_knowledge_doc.id）',
  `chunk_index` int NOT NULL COMMENT '块序号（从 0 开始）',
  `content` text NOT NULL COMMENT '分块原文',
  `char_count` int NOT NULL DEFAULT 0 COMMENT '本块字符数',
  `vector_id` varchar(120) DEFAULT NULL COMMENT 'Redis Vector Set 元素名（chunk:{id}）',
  `embedding` varbinary(16384) DEFAULT NULL COMMENT 'float32 向量（Redis 不可用时的本地余弦兜底）',
  `embedding_status` tinyint NOT NULL DEFAULT 0 COMMENT '向量化状态：0未向量化 1已向量化 2失败',
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删除',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_doc` (`doc_id`,`chunk_index`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI 知识库分块表';


-- =============================================================================
-- 菜单与授权种子（admin 系统管理区，主键顺延至 197 起）
-- =============================================================================
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (197,1,'模型管理','C','/system/ai-model','ai:model:list',11,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (198,197,'模型新增','F',NULL,'ai:model:add',1,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (199,197,'模型修改','F',NULL,'ai:model:update',2,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (200,197,'模型删除','F',NULL,'ai:model:delete',3,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (201,1,'知识库管理','C','/system/ai-knowledge','ai:knowledge:list',12,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (202,201,'知识库上传','F',NULL,'ai:knowledge:upload',1,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (203,201,'知识库删除','F',NULL,'ai:knowledge:delete',2,0,'2026-11-01 10:00:00');
INSERT IGNORE INTO `sys_menu` (`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `perms`, `sort`, `status`, `create_time`) VALUES (204,201,'知识库检索','F',NULL,'ai:knowledge:search',3,0,'2026-11-01 10:00:00');

-- 仅授予 admin（系统管理角色）；SSO/对话入口本身走登录校验，不占菜单权限
INSERT IGNORE INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES (1,197),(1,198),(1,199),(1,200),(1,201),(1,202),(1,203),(1,204);

-- -----------------------------------------------------------------------------
-- 默认模型配置种子（DeepSeek V4 Flash + 阿里百炼 text-embedding-v4）
-- API Key 留空：由管理员在「模型管理」页填写，避免把密钥写进仓库。
-- -----------------------------------------------------------------------------
INSERT IGNORE INTO `ai_provider` (`id`, `provider_code`, `provider_name`, `api_type`, `base_url`, `chat_model`,
    `embedding_base_url`, `embedding_model`, `embedding_dim`, `default_thinking`, `enabled`, `is_default`, `sort`, `remark`, `deleted`, `create_time`)
VALUES (1,'deepseek-v4-flash','DeepSeek V4 Flash','CHAT_COMPLETIONS','https://api.deepseek.com','deepseek-v4-flash',
    'https://dashscope.aliyuncs.com/compatible-mode/v1','text-embedding-v4',1024,'high',1,1,1,
    '默认对话模型：官方 OpenAI 兼容接口；向量走阿里百炼 text-embedding-v4（1024 维）',0,'2026-11-01 10:00:00');
