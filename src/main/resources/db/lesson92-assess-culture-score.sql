-- B维度最终成绩录入增量脚本，可重复执行；已有库需先执行再启动新版本。
-- 最终 B 维度成绩：按学生、学年唯一，记录最近编辑人；不新增角色。

USE stuwork_manager;

CREATE TABLE IF NOT EXISTS assess_culture_score (
    student_id BIGINT NOT NULL COMMENT '学生档案ID',
    academic_year VARCHAR(9) NOT NULL COMMENT '学年，如2026-2027',
    score DECIMAL(10,2) NOT NULL COMMENT '最终B维度成绩，按40%计入综测',
    updated_by BIGINT NOT NULL COMMENT '最近录入或修改的用户ID',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (student_id, academic_year),
    KEY idx_culture_year (academic_year),
    CONSTRAINT chk_culture_score_nonnegative CHECK (score >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='最终B维度人工录入成绩';

-- 单独的录入权限，不复用普通学生已有的自评权限，不写死综测组长角色。
INSERT INTO sys_menu(parent_id, menu_name, menu_type, path, perms, sort, status, create_time)
SELECT 59, 'B维度成绩录入', 'F', NULL, 'assess:culture:edit', 8, 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'assess:culture:edit');

-- 默认仅给现有管理员、学生管理员授权；后续班级负责人在权限页面自行分配。
INSERT INTO sys_role_menu(role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m
  ON m.perms IN ('assess:culture:edit', 'assess:result:list')
WHERE r.deleted = 0 AND r.role_code IN ('admin', 'student_admin')
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);
