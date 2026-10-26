-- ============================================================================
-- 第 69 课：奖助学金 / 困难认定申请附件
--
-- 学生填写申请理由时可一并上传证明材料（图片、PDF、Word、Excel、压缩包），
-- 附件元数据以 JSON 数组存于申请行（name/url/size），文件本体仍由 FileService 落盘。
-- 老师查看详情时可预览/下载。
--
-- 脚本幂等：MySQL 8 的 ADD COLUMN 没有 IF NOT EXISTS，先查 information_schema 再动态执行。
-- ============================================================================
USE stuwork_manager;

-- ----------------------------------------------------------------------------
-- 1. aid_application.attachment_json
-- ----------------------------------------------------------------------------
SET @aid_application_col = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'aid_application' AND column_name = 'attachment_json'
);
SET @aid_application_sql = IF(
    @aid_application_col = 0,
    'ALTER TABLE aid_application ADD COLUMN attachment_json TEXT DEFAULT NULL COMMENT ''学生上传附件JSON数组：[{name,url,size}]'' AFTER reason',
    'SELECT 1'
);
PREPARE aid_application_stmt FROM @aid_application_sql;
EXECUTE aid_application_stmt;
DEALLOCATE PREPARE aid_application_stmt;

-- ----------------------------------------------------------------------------
-- 2. aid_difficulty_apply.attachment_json
-- ----------------------------------------------------------------------------
SET @aid_difficulty_col = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'aid_difficulty_apply' AND column_name = 'attachment_json'
);
SET @aid_difficulty_sql = IF(
    @aid_difficulty_col = 0,
    'ALTER TABLE aid_difficulty_apply ADD COLUMN attachment_json TEXT DEFAULT NULL COMMENT ''学生上传附件JSON数组：[{name,url,size}]'' AFTER reason',
    'SELECT 1'
);
PREPARE aid_difficulty_stmt FROM @aid_difficulty_sql;
EXECUTE aid_difficulty_stmt;
DEALLOCATE PREPARE aid_difficulty_stmt;
