-- 第 9 课（阶段 2 开启）：学院表 edu_college —— MyBatis-Plus 入门载体
-- 学院是数据权限的关键表：辅导员/学工书记按学院管辖学生（01 文档 ER 图）
CREATE TABLE IF NOT EXISTS edu_college (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    college_code  VARCHAR(20) NOT NULL                COMMENT '学院编码（唯一），如 CS',
    college_name  VARCHAR(50) NOT NULL                COMMENT '学院名称，如 计算机学院',
    sort          INT         NOT NULL DEFAULT 0      COMMENT '显示排序',
    status        TINYINT     NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    deleted       TINYINT     NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除（@TableLogic）',
    create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_college_code (college_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学院表';

-- 种子：三个学院
INSERT IGNORE INTO edu_college (college_code, college_name, sort) VALUES
    ('CS', '计算机学院', 1),
    ('FL', '外国语学院', 2),
    ('BS', '商学院',     3);

-- 权限点：学院管理（菜单 21 C + 22~24 F，显式 id 幂等）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (21, 1, '学院管理', 'C', '/system/college', 'system:college:list', 6),
    (22, 21, '学院新增', 'F', NULL, 'system:college:add', 1),
    (23, 21, '学院修改', 'F', NULL, 'system:college:update', 2),
    (24, 21, '学院删除', 'F', NULL, 'system:college:delete', 3);
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES (1,21),(1,22),(1,23),(1,24);
