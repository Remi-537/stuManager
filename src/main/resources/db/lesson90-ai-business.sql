-- AI business tools: run before deploying this release. No extra business permissions are granted.
-- Legacy documents default to unpublished. Review public policy documents before publishing.
SET @ai_pub_exists=(SELECT COUNT(*) FROM information_schema.COLUMNS
 WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='ai_knowledge_doc' AND COLUMN_NAME='chat_published');
SET @ai_pub_ddl=IF(@ai_pub_exists=0,
 'ALTER TABLE ai_knowledge_doc ADD COLUMN chat_published tinyint NOT NULL DEFAULT 0 COMMENT ''0未发布 1已审核为公共问答资料''',
 'SELECT 1');
PREPARE ai_pub_stmt FROM @ai_pub_ddl;
EXECUTE ai_pub_stmt;
DEALLOCATE PREPARE ai_pub_stmt;

-- Publish is a separate privilege from upload; only global admins receive it by default.
INSERT IGNORE INTO sys_menu (parent_id,menu_name,menu_type,path,perms,sort,status,create_time)
SELECT 201,'公共问答发布','F',NULL,'ai:knowledge:publish',4,0,NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms='ai:knowledge:publish');
INSERT IGNORE INTO sys_role_menu (role_id,menu_id)
SELECT r.id,m.id FROM sys_role r JOIN sys_menu m ON m.perms='ai:knowledge:publish'
WHERE r.role_code='admin' AND r.deleted=0;
