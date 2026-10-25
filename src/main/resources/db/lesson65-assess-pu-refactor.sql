-- 第 65 课：综合素质测评 v2（PU 五维自动计分）
-- ============================================================
-- 口径（docs/24-综合素质评价重构设计.md）：
--   A 理想信念思想素质 20% + B 博学多才文化素质 40% + C 阳光微笑身心素质 10%
--   + D 才情才干人文素质 10% + E 精艺致远职业素质 20% = 100%
--   A/C/D/E 基础分 60，已到账 PU 直接相加、不封顶；B 接学业成绩前暂按 0 分计入。
-- 脚本可重复执行：新表 IF NOT EXISTS；加列/索引走存储过程；种子走 ON DUPLICATE KEY。
-- ============================================================

-- ---------------------------------------------------------------------------
-- 0. 可重复执行的加列/索引工具
-- ---------------------------------------------------------------------------
DROP PROCEDURE IF EXISTS add_col_if_absent65;
DROP PROCEDURE IF EXISTS add_index_if_absent65;

DELIMITER $$
CREATE PROCEDURE add_col_if_absent65(IN p_table VARCHAR(64), IN p_column VARCHAR(64), IN p_def TEXT)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = p_column
    ) THEN
        SET @ddl65 = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_def);
        PREPARE stmt65 FROM @ddl65;
        EXECUTE stmt65;
        DEALLOCATE PREPARE stmt65;
    END IF;
END$$

CREATE PROCEDURE add_index_if_absent65(IN p_table VARCHAR(64), IN p_index VARCHAR(64), IN p_def TEXT)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND INDEX_NAME = p_index
    ) THEN
        SET @ddl65 = CONCAT('ALTER TABLE `', p_table, '` ADD INDEX `', p_index, '` ', p_def);
        PREPARE stmt65 FROM @ddl65;
        EXECUTE stmt65;
        DEALLOCATE PREPARE stmt65;
    END IF;
END$$
DELIMITER ;

