-- 第 7 课收尾：系统参数表 sys_config（KV 静态配置）
-- 用途：系统名称、默认分页条数、开关项等"全系统一份"的配置，改参数即生效，无需发版。
CREATE TABLE IF NOT EXISTS sys_config (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    config_key   VARCHAR(50)  NOT NULL                COMMENT '参数键（唯一），如 system.name',
    config_value VARCHAR(500) DEFAULT NULL            COMMENT '参数值',
    remark       VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_config_key (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统参数表';

-- 种子：两个典型参数
INSERT IGNORE INTO sys_config (config_key, config_value, remark) VALUES
    ('system.name',        '学工管理系统', '系统名称（登录页/顶栏展示）'),
    ('system.pageSize',    '10',           '前端分页默认条数');

-- 权限点：参数管理（C 菜单 id=16 + 3 个 F 按钮 17~19，显式 id 保证幂等）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (16, 1, '参数管理', 'C', '/system/config', 'system:config:list', 4),
    (17, 16, '参数新增', 'F', NULL, 'system:config:add', 1),
    (18, 16, '参数修改', 'F', NULL, 'system:config:update', 2),
    (19, 16, '参数删除', 'F', NULL, 'system:config:delete', 3);
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES (1,16),(1,17),(1,18),(1,19);
