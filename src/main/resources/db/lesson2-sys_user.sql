-- 第 2 课：创建第一张表 sys_user（用户表）
-- 逐段读一遍，理解每个子句：列定义 / 主键 / 唯一索引 / 引擎 / 字符集 / 注释
CREATE TABLE IF NOT EXISTS sys_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    username    VARCHAR(50)  NOT NULL                COMMENT '登录账号',
    password    VARCHAR(100) NOT NULL                COMMENT '登录密码（第 4 课改存 BCrypt 密文）',
    real_name   VARCHAR(50)  DEFAULT NULL            COMMENT '真实姓名',
    status      TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 插入 3 条初始数据（明文密码只是本课占位）
INSERT INTO sys_user (username, password, real_name, status) VALUES
('admin',    '123456', '系统管理员', 0),
('zhangsan', '123456', '张三',       0),
('lisi',     '123456', '李四',       0);
