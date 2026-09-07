-- 第 5 课：RBAC —— 角色表 + 用户-角色关联表
CREATE TABLE IF NOT EXISTS sys_role (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code   VARCHAR(50)  NOT NULL                COMMENT '角色编码：admin/dean/secretary/counselor/student_admin/student',
    role_name   VARCHAR(50)  NOT NULL                COMMENT '角色名称',
    sort        INT          NOT NULL DEFAULT 0      COMMENT '显示排序',
    status      TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    remark      VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';

CREATE TABLE IF NOT EXISTS sys_user_role (
    id      BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户-角色关联表';

-- 6 个固定角色（01 架构文档 8.1 节；权限边界整改：admin 只做系统管理，业务权限最大到 dean 院长）
INSERT IGNORE INTO sys_role (role_code, role_name, sort) VALUES
('admin', '管理员', 1),
('dean', '院长', 2),
('secretary', '学工书记', 3),
('counselor', '辅导员', 4),
('student_admin', '学生管理员', 5),
('student', '学生', 6);

-- 老用户 admin(id=1) 绑定「管理员」角色
INSERT IGNORE INTO sys_user_role (user_id, role_id) VALUES (1, 1);

-- 演示学生 zhangsan/lisi 绑定「学生」角色（第 11 课补：请假等学生业务需要；
-- 按 username 关联，不写死用户 id——防 id 漂移，教训见踩坑 7）
INSERT IGNORE INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM sys_user u, sys_role r
WHERE r.role_code = 'student' AND u.username IN ('zhangsan', 'lisi');
