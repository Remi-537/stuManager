-- 存量库升级：先 USE 明确选中的业务/测试库，再执行本脚本。
-- 保留旧业务数据：旧表只改名，不删除；确认备份与实例身份后执行。
-- 可重复执行；目标归档表已存在且旧表也存在时停止，避免覆盖数据。

USE stuwork_manager;

DROP PROCEDURE IF EXISTS retire_activity_tables;
DELIMITER $$
CREATE PROCEDURE retire_activity_tables()
BEGIN
    DECLARE rename_pairs TEXT;
    IF DATABASE() IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Select target database first';
    END IF;
    IF EXISTS (
        SELECT 1 FROM information_schema.tables old_table
        JOIN information_schema.tables archived
          ON archived.table_schema = old_table.table_schema
         AND archived.table_name = CONCAT('retired_', old_table.table_name)
        WHERE old_table.table_schema = DATABASE()
          AND old_table.table_name IN ('act_activity','act_activity_pu_role','act_pu_role','act_signup','act_pu_ledger')
    ) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Archive table exists; resolve conflict before retiring';
    END IF;
    SELECT GROUP_CONCAT(CONCAT('`', table_name, '` TO `retired_', table_name, '`') SEPARATOR ', ')
      INTO rename_pairs
      FROM information_schema.tables
     WHERE table_schema = DATABASE()
       AND table_name IN ('act_activity','act_activity_pu_role','act_pu_role','act_signup','act_pu_ledger');
    IF rename_pairs IS NOT NULL THEN
        SET @retire_ddl = CONCAT('RENAME TABLE ', rename_pairs);
        PREPARE retirement FROM @retire_ddl;
        EXECUTE retirement;
        DEALLOCATE PREPARE retirement;
    END IF;
    DELETE rm FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id
    WHERE m.perms LIKE 'activity:%' OR m.path IN ('/activity','/my-activity','/pu-role');
    DELETE FROM sys_menu
    WHERE perms LIKE 'activity:%' OR path IN ('/activity','/my-activity','/pu-role');
END$$
DELIMITER ;
CALL retire_activity_tables();
DROP PROCEDURE IF EXISTS retire_activity_tables;
