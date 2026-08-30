-- 第 8 课（之三）：班级表 edu_class —— 三级组织（学院 → 专业 → 班级）的最后一环
-- 本课新知识点：班级同时挂学院+专业，业务上要求"专业必须属于该学院"（应用层一致性校验，见 EduClassServiceImpl）
CREATE TABLE IF NOT EXISTS edu_class (
    id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    class_code   VARCHAR(20) NOT NULL                COMMENT '班级编码（唯一），如 SE2401',
    college_id   BIGINT      NOT NULL                COMMENT '所属学院ID（逻辑外键 → edu_college.id）',
    major_id     BIGINT      NOT NULL                COMMENT '所属专业ID（逻辑外键 → edu_major.id）',
    grade        VARCHAR(10) NOT NULL                COMMENT '年级，如 2024',
    class_name   VARCHAR(50) NOT NULL                COMMENT '班级名称，如 2024级软件工程1班',
    sort         INT         NOT NULL DEFAULT 0      COMMENT '显示排序',
    status       TINYINT     NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    deleted      TINYINT     NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_class_code (class_code),
    KEY idx_college (college_id),
    KEY idx_major (major_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='班级表';

-- 种子：2024 级几个班
-- college_id/major_id 对应第 9、10 课种子：学院 1=计算机 2=外国语 3=商；专业 1=软件工程 2=计算机科学与技术 3=英语 4=日语 5=会计 6=市场营销
INSERT IGNORE INTO edu_class (class_code, college_id, major_id, grade, class_name, sort) VALUES
    ('SE2401', 1, 1, '2024', '2024级软件工程1班', 1),
    ('SE2402', 1, 1, '2024', '2024级软件工程2班', 2),
    ('CS2401', 1, 2, '2024', '2024级计算机科学与技术1班', 3),
    ('EN2401', 2, 3, '2024', '2024级英语1班', 4);

-- 权限点：班级管理（菜单 29 C + 30~32 F，显式 id 幂等；sort=8 排在学院(6)/专业(7)之后）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (29, 1, '班级管理', 'C', '/system/class', 'system:class:list', 8),
    (30, 29, '班级新增', 'F', NULL, 'system:class:add', 1),
    (31, 29, '班级修改', 'F', NULL, 'system:class:update', 2),
    (32, 29, '班级删除', 'F', NULL, 'system:class:delete', 3);
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES (1,29),(1,30),(1,31),(1,32);
