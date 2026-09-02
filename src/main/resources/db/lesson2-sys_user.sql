-- 第 2 课：创建第一张表 sys_user（用户表）
-- 逐段读一遍，理解每个子句：列定义 / 主键 / 唯一索引 / 引擎 / 字符集 / 注释
CREATE TABLE IF NOT EXISTS sys_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    username    VARCHAR(50)  NOT NULL                COMMENT '登录账号',
    password    VARCHAR(100) NOT NULL                COMMENT '登录密码（BCrypt 密文，整改 #5：种子直接存哈希，空库重放即可登录）',
    real_name   VARCHAR(50)  DEFAULT NULL            COMMENT '真实姓名',
    status      TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 插入 3 条初始数据（整改 #5：密码直接存 BCrypt 哈希，明文统一为 123456——
-- 业务登录用 BCrypt matches 校验，明文种子会导致空库重放后无法登录）
INSERT INTO sys_user (username, password, real_name, status) VALUES
('admin',    '$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu', '系统管理员', 0),
('zhangsan', '$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu', '张三',       0),
('lisi',     '$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu', '李四',       0);
