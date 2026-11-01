-- =============================================================================
-- 第 85 课：AI 模型配置拆分（聊天模型 / 向量模型）
-- =============================================================================
-- 背景：v1 把对话与向量两条链路塞在同一行配置里，管理员改对话模型时会连带
--       影响知识库检索，语义也不清晰。本课新增 provider_kind 区分用途：
--         CHAT      = 聊天/对话模型（base_url + api_key + chat_model + 思考等级）
--         EMBEDDING = 向量模型（embedding_base_url + embedding_api_key + embedding_model + 维度）
-- 幂等：加列用 information_schema 守卫；种子显式主键 + INSERT IGNORE；可重复执行。
-- =============================================================================

USE stuwork_manager_test;

-- 1. 加列（MySQL 8 的 ADD COLUMN 不支持 IF NOT EXISTS，用守卫语句）
SET @add_kind := (
    SELECT IF(
        (SELECT COUNT(*) FROM information_schema.columns
         WHERE table_schema = DATABASE() AND table_name = 'ai_provider' AND column_name = 'provider_kind') = 0,
        'ALTER TABLE ai_provider ADD COLUMN provider_kind varchar(20) NOT NULL DEFAULT ''CHAT'' COMMENT ''用途：CHAT 聊天模型 / EMBEDDING 向量模型'' AFTER provider_code',
        'SELECT 1'
    )
);
PREPARE add_kind_stmt FROM @add_kind;
EXECUTE add_kind_stmt;
DEALLOCATE PREPARE add_kind_stmt;

-- 2. 历史行统一归为聊天模型（存量行本来承载的就是对话配置）
UPDATE ai_provider SET provider_kind = 'CHAT' WHERE provider_kind IS NULL OR provider_kind = '';

-- 3. 默认向量模型配置（与聊天模型分开一行：改对话模型不再影响知识库向量）
INSERT IGNORE INTO ai_provider (`id`, `provider_code`, `provider_name`, `provider_kind`, `api_type`, `base_url`, `chat_model`,
    `embedding_base_url`, `embedding_model`, `embedding_dim`, `default_thinking`, `enabled`, `is_default`, `sort`, `remark`, `deleted`, `create_time`)
VALUES (2,'aliyun-embedding','阿里百炼向量','EMBEDDING','EMBEDDING','https://dashscope.aliyuncs.com/compatible-mode/v1',NULL,
    'https://dashscope.aliyuncs.com/compatible-mode/v1','text-embedding-v4',1024,'none',1,1,10,
    '知识库向量模型：text-embedding-v4（1024 维），API Key 请在模型管理中填写',0,'2026-11-01 10:00:00');
