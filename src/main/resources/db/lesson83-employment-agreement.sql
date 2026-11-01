-- 第 83 课：就业升学改造为「就业协议台账」
-- ⚠️ 执行必须带 --default-character-set=utf8mb4：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < 本文件
-- ============================================================
-- 改造内容：
--   ① destination_type → agreement_type（1升学 2入伍 3已就业 4考公 5未就业）
--   ② 新增 stage / employer_nature / apply_date / stamp_date / teacher_name / invalid
--   ③ 新增 (graduate_year, student_id) 索引
--   ④ 新增菜单 194~196（信息维护/导入/导出）与角色授权
-- 口径：
--   - 申请纸质协议(stage=1, apply_date) → 盖章上传(stage=2, stamp_date) = 完成一次网签
--   - 个体工商户 = 已就业 + 网签完成 + employer_nature=1
--   - 一人一年可多条协议，统计按学生最新一条未作废记录去重
-- ============================================================

use stuwork_manager_test;

ALTER TABLE employment_info
    CHANGE COLUMN destination_type agreement_type TINYINT NOT NULL
        COMMENT '去向类型：1升学 2入伍 3已就业 4考公 5未就业',
    ADD COLUMN stage TINYINT DEFAULT NULL
        COMMENT '协议阶段：1已申请纸质协议 2网签完成；NULL=不适用' AFTER salary,
    ADD COLUMN employer_nature TINYINT DEFAULT NULL
        COMMENT '单位性质：1个体工商户 2企业 3机关事业单位 4其他' AFTER stage,
    ADD COLUMN apply_date DATE DEFAULT NULL
        COMMENT '纸质协议申请日期' AFTER employer_nature,
    ADD COLUMN stamp_date DATE DEFAULT NULL
        COMMENT '盖章上传日期（有值即网签完成）' AFTER apply_date,
    ADD COLUMN teacher_name VARCHAR(50) DEFAULT NULL
        COMMENT '校内指导老师' AFTER stamp_date,
    ADD COLUMN invalid TINYINT NOT NULL DEFAULT 0
        COMMENT '作废：0正常 1已作废' AFTER teacher_name,
    ADD KEY idx_year_student (graduate_year, student_id);

-- 旧枚举 → 新枚举：就业→已就业、升学→升学、考公→考公、创业→已就业、待就业/其他→未就业
UPDATE employment_info
SET agreement_type = CASE agreement_type
    WHEN 1 THEN 3
    WHEN 2 THEN 1
    WHEN 3 THEN 4
    WHEN 4 THEN 3
    WHEN 5 THEN 5
    WHEN 6 THEN 5
    ELSE 5
END;

-- ============================================================
-- 菜单 194~196：信息维护 / 就业导入 / 就业导出（挂在 110 下）
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort, status, create_time) VALUES
    (194, 110, '信息维护', 'F', NULL, 'employment:edit', 2, 0, '2026-10-29 09:00:00'),
    (195, 110, '就业导入', 'F', NULL, 'employment:import', 3, 0, '2026-10-29 09:00:00'),
    (196, 110, '就业导出', 'F', NULL, 'employment:export', 4, 0, '2026-10-29 09:00:00');

DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 194 AND 196
  AND NOT (
       (r.role_code IN ('dean', 'secretary') AND m.id = 196)
    OR (r.role_code = 'counselor' AND m.id IN (194, 195, 196))
    OR (r.role_code = 'admin' AND m.id BETWEEN 194 AND 196)
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 194 AND 196
  AND (
       (r.role_code IN ('dean', 'secretary') AND m.id = 196)
    OR (r.role_code = 'counselor' AND m.id IN (194, 195, 196))
    OR (r.role_code = 'admin' AND m.id BETWEEN 194 AND 196)
  );

-- ============================================================
-- 末尾自检
-- ============================================================
SELECT 'employment_info' AS item, COUNT(*) AS cnt FROM employment_info
UNION ALL SELECT 'menu_194_196', COUNT(*) FROM sys_menu WHERE id BETWEEN 194 AND 196;
