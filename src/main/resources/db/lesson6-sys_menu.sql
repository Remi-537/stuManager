-- 第 6 课：菜单权限表 + 角色-菜单关联表
CREATE TABLE IF NOT EXISTS sys_menu (
                                        id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
                                        parent_id   BIGINT      NOT NULL DEFAULT 0      COMMENT '父菜单ID，0=根',
                                        menu_name   VARCHAR(50) NOT NULL                COMMENT '菜单名称',
                                        menu_type   CHAR(1)     NOT NULL DEFAULT 'M'    COMMENT '类型：D目录 C菜单 F按钮',
                                        path        VARCHAR(200) DEFAULT NULL           COMMENT '前端路由路径',
                                        perms       VARCHAR(100) DEFAULT NULL           COMMENT '权限标识，如 system:user:list',
                                        sort        INT         NOT NULL DEFAULT 0      COMMENT '显示排序',
                                        status      TINYINT     NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
                                        create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                        PRIMARY KEY (id),
                                        KEY idx_parent (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='菜单权限表';

CREATE TABLE IF NOT EXISTS sys_role_menu (
                                             id      BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
                                             role_id BIGINT NOT NULL COMMENT '角色ID',
                                             menu_id BIGINT NOT NULL COMMENT '菜单ID',
                                             PRIMARY KEY (id),
                                             UNIQUE KEY uk_role_menu (role_id, menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色-菜单关联表';

-- 初始菜单树（系统管理 -> 用户管理/角色管理 + 按钮级权限）
INSERT IGNORE INTO sys_menu (parent_id, menu_name, menu_type, path, perms, sort) VALUES
                                                                                     (0, '系统管理', 'D', '/system', NULL, 1),
                                                                                     (1, '用户管理', 'C', '/system/user', 'system:user:list', 1),
                                                                                     (1, '角色管理', 'C', '/system/role', 'system:role:list', 2),
                                                                                     (2, '用户新增', 'F', NULL, 'system:user:add', 1),
                                                                                     (2, '用户删除', 'F', NULL, 'system:user:delete', 2),
                                                                                     (3, '角色新增', 'F', NULL, 'system:role:add', 1),
                                                                                     (3, '角色删除', 'F', NULL, 'system:role:delete', 2);

-- 管理员角色(id=1) 拥有全部菜单
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) SELECT 1, id FROM sys_menu;