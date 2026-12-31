-- 聊天历史按用户和授权范围隔离；可信模型历史与前端展示快照分开保存。
CREATE TABLE IF NOT EXISTS `ai_chat_archive` (
  `id` char(36) NOT NULL,
  `owner_id` bigint NOT NULL,
  `authorization_scope` blob NOT NULL,
  `title` varchar(96) NOT NULL,
  `created_at` bigint NOT NULL,
  `updated_at` bigint NOT NULL,
  `state_json` json NOT NULL,
  `display_json` json DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_ai_chat_archive_owner_updated` (`owner_id`, `updated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='智枢聊天历史';