-- ---------------------------------------------------------------------------
-- 1. 维度定义（官方权重系统参数，不由单个方案自由配置）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS assess_dimension (
    code           VARCHAR(20)  NOT NULL COMMENT '维度编码：IDEAL/SUNNY/TALENT/CAREER/CULTURE',
    name           VARCHAR(50)  NOT NULL COMMENT '维度名称',
    score_source   TINYINT      NOT NULL COMMENT '1 PU 2 学业成绩(待接入)',
    default_weight DECIMAL(5,2) NOT NULL COMMENT '官方权重（百分数），合计100',
    sort           INT          NOT NULL DEFAULT 0,
    status         TINYINT      NOT NULL DEFAULT 0 COMMENT '0启用 1停用',
    remark         VARCHAR(255) DEFAULT NULL,
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='综测维度定义';

INSERT INTO assess_dimension (code, name, score_source, default_weight, sort, status, remark) VALUES
('IDEAL',   '理想信念思想素质', 1, 20.00, 1, 0, 'A；PU：道德修养/志愿服务'),
('CULTURE', '博学多才文化素质', 2, 40.00, 2, 0, 'B；学业成绩，本期暂按0分计入'),
('SUNNY',   '阳光微笑身心素质', 1, 10.00, 3, 0, 'C；PU：学术创新/身心发展'),
('TALENT',  '才情才干人文素质', 1, 10.00, 4, 0, 'D；PU：文体艺术/社会工作'),
('CAREER',  '精艺致远职业素质', 1, 20.00, 5, 0, 'E；PU：实习创业/技能培训')
ON DUPLICATE KEY UPDATE
    name = VALUES(name), score_source = VALUES(score_source), default_weight = VALUES(default_weight),
    sort = VALUES(sort), status = 0, remark = VALUES(remark);

-- ---------------------------------------------------------------------------
-- 2. PU 类别 → 维度映射（版本化；9 其它显式 NULL，进入审计）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS assess_pu_category_mapping (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    mapping_version VARCHAR(20)  NOT NULL COMMENT '映射版本，如 V2',
    pu_category     TINYINT      NOT NULL COMMENT 'PU 类别 1~9',
    dimension_code  VARCHAR(20)  DEFAULT NULL COMMENT '目标维度；NULL=未映射',
    status          TINYINT      NOT NULL DEFAULT 0 COMMENT '0有效 1停用',
    effective_from  DATE         NOT NULL,
    remark          VARCHAR(255) DEFAULT NULL,
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_version_category (mapping_version, pu_category),
    KEY idx_dimension (dimension_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='PU类别→综测维度映射（版本化）';

INSERT INTO assess_pu_category_mapping
(mapping_version, pu_category, dimension_code, status, effective_from, remark) VALUES
('V2', 1, 'TALENT',  0, '2025-09-01', '文体艺术'),
('V2', 2, 'SUNNY',   0, '2025-09-01', '学术创新'),
('V2', 3, 'CAREER',  0, '2025-09-01', '实习创业'),
('V2', 4, 'IDEAL',   0, '2025-09-01', '道德修养'),
('V2', 5, 'CAREER',  0, '2025-09-01', '技能培训'),
('V2', 6, 'SUNNY',   0, '2025-09-01', '身心发展'),
('V2', 7, 'TALENT',  0, '2025-09-01', '社会工作'),
('V2', 8, 'IDEAL',   0, '2025-09-01', '志愿服务'),
('V2', 9, NULL,      0, '2025-09-01', '其它：不映射，进入审计')
ON DUPLICATE KEY UPDATE
    dimension_code = VALUES(dimension_code), status = 0,
    effective_from = VALUES(effective_from), remark = VALUES(remark);

-- ---------------------------------------------------------------------------
-- 3. 方案维度权重/基础分快照
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS assess_scheme_dimension (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    scheme_id      BIGINT       NOT NULL,
    dimension_code VARCHAR(20)  NOT NULL,
    weight         DECIMAL(5,2) NOT NULL COMMENT '官方权重快照：A20/B40/C10/D10/E20',
    base_score     DECIMAL(5,2) NOT NULL DEFAULT 60.00 COMMENT '基础分：PU维度固定60；CULTURE为0',
    score_mode     TINYINT      NOT NULL DEFAULT 1 COMMENT '1 PU 2 学业成绩(待接入)',
    sort           INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_scheme_dimension (scheme_id, dimension_code),
    KEY idx_scheme (scheme_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='方案维度权重与基础分配置';

-- ---------------------------------------------------------------------------
-- 4. 结果维度快照
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS assess_result_dimension (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    scheme_id      BIGINT        NOT NULL,
    student_id     BIGINT        NOT NULL,
    dimension_code VARCHAR(20)   NOT NULL,
    raw_value      DECIMAL(10,2) DEFAULT NULL COMMENT '原始值：PU维为已到账PU合计(≥0)；CULTURE为NULL',
    base_score     DECIMAL(5,2)  NOT NULL DEFAULT 0 COMMENT '基础分快照：PU维度60；CULTURE 0',
    score          DECIMAL(10,2) DEFAULT NULL COMMENT '维度分：PU维=base+raw，可超过100；CULTURE本期=0.00',
    weight         DECIMAL(5,2)  NOT NULL,
    weighted_score DECIMAL(10,4) NOT NULL DEFAULT 0,
    status         TINYINT       NOT NULL DEFAULT 0 COMMENT '0正常 1待接入',
    create_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_scheme_student_dim (scheme_id, student_id, dimension_code),
    KEY idx_scheme (scheme_id),
    KEY idx_scheme_student (scheme_id, student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测评结果维度分快照';

-- ---------------------------------------------------------------------------
-- 5. 结果 PU 构成明细（按类别聚合，审计/导出）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS assess_result_pu_detail (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    scheme_id       BIGINT        NOT NULL,
    student_id      BIGINT        NOT NULL,
    dimension_code  VARCHAR(20)   NOT NULL,
    pu_category     TINYINT       NOT NULL,
    pu_score        DECIMAL(10,2) NOT NULL COMMENT '该类别已到账 PU 合计',
    item_count      INT           NOT NULL DEFAULT 0,
    mapping_version VARCHAR(20)   NOT NULL,
    create_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_scheme_student_dim_cat (scheme_id, student_id, dimension_code, pu_category),
    KEY idx_scheme (scheme_id),
    KEY idx_scheme_student (scheme_id, student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='结果 PU 类别构成明细';

-- ---------------------------------------------------------------------------
-- 6. 改造表：PU 流水发放快照列
-- ---------------------------------------------------------------------------
CALL add_col_if_absent65('act_pu_ledger', 'pu_category',
    "TINYINT DEFAULT NULL COMMENT '发放时类别快照（1~9）'");
CALL add_col_if_absent65('act_pu_ledger', 'assess_dimension_code',
    "VARCHAR(20) DEFAULT NULL COMMENT '发放时映射维度快照'");
CALL add_col_if_absent65('act_pu_ledger', 'mapping_version',
    "VARCHAR(20) DEFAULT NULL COMMENT '映射版本快照'");
CALL add_col_if_absent65('act_pu_ledger', 'mapping_status',
    "TINYINT NOT NULL DEFAULT 0 COMMENT '0待快照 1已归类 2未归类 3非活动来源 4已撤销'");
CALL add_col_if_absent65('act_pu_ledger', 'snapshot_time',
    "DATETIME DEFAULT NULL COMMENT '快照时间'");
CALL add_index_if_absent65('act_pu_ledger', 'idx_assess_agg',
    '(student_id, academic_year, mapping_status, occur_date)');

-- ---------------------------------------------------------------------------
-- 7. 改造表：方案 / 结果模型字段
-- ---------------------------------------------------------------------------
CALL add_col_if_absent65('assess_scheme', 'model_version',
    "TINYINT NOT NULL DEFAULT 1 COMMENT '1旧人工模型 2PU五维模型'");
CALL add_col_if_absent65('assess_scheme', 'pu_mapping_version',
    "VARCHAR(20) DEFAULT NULL COMMENT 'v2方案绑定的PU映射版本'");
CALL add_col_if_absent65('assess_result', 'model_version',
    "TINYINT NOT NULL DEFAULT 1 COMMENT '1旧模型 2PU五维模型'");
CALL add_col_if_absent65('assess_result', 'pu_total',
    "DECIMAL(10,2) DEFAULT NULL COMMENT '计入维度的PU合计（不含未归类）'");

-- ---------------------------------------------------------------------------
-- 8. 历史数据回填（只写新列；可重复执行）
-- ---------------------------------------------------------------------------
-- M4：旧数据钉在 v1（默认值即 1，显式执行便于审计）
UPDATE assess_scheme SET model_version = 1 WHERE model_version IS NULL;
UPDATE assess_result SET model_version = 1 WHERE model_version IS NULL;

-- M5-1：活动来源回填类别 + 映射快照
UPDATE act_pu_ledger l
JOIN act_activity a ON l.source_type = 1 AND a.id = l.source_id
LEFT JOIN assess_pu_category_mapping m
       ON m.mapping_version = 'V2' AND m.pu_category = a.category AND m.status = 0
SET l.pu_category = a.category,
    l.mapping_version = 'V2',
    l.assess_dimension_code = m.dimension_code,
    l.mapping_status = CASE
        WHEN l.status = 2 THEN 4
        WHEN l.status = 0 THEN 0
        WHEN a.category = 9 THEN 2
        WHEN m.dimension_code IS NULL THEN 2
        ELSE 1
    END,
    l.snapshot_time = NOW()
WHERE l.pu_category IS NULL;

-- M5-2：非活动来源（组织任职/其他）
UPDATE act_pu_ledger
SET mapping_status = 3, snapshot_time = NOW()
WHERE source_type <> 1 AND mapping_status = 0;

-- M5-3：冲正行复制原行快照
UPDATE act_pu_ledger r
JOIN act_pu_ledger o ON r.reverse_of = o.id
SET r.pu_category = o.pu_category,
    r.assess_dimension_code = o.assess_dimension_code,
    r.mapping_version = o.mapping_version,
    r.mapping_status = 4,
    r.snapshot_time = NOW()
WHERE r.reverse_of IS NOT NULL AND r.pu_category IS NULL;

-- ---------------------------------------------------------------------------
-- 9. 权限点：结果导出（dean/secretary/admin）
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (138, 59, '结果导出', 'F', NULL, 'assess:result:export', 6);

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, 138 FROM sys_role r
WHERE r.deleted = 0 AND r.role_code IN ('admin', 'dean', 'secretary');

DROP PROCEDURE IF EXISTS add_col_if_absent65;
DROP PROCEDURE IF EXISTS add_index_if_absent65;

-- ============================================================
-- 校验 SQL（执行后人工核对，期望值见注释）
-- ============================================================
-- V1 映射完整性：1~8 各一条且维度非空；9 一条且为 NULL
-- SELECT pu_category, COUNT(*) cnt, MAX(dimension_code) dim
-- FROM assess_pu_category_mapping WHERE mapping_version='V2' AND status=0
-- GROUP BY pu_category ORDER BY pu_category;
--
-- V2 已到账活动流水不得缺类别/维度（9 除外），期望 0
-- SELECT COUNT(*) FROM act_pu_ledger
-- WHERE source_type=1 AND status=1
--   AND (pu_category IS NULL OR (pu_category BETWEEN 1 AND 8 AND assess_dimension_code IS NULL));
--
-- V3 类别 9 不得被映射，期望 0
-- SELECT COUNT(*) FROM act_pu_ledger
-- WHERE status=1 AND pu_category=9 AND assess_dimension_code IS NOT NULL;
--
-- V4 每笔已到账流水在 V2 映射中可解析，期望 0
-- SELECT COUNT(*) FROM act_pu_ledger l
-- LEFT JOIN assess_pu_category_mapping m
--   ON m.mapping_version='V2' AND m.pu_category=l.pu_category AND m.status=0
-- WHERE l.source_type=1 AND l.status=1 AND m.id IS NULL;
--
-- V6/V6b 仅 v2 方案：权重必须精确等于 A20/B40/C10/D10/E20 且 5 行合计 100
-- SELECT d.scheme_id, COUNT(*) cnt, SUM(d.weight) total
-- FROM assess_scheme_dimension d JOIN assess_scheme s ON s.id=d.scheme_id AND s.model_version=2
-- GROUP BY d.scheme_id HAVING COUNT(*)<>5 OR ABS(SUM(d.weight)-100)>0.001;
--
-- V7 结果维度行数 = 结果行数 × 5
-- V8 结果总分 = Σ(维度分×权重/100)，误差 ≤0.01
