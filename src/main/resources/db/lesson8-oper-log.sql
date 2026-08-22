-- 第 8 课：操作日志表（AOP 切面自动落库，可检索）
CREATE TABLE IF NOT EXISTS sys_oper_log (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT       DEFAULT NULL            COMMENT '操作人ID（未登录如登录动作可为空）',
    username    VARCHAR(50)  DEFAULT NULL            COMMENT '操作人账号（冗余存，便于检索）',
    module      VARCHAR(50)  NOT NULL                COMMENT '模块名，如 用户管理',
    action      VARCHAR(100) NOT NULL                COMMENT '动作，如 新增用户',
    method      VARCHAR(200) DEFAULT NULL            COMMENT '被调用的类.方法',
    params      VARCHAR(2000) DEFAULT NULL           COMMENT '参数摘要（截断 2000）',
    ip          VARCHAR(50)  DEFAULT NULL            COMMENT '来源 IP',
    result      TINYINT      NOT NULL DEFAULT 1      COMMENT '结果：1成功 0失败',
    error_msg   VARCHAR(500) DEFAULT NULL            COMMENT '失败原因',
    cost_time   BIGINT       NOT NULL DEFAULT 0      COMMENT '耗时（毫秒）',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
    PRIMARY KEY (id),
    KEY idx_user (user_id),
    KEY idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

-- 权限点：操作日志查看（菜单 20，显式 id）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (20, 1, '日志管理', 'C', '/system/log', 'system:operlog:list', 5);
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES (1, 20);
