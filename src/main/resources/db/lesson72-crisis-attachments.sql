-- ============================================================================
-- 第 72 课：危机事件上报附件
--
-- 辅导员上报事件时可上传现场照片、诊断证明等材料；文件本体仍由
-- /file/upload 落盘（本地 uploads 或 OSS），本表只保存可回显的元数据。
-- 详情页支持在线预览与下载（复用 FilePreviewDialog / /file/view）。
-- 幂等：CREATE TABLE IF NOT EXISTS，可重复执行。
-- ============================================================================
USE stuwork_manager_test;

CREATE TABLE IF NOT EXISTS crisis_incident_attachment (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    incident_id BIGINT       NOT NULL COMMENT '事件ID（→crisis_incident.id）',
    file_name   VARCHAR(200) NOT NULL COMMENT '原始文件名（仅展示与下载名）',
    file_url    VARCHAR(500) NOT NULL COMMENT '访问地址（/file/view/... 或 OSS 公网地址）',
    file_size   BIGINT       NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
    sort_no     INT          NOT NULL DEFAULT 0 COMMENT '展示顺序',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_incident (incident_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '危机事件附件';

SELECT '危机事件附件表' AS 指标, COUNT(*) AS 值
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'crisis_incident_attachment';
