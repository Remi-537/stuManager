-- ============================================================================
-- 第 74 课：重点建档附件
--
-- 建档/编辑重点档案时可上传诊断证明、谈话记录等材料；文件本体仍由
-- /file/upload 落盘（本地 uploads 或 OSS），本表只保存可回显的元数据。
-- 详情页支持在线预览与下载（复用 FilePreviewDialog / /file/view）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- ============================================================================

use stuwork_manager_test;

CREATE TABLE IF NOT EXISTS keyed_case_attachment (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    keyed_id    BIGINT       NOT NULL COMMENT '重点档案ID（→keyed_student.id）',
    file_name   VARCHAR(200) NOT NULL COMMENT '原始文件名（仅展示与下载名）',
    file_url    VARCHAR(500) NOT NULL COMMENT '访问地址（/file/view/... 或 OSS 公网地址）',
    file_size   BIGINT       NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
    sort_no     INT          NOT NULL DEFAULT 0 COMMENT '展示顺序',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_keyed (keyed_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '重点档案附件';

SELECT '重点档案附件表' AS 指标, COUNT(*) AS 值
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'keyed_case_attachment';
