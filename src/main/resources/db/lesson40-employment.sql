-- 第 40 课：就业升学（学生填报型模块）—— 1 张核心表 + 种子 + 权限点（菜单 109~111，衔接媒体 108）
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课曾因 GBK 通道把中文二次编码成乱码）：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < 本文件
-- ============================================================
-- 【设计总纲】学生填报毕业去向 → 辅导员确认/驳回 → 书记/院长查看统计。
--   学生填报（本人，一人一年一条；驳回后可重新填报 = 新记录）
--     → 辅导员确认（本班；0→1）或驳回（0→2）
--   统计：按去向类型汇总已确认记录，含占比。
-- 关键设计：
--   ① 简单状态机（0→1/2，无分支旁路）；
--   ② 三列冗余同源；
--   ③ 统计接口（学院就业率分析基础）。
-- ============================================================

CREATE TABLE IF NOT EXISTS employment_info (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id       BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    class_id         BIGINT        DEFAULT NULL            COMMENT '班级ID（冗余）',
    college_id       BIGINT        DEFAULT NULL            COMMENT '学院ID（冗余）',
    graduate_year    VARCHAR(4)    NOT NULL                COMMENT '毕业年份（yyyy，一人一年一条）',
    destination_type TINYINT       NOT NULL                COMMENT '去向类型：1就业 2升学 3考公 4创业 5待就业 6其他',
    company_name     VARCHAR(200)  DEFAULT NULL            COMMENT '单位名称',
    position         VARCHAR(100)  DEFAULT NULL            COMMENT '职位',
    school_name      VARCHAR(200)  DEFAULT NULL            COMMENT '录取院校',
    major            VARCHAR(100)  DEFAULT NULL            COMMENT '录取专业',
    salary           DECIMAL(10,2) DEFAULT NULL            COMMENT '薪资（元/月）',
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
    KEY idx_status (status),
    KEY idx_college (college_id),
    KEY idx_class (class_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='就业升学信息表';

-- ============================================================
-- 种子：3 条（student_id=1 就业已确认、student_id=2 升学待确认、student_id=3 考公已确认）
-- ============================================================
INSERT IGNORE INTO employment_info
    (id, student_id, class_id, college_id, graduate_year, destination_type, company_name, position,
     salary, status, confirm_by, confirm_time)
VALUES
    (1, 1, 1, 1, '2025', 1, '华为技术有限公司', 'Java开发工程师', 18000.00, 1, 3, '2025-06-01 10:00:00'),
    (2, 2, 1, 1, '2025', 2, NULL, NULL, NULL, 0, NULL, NULL);

INSERT IGNORE INTO employment_info
    (id, student_id, class_id, college_id, graduate_year, destination_type, company_name, position,
     status, confirm_by, confirm_time)
VALUES
    (3, 3, 1, 1, '2025', 3, '某市税务局', '科员', 1, 3, '2025-06-02 14:00:00');

-- ============================================================
-- 权限点种子（显式 id 109~111，衔接媒体 108）
-- 109 就业升学填报（学生入口） 110 就业升学管理（教师列表入口） 111 确认
-- 角色口径：学生=填报/查看本人；辅导员=本班列表+确认；
--           书记/院长=本院列表+统计；admin 全量。
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (109, 0, '就业升学填报', 'C', '/employment', 'employment:fill', 15),
    (110, 0, '就业升学管理', 'C', '/employment-admin', 'employment:list', 16),
    (111, 110, '确认', 'F', NULL, 'employment:confirm', 1);

-- 自愈式授权
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 109 AND 111
  AND NOT (
       (r.role_code = 'dean'       AND m.id = 110)
    OR (r.role_code = 'secretary'  AND m.id = 110)
    OR (r.role_code = 'counselor'  AND m.id IN (110, 111))
    OR (r.role_code = 'student'    AND m.id = 109)
    OR (r.role_code = 'student_admin' AND m.id = 109)
    OR (r.role_code = 'admin'      AND m.id BETWEEN 109 AND 111)
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 109 AND 111
  AND (
       (r.role_code = 'dean'       AND m.id = 110)
    OR (r.role_code = 'secretary'  AND m.id = 110)
    OR (r.role_code = 'counselor'  AND m.id IN (110, 111))
    OR (r.role_code = 'student'    AND m.id = 109)
    OR (r.role_code = 'student_admin' AND m.id = 109)
    OR (r.role_code = 'admin'      AND m.id BETWEEN 109 AND 111)
  );

-- ============================================================
-- 末尾自检
-- ============================================================
SELECT 'employment_info' AS item, COUNT(*) AS cnt FROM employment_info
UNION ALL SELECT 'menu_109_111', COUNT(*) FROM sys_menu WHERE id BETWEEN 109 AND 111;