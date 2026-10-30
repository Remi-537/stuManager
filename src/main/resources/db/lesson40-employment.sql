-- 第 40 课：就业升学（学生填报型模块）—— 1 张核心表 + 种子 + 权限点（菜单 109~111，衔接媒体 108）
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课曾因 GBK 通道把中文二次编码成乱码）：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < 本文件
-- ============================================================
-- 【第 83 课口径更新】去向类型改为 agreement_type（1升学 2入伍 3已就业 4考公 5未就业），
--   新增协议阶段/单位性质/申请日期/盖章日期/校内指导老师/作废标记；一人一年可多条协议。
--   本脚本保留第 40 课建表与种子，列名已同步新口径，避免新库执行旧脚本报错。
-- ============================================================

CREATE TABLE IF NOT EXISTS employment_info (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id       BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    class_id         BIGINT        DEFAULT NULL            COMMENT '班级ID（冗余）',
    college_id       BIGINT        DEFAULT NULL            COMMENT '学院ID（冗余）',
    graduate_year    VARCHAR(4)    NOT NULL                COMMENT '毕业年份（yyyy）',
    agreement_type   TINYINT       NOT NULL                COMMENT '去向类型：1升学 2入伍 3已就业 4考公 5未就业',
    company_name     VARCHAR(200)  DEFAULT NULL            COMMENT '单位名称',
    position         VARCHAR(100)  DEFAULT NULL            COMMENT '职位',
    school_name      VARCHAR(200)  DEFAULT NULL            COMMENT '录取院校',
    major            VARCHAR(100)  DEFAULT NULL            COMMENT '录取专业',
    salary           DECIMAL(10,2) DEFAULT NULL            COMMENT '薪资（元/月）',
    stage            TINYINT       DEFAULT NULL            COMMENT '协议阶段：1已申请纸质协议 2网签完成；NULL=不适用',
    employer_nature  TINYINT       DEFAULT NULL            COMMENT '单位性质：1个体工商户 2企业 3机关事业单位 4其他',
    apply_date       DATE          DEFAULT NULL            COMMENT '纸质协议申请日期',
    stamp_date       DATE          DEFAULT NULL            COMMENT '盖章上传日期（有值即网签完成）',
    teacher_name     VARCHAR(50)   DEFAULT NULL            COMMENT '校内指导老师',
    invalid          TINYINT       NOT NULL DEFAULT 0      COMMENT '作废：0正常 1已作废',
    status           TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0待确认 1已确认 2已驳回',
    confirm_by       BIGINT        DEFAULT NULL            COMMENT '确认人用户ID',
    confirm_time     DATETIME      DEFAULT NULL            COMMENT '确认时间',
    reject_reason    VARCHAR(500)  DEFAULT NULL            COMMENT '驳回原因',
    remark           VARCHAR(500)  DEFAULT NULL            COMMENT '备注',
    deleted          TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      DATETIME      DEFAULT NULL            COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_student_year (student_id, graduate_year),
    KEY idx_year_student (graduate_year, student_id),
    KEY idx_status (status),
    KEY idx_college (college_id),
    KEY idx_class (class_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='就业升学信息表';

-- ============================================================
-- 种子：2 条（已就业网签完成 / 升学待确认）
-- ============================================================
INSERT IGNORE INTO employment_info
    (id, student_id, class_id, college_id, graduate_year, agreement_type, company_name, position,
     salary, stage, employer_nature, apply_date, stamp_date, teacher_name, status, confirm_by, confirm_time)
VALUES
    (1, 1, 1, 1, '2025', 3, '华为技术有限公司', 'Java开发工程师', 18000.00, 2, 2,
     '2025-05-20', '2025-05-28', '张老师', 1, 3, '2025-06-01 10:00:00'),
    (2, 2, 1, 1, '2025', 1, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 0, NULL, NULL);

INSERT IGNORE INTO employment_info
    (id, student_id, class_id, college_id, graduate_year, agreement_type, company_name, position,
     status, confirm_by, confirm_time)
VALUES
    (3, 3, 1, 1, '2025', 4, '某市税务局', '科员', 1, 3, '2025-06-02 14:00:00');

-- ============================================================
-- 权限点种子（显式 id 109~111，衔接媒体 108）
-- 109 就业升学填报（学生入口） 110 就业升学管理（教师列表入口） 111 确认
-- 194~196 第 83 课：信息维护/导入/导出
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (109, 0, '就业升学填报', 'C', '/employment', 'employment:fill', 15),
    (110, 0, '就业升学管理', 'C', '/employment-admin', 'employment:list', 16),
    (111, 110, '确认', 'F', NULL, 'employment:confirm', 1),
    (194, 110, '信息维护', 'F', NULL, 'employment:edit', 2),
    (195, 110, '就业导入', 'F', NULL, 'employment:import', 3),
    (196, 110, '就业导出', 'F', NULL, 'employment:export', 4);

-- 自愈式授权（109~111 + 194~196）
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE (m.id BETWEEN 109 AND 111 OR m.id BETWEEN 194 AND 196)
  AND NOT (
       (r.role_code = 'dean'       AND m.id IN (110, 196))
    OR (r.role_code = 'secretary'  AND m.id IN (110, 196))
    OR (r.role_code = 'counselor'  AND m.id IN (110, 111, 194, 195, 196))
    OR (r.role_code = 'student'    AND m.id = 109)
    OR (r.role_code = 'student_admin' AND m.id = 109)
    OR (r.role_code = 'admin'      AND (m.id BETWEEN 109 AND 111 OR m.id BETWEEN 194 AND 196))
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND (m.id BETWEEN 109 AND 111 OR m.id BETWEEN 194 AND 196)
  AND (
       (r.role_code = 'dean'       AND m.id IN (110, 196))
    OR (r.role_code = 'secretary'  AND m.id IN (110, 196))
    OR (r.role_code = 'counselor'  AND m.id IN (110, 111, 194, 195, 196))
    OR (r.role_code = 'student'    AND m.id = 109)
    OR (r.role_code = 'student_admin' AND m.id = 109)
    OR (r.role_code = 'admin'      AND (m.id BETWEEN 109 AND 111 OR m.id BETWEEN 194 AND 196))
  );

-- ============================================================
-- 末尾自检
-- ============================================================
SELECT 'employment_info' AS item, COUNT(*) AS cnt FROM employment_info
UNION ALL SELECT 'menu_109_111_194_196', COUNT(*) FROM sys_menu
WHERE id BETWEEN 109 AND 111 OR id BETWEEN 194 AND 196;
