-- 第 7 课：数据字典（类型 + 数据 两级）
-- 为什么需要：性别/请假类型/处分类型/政治面貌… 全是"下拉框"，
--           不能写死在代码或前端（改一个选项要发版）；字典化后改数据即可全系统生效。
-- 关联设计：sys_dict_data 用 dict_code（编码字符串）关联 sys_dict_type，
--           好处：前端下拉接口直读编码，无需二次 join；类型删除前须确认无数据（防孤儿）。

CREATE TABLE IF NOT EXISTS sys_dict_type (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    dict_code   VARCHAR(50)  NOT NULL                COMMENT '字典类型编码（如 gender、leave_type）',
    dict_name   VARCHAR(100) NOT NULL                COMMENT '类型名称（如 性别）',
    status      TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    remark      VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_dict_code (dict_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='字典类型表';

CREATE TABLE IF NOT EXISTS sys_dict_data (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    dict_code   VARCHAR(50)  NOT NULL                COMMENT '所属类型编码（关联 sys_dict_type.dict_code）',
    dict_label  VARCHAR(100) NOT NULL                COMMENT '展示标签（如 男）',
    dict_value  VARCHAR(100) NOT NULL                COMMENT '存储值（如 0、1）',
    sort        INT          NOT NULL DEFAULT 0      COMMENT '显示排序',
    status      TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    remark      VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_dict_code_value (dict_code, dict_value)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='字典数据表';

-- ===== 种子数据：三个典型字典 =====
INSERT IGNORE INTO sys_dict_type (dict_code, dict_name, remark) VALUES
    ('gender',      '性别',       '通用性别字典'),
    ('user_status', '用户状态',   '0正常 1停用'),
    ('leave_type',  '请假类型',   '学生请假业务');

INSERT IGNORE INTO sys_dict_data (dict_code, dict_label, dict_value, sort) VALUES
    ('gender',      '男',   '0', 1),
    ('gender',      '女',   '1', 2),
    ('user_status', '正常', '0', 1),
    ('user_status', '停用', '1', 2),
    ('leave_type',  '病假', 'sick', 1),
    ('leave_type',  '事假', 'personal', 2),
    ('leave_type',  '公假', 'official', 3);

-- ===== 权限点：字典管理（C 菜单 + 3 个 F 按钮，显式 id 保证可重复执行）=====
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (12, 1,  '字典管理', 'C', '/system/dict', 'system:dict:list', 3),
    (13, 12, '字典新增', 'F', NULL, 'system:dict:add', 1),
    (14, 12, '字典修改', 'F', NULL, 'system:dict:update', 2),
    (15, 12, '字典删除', 'F', NULL, 'system:dict:delete', 3);

-- 管理员(id=1) 补挂全部字典权限点
INSERT IGNORE INTO sys_role_menu (role_id, menu_id) VALUES (1,12),(1,13),(1,14),(1,15);
