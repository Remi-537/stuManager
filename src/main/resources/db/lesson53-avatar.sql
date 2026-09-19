-- 第 53 课：师生头像
SET @avatar_column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND column_name = 'avatar_url'
);
SET @avatar_sql = IF(
    @avatar_column_exists = 0,
    'ALTER TABLE sys_user ADD COLUMN avatar_url VARCHAR(500) DEFAULT NULL COMMENT ''头像访问地址''',
    'SELECT 1'
);
PREPARE avatar_stmt FROM @avatar_sql;
EXECUTE avatar_stmt;
DEALLOCATE PREPARE avatar_stmt;
