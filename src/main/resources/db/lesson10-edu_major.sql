-- 第 10 课：专业表 edu_major（挂学院，与学院同一套手写 SQL 风格）
CREATE TABLE IF NOT EXISTS edu_major (
    id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    major_code   VARCHAR(20) NOT NULL                COMMENT '专业编码（唯一），如 SE',
    major_name   VARCHAR(50) NOT NULL                COMMENT '专业名称，如 软件工程',
    college_id   BIGINT      NOT NULL                COMMENT '所属学院ID（逻辑外键 → edu_college.id）',
    sort         INT         NOT NULL DEFAULT 0      COMMENT '显示排序',
    status       TINYINT     NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    deleted      TINYINT     NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_major_code (major_code),
    KEY idx_college (college_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='专业表';

-- 种子：每个学院两个专业
INSERT IGNORE INTO edu_major (major_code, major_name, college_id, sort) VALUES
    ('SE', '软件工程',           1, 1),
    ('CS', '计算机科学与技术',   1, 2),
    ('EN', '英语',               2, 1),
    ('JP', '日语',               2, 2),
    ('AC', '会计学',             3, 1),
    ('MK', '市场营销',           3, 2);

-- 权限点：专业管理（菜单 25 C + 26~28 F）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (25, 1, '专业管理', 'C', '/system/major', 'system:major:list', 7),
    (26, 25, '专业新增', 'F', NULL, 'system:major:add', 1),
    (27, 25, '专业修改', 'F', NULL, 'system:major:update', 2),
    (28, 25, '专业删除', 'F', NULL, 'system:major:delete', 3);
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES (1,25),(1,26),(1,27),(1,28);
