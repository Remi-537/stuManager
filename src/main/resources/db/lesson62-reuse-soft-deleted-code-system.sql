-- 第 62 课：角色、组织、公寓楼栋/房间、媒体平台的活跃唯一键。
-- mysql --default-character-set=utf8mb4 -u root -p stuwork_manager < lesson62-reuse-soft-deleted-code-system.sql
-- 执行前备份；脚本会先输出并阻止未删除重复编码，不自动改写业务数据。

DROP PROCEDURE IF EXISTS l62_active_code;
DELIMITER $$
CREATE PROCEDURE l62_active_code(IN tbl VARCHAR(64), IN source_col VARCHAR(64), IN new_col VARCHAR(64), IN old_idx VARCHAR(64))
BEGIN
    DECLARE duplicate_count INT DEFAULT 0;
    DECLARE col_exists INT DEFAULT 0;
    DECLARE idx_exists INT DEFAULT 0;
    DECLARE old_exists INT DEFAULT 0;
    IF NOT ((tbl='sys_role' AND source_col='role_code' AND new_col='uk_role_code_active' AND old_idx='uk_role_code')
        OR (tbl='org_unit' AND source_col='unit_code' AND new_col='uk_unit_code_active' AND old_idx='uk_unit_code')
        OR (tbl='apt_building' AND source_col='building_code' AND new_col='uk_building_code_active' AND old_idx='uk_apt_building_code')
        OR (tbl='media_platform' AND source_col='name' AND new_col='uk_name_active' AND old_idx='uk_name')) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='lesson62：迁移对象不在白名单';
    END IF;
    SET @q = CONCAT('SELECT COUNT(*) INTO @dup FROM (SELECT `',source_col,'` FROM `',tbl,'` WHERE deleted=0 GROUP BY `',source_col,'` HAVING COUNT(*)>1) x');
    PREPARE s FROM @q; EXECUTE s; DEALLOCATE PREPARE s;
    IF @dup > 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='lesson62：存在未删除重复编码，请先处理';
    END IF;
    SELECT COUNT(*) INTO col_exists FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name=tbl AND column_name=new_col;
    SELECT COUNT(*) INTO idx_exists FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name=tbl AND index_name=new_col;
    SELECT COUNT(*) INTO old_exists FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name=tbl AND index_name=old_idx;
    IF col_exists=0 OR idx_exists=0 OR old_exists>0 THEN
        SET @stmt_text = CONCAT('ALTER TABLE `',tbl,'` ',
            CASE WHEN old_exists > 0 THEN CONCAT('DROP INDEX `',old_idx,'`, ') ELSE '' END,
            CASE WHEN col_exists = 0 THEN CONCAT('ADD COLUMN `',new_col,'` VARCHAR(100) GENERATED ALWAYS AS (IF(deleted=0, `',source_col,'`, NULL)) VIRTUAL, ') ELSE '' END,
            CASE WHEN idx_exists = 0 THEN CONCAT('ADD UNIQUE KEY `',new_col,'` (`',new_col,'`)') ELSE '' END);
        PREPARE s FROM @stmt_text;
        EXECUTE s;
        DEALLOCATE PREPARE s;
    END IF;
END$$
DELIMITER ;

CALL l62_active_code('sys_role','role_code','uk_role_code_active','uk_role_code');
CALL l62_active_code('org_unit','unit_code','uk_unit_code_active','uk_unit_code');
CALL l62_active_code('apt_building','building_code','uk_building_code_active','uk_apt_building_code');
CALL l62_active_code('media_platform','name','uk_name_active','uk_name');

DROP PROCEDURE IF EXISTS l62_active_room;
DELIMITER $$
CREATE PROCEDURE l62_active_room()
BEGIN
    DECLARE old_exists INT DEFAULT 0;
    IF (SELECT COUNT(*) FROM (SELECT building_id,room_no FROM apt_room WHERE deleted=0 GROUP BY building_id,room_no HAVING COUNT(*)>1) x) > 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='lesson62：存在未删除重复房间号，请先处理';
    END IF;
    SELECT COUNT(*) INTO old_exists FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='apt_room' AND index_name='uk_apt_room';
    IF old_exists > 0 AND NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='apt_room' AND column_name='uk_apt_room_active') THEN
        ALTER TABLE apt_room DROP INDEX uk_apt_room,
            ADD COLUMN uk_apt_room_active VARCHAR(100) GENERATED ALWAYS AS (IF(deleted=0, CONCAT(building_id, ':', room_no), NULL)) VIRTUAL,
            ADD UNIQUE KEY uk_apt_room_active (uk_apt_room_active);
        SET old_exists = 0;
    ELSEIF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='apt_room' AND column_name='uk_apt_room_active') THEN
        ALTER TABLE apt_room ADD COLUMN uk_apt_room_active VARCHAR(100) GENERATED ALWAYS AS (IF(deleted=0, CONCAT(building_id, ':', room_no), NULL)) VIRTUAL;
    END IF;
    IF old_exists > 0 AND EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='apt_room' AND column_name='uk_apt_room_active') THEN
        ALTER TABLE apt_room DROP INDEX uk_apt_room;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='apt_room' AND index_name='uk_apt_room_active') THEN
        ALTER TABLE apt_room ADD UNIQUE KEY uk_apt_room_active (uk_apt_room_active);
    END IF;
END$$
DELIMITER ;
CALL l62_active_room();

-- 房间是关系型业务键：同一楼栋同一房号的已删除行允许复用，但不产生平行有效房间。
DROP PROCEDURE IF EXISTS l62_active_room;

DROP PROCEDURE IF EXISTS l62_active_code;
CREATE TABLE IF NOT EXISTS ddl_migration_done (name VARCHAR(64) NOT NULL, done_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY(name));
INSERT IGNORE INTO ddl_migration_done(name) VALUES ('lesson62_reuse_soft_deleted_code_system');
