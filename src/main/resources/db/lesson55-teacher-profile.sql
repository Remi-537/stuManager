-- 教师完整档案字段：可重复执行，已有字段不会重复添加。
DROP PROCEDURE IF EXISTS add_teacher_profile_column;
DELIMITER //
CREATE PROCEDURE add_teacher_profile_column(IN column_name_value VARCHAR(64), IN ddl_value TEXT)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND column_name = column_name_value
    ) THEN
        SET @teacher_profile_sql = ddl_value;
        PREPARE teacher_profile_stmt FROM @teacher_profile_sql;
        EXECUTE teacher_profile_stmt;
        DEALLOCATE PREPARE teacher_profile_stmt;
    END IF;
END //
DELIMITER ;

CALL add_teacher_profile_column('gender', 'ALTER TABLE sys_user ADD COLUMN gender TINYINT DEFAULT 0 COMMENT ''教师性别：0未知 1男 2女''');
CALL add_teacher_profile_column('birth_date', 'ALTER TABLE sys_user ADD COLUMN birth_date DATE DEFAULT NULL COMMENT ''教师出生日期''');
CALL add_teacher_profile_column('id_card', 'ALTER TABLE sys_user ADD COLUMN id_card VARCHAR(18) DEFAULT NULL COMMENT ''教师身份证号''');
CALL add_teacher_profile_column('department', 'ALTER TABLE sys_user ADD COLUMN department VARCHAR(100) DEFAULT NULL COMMENT ''所属系部或教研室''');
CALL add_teacher_profile_column('job_title', 'ALTER TABLE sys_user ADD COLUMN job_title VARCHAR(50) DEFAULT NULL COMMENT ''职称''');
CALL add_teacher_profile_column('hire_date', 'ALTER TABLE sys_user ADD COLUMN hire_date DATE DEFAULT NULL COMMENT ''入职日期''');
CALL add_teacher_profile_column('education', 'ALTER TABLE sys_user ADD COLUMN education VARCHAR(50) DEFAULT NULL COMMENT ''最高学历''');
CALL add_teacher_profile_column('specialty', 'ALTER TABLE sys_user ADD COLUMN specialty VARCHAR(100) DEFAULT NULL COMMENT ''专业方向''');
CALL add_teacher_profile_column('office_location', 'ALTER TABLE sys_user ADD COLUMN office_location VARCHAR(100) DEFAULT NULL COMMENT ''办公地点''');
CALL add_teacher_profile_column('address', 'ALTER TABLE sys_user ADD COLUMN address VARCHAR(200) DEFAULT NULL COMMENT ''通讯地址''');
CALL add_teacher_profile_column('emergency_contact', 'ALTER TABLE sys_user ADD COLUMN emergency_contact VARCHAR(50) DEFAULT NULL COMMENT ''紧急联系人''');
CALL add_teacher_profile_column('emergency_phone', 'ALTER TABLE sys_user ADD COLUMN emergency_phone VARCHAR(20) DEFAULT NULL COMMENT ''紧急联系电话''');

DROP PROCEDURE add_teacher_profile_column;
