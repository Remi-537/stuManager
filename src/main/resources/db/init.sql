-- ============================================================================
-- 学工管理系统（stuManager）数据库完整初始化脚本
-- ============================================================================
-- 适用数据库 : MySQL 8.0+（引擎 InnoDB / 字符集 utf8mb4，不适用于 PostgreSQL 等）
-- 目标数据库 : stuwork_manager（与 application-dev.yml 中 datasource.url 一致）
-- 执行方式   : mysql -uroot -p123456 < init.sql
--              或 IDEA Database 面板选中连接后整文件执行
--
-- 脚本特性：
--   ① 幂等可重复执行：建表用 IF NOT EXISTS，种子用显式主键 + INSERT IGNORE；
--   ② 本文件是 lesson2 ~ lesson22 全部增量脚本的合并终态：
--      已将各课的 ALTER TABLE 增列合并进对应 CREATE TABLE，无需再执行任何 lesson 脚本；
--   ③ 权限口径为 lesson21 整改后的终态：admin 只做系统管理（菜单 1~32），
--      dean（院长）为业务最高权限（菜单 33~58），secretary/counselor/student 按各自规则授权。
--
-- 模块总览（26 张表）：
--   系统管理：sys_user / sys_role / sys_user_role / sys_menu / sys_role_menu /
--             sys_dict_type / sys_dict_data / sys_config / sys_oper_log / sys_message
--   组织架构：edu_college / edu_major / edu_class
--   学生档案：stu_student
--   请假管理：leave_apply / leave_approve
--   违纪处分：disc_case / disc_decision / disc_appeal / disc_remove
--   资助工作：aid_fund_item / aid_difficulty_apply / aid_application / aid_review
--   党团管理：party_profile / party_process
--
-- 说明：本项目业务逻辑全部在应用层（Spring Boot + MyBatis-Plus）实现，
--       不使用数据库端视图 / 存储过程 / 函数，故本脚本不含此类对象。
-- ============================================================================


-- ============================================================================
-- 第一部分：数据库创建
-- ============================================================================
CREATE DATABASE IF NOT EXISTS stuwork_manager
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE stuwork_manager;


-- ============================================================================
-- 第二部分：建表语句
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 模块一：系统管理（RBAC 权限 + 字典 + 配置 + 日志 + 消息）
-- ----------------------------------------------------------------------------

-- 1. 用户表（登录账号；学号/工号主权在 user_no，密码存 BCrypt 哈希）
CREATE TABLE IF NOT EXISTS sys_user (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    username    VARCHAR(50)  NOT NULL                COMMENT '登录账号',
    password    VARCHAR(100) NOT NULL                COMMENT '登录密码（BCrypt 密文）',
    real_name   VARCHAR(50)  DEFAULT NULL            COMMENT '真实姓名',
    user_type   TINYINT      NOT NULL DEFAULT 2      COMMENT '用户身份：1教师/管理岗 2学生',
    user_no     VARCHAR(50)  DEFAULT NULL            COMMENT '工号(教师/管理岗)或学号(学生)，学生入学后回填',
    college_id  BIGINT       DEFAULT NULL            COMMENT '所属学院ID（→edu_college.id；教师/管理岗归属，"本院"数据权限来源）',
    phone       VARCHAR(20)  DEFAULT NULL            COMMENT '联系电话',
    email       VARCHAR(100) DEFAULT NULL            COMMENT '邮箱',
    avatar_url  VARCHAR(500) DEFAULT NULL            COMMENT '个人照片访问地址',
    gender      TINYINT      DEFAULT 0               COMMENT '教师性别：0未知 1男 2女',
    birth_date  DATE         DEFAULT NULL            COMMENT '教师出生日期',
    id_card     VARCHAR(18)  DEFAULT NULL            COMMENT '教师身份证号',
    department  VARCHAR(100) DEFAULT NULL            COMMENT '所属系部或教研室',
    job_title   VARCHAR(50)  DEFAULT NULL            COMMENT '职称',
    hire_date   DATE         DEFAULT NULL            COMMENT '入职日期',
    education   VARCHAR(50)  DEFAULT NULL            COMMENT '最高学历',
    specialty   VARCHAR(100) DEFAULT NULL            COMMENT '专业方向',
    office_location VARCHAR(100) DEFAULT NULL         COMMENT '办公地点',
    address     VARCHAR(200) DEFAULT NULL             COMMENT '通讯地址',
    emergency_contact VARCHAR(50) DEFAULT NULL        COMMENT '紧急联系人',
    emergency_phone VARCHAR(20) DEFAULT NULL          COMMENT '紧急联系电话',
    status      TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    deleted     TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除（软删进回收站，不可登录）',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    UNIQUE KEY uk_user_no (user_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 2. 角色表（RBAC 六角色，软删一致）
CREATE TABLE IF NOT EXISTS sys_role (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code   VARCHAR(50)  NOT NULL                COMMENT '角色编码：admin/dean/secretary/counselor/student_admin/student',
    role_name   VARCHAR(50)  NOT NULL                COMMENT '角色名称',
    sort        INT          NOT NULL DEFAULT 0      COMMENT '显示排序',
    status      TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    deleted     TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    remark      VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';

-- 3. 用户-角色关联表
CREATE TABLE IF NOT EXISTS sys_user_role (
    id      BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NOT NULL COMMENT '用户ID（→sys_user.id）',
    role_id BIGINT NOT NULL COMMENT '角色ID（→sys_role.id）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户-角色关联表';

-- 4. 菜单权限表（树形结构：D目录 / C菜单 / F按钮 三级粒度）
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

-- 5. 角色-菜单关联表
CREATE TABLE IF NOT EXISTS sys_role_menu (
    id      BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_id BIGINT NOT NULL COMMENT '角色ID（→sys_role.id）',
    menu_id BIGINT NOT NULL COMMENT '菜单ID（→sys_menu.id）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_menu (role_id, menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色-菜单关联表';

-- 6. 字典类型表（类型编码 dict_code 关联，删除前须确认无数据）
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

-- 7. 字典数据表（dict_code 字符串关联类型表，前端下拉直读编码）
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

-- 8. 系统参数表（KV 静态配置，改参数即生效无需发版）
CREATE TABLE IF NOT EXISTS sys_config (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    config_key   VARCHAR(50)  NOT NULL                COMMENT '参数键（唯一），如 system.name',
    config_value VARCHAR(500) DEFAULT NULL            COMMENT '参数值',
    remark       VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_config_key (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统参数表';

-- 9. 操作日志表（AOP 切面自动落库，只增不改不删）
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

-- 10. 站内消息表（审批结果/预警通知载体，只 insert + 改已读，不删）
CREATE TABLE IF NOT EXISTS sys_message (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT       NOT NULL                COMMENT '接收人ID（→sys_user.id）',
    title       VARCHAR(100) NOT NULL                COMMENT '标题',
    content     VARCHAR(500) DEFAULT NULL            COMMENT '内容',
    is_read     TINYINT      NOT NULL DEFAULT 0      COMMENT '是否已读：0未读 1已读',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_user_read (user_id, is_read)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内消息表';

-- ----------------------------------------------------------------------------
-- 模块二：组织架构（学院 → 专业 → 班级 三级结构）
--     设计约定：逻辑外键（不建物理 FOREIGN KEY，存在性由 Service 层校验）
-- ----------------------------------------------------------------------------

-- 11. 学院表
CREATE TABLE IF NOT EXISTS edu_college (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    college_code  VARCHAR(20) NOT NULL                COMMENT '学院编码（唯一），如 CS',
    college_name  VARCHAR(50) NOT NULL                COMMENT '学院名称，如 计算机学院',
    sort          INT         NOT NULL DEFAULT 0      COMMENT '显示排序',
    status        TINYINT     NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    deleted       TINYINT     NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_college_code (college_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学院表';

-- 12. 专业表（挂学院）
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

-- 13. 班级表（同时挂学院+专业，业务上要求"专业必须属于该学院"，应用层一致性校验）
CREATE TABLE IF NOT EXISTS edu_class (
    id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    class_code   VARCHAR(20) NOT NULL                COMMENT '班级编码（唯一），如 SE2401',
    college_id   BIGINT      NOT NULL                COMMENT '所属学院ID（逻辑外键 → edu_college.id）',
    major_id     BIGINT      NOT NULL                COMMENT '所属专业ID（逻辑外键 → edu_major.id）',
    counselor_id BIGINT      DEFAULT NULL            COMMENT '辅导员ID（→sys_user.id，数据权限"本班"的来源）',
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

-- ----------------------------------------------------------------------------
-- 模块三：学生档案（阶段 2 核心，业务数据权限的锚点）
-- ----------------------------------------------------------------------------

-- 14. 学生档案表（一学生一账号，学号主权在 sys_user.user_no）
CREATE TABLE IF NOT EXISTS stu_student (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id       BIGINT      NOT NULL                COMMENT '登录账号ID（→sys_user.id，一学生一账号）',
    name          VARCHAR(50) NOT NULL                COMMENT '姓名',
    gender        TINYINT     NOT NULL DEFAULT 0      COMMENT '性别：0未知 1男 2女',
    birth_date    DATE        DEFAULT NULL            COMMENT '出生日期',
    id_card       VARCHAR(18) DEFAULT NULL            COMMENT '身份证号（接口输出脱敏）',
    phone         VARCHAR(20) DEFAULT NULL            COMMENT '联系电话',
    native_place  VARCHAR(100) DEFAULT NULL           COMMENT '籍贯',
    former_name VARCHAR(50) DEFAULT NULL,
    english_name VARCHAR(100) DEFAULT NULL,
    nationality VARCHAR(30) DEFAULT NULL,
    political_status VARCHAR(50) DEFAULT NULL,
    political_join_date DATE DEFAULT NULL,
    household_address VARCHAR(200) DEFAULT NULL,
    blood_type VARCHAR(10) DEFAULT NULL,
    student_category VARCHAR(50) DEFAULT NULL,
    enrollment_date DATE DEFAULT NULL,
    education_level VARCHAR(30) DEFAULT NULL,
    study_length VARCHAR(20) DEFAULT NULL,
    enrollment_type VARCHAR(50) DEFAULT NULL,
    contact_address VARCHAR(200) DEFAULT NULL,
    home_phone VARCHAR(20) DEFAULT NULL,
    postal_code VARCHAR(10) DEFAULT NULL,
    qq VARCHAR(20) DEFAULT NULL,
    marital_status VARCHAR(20) DEFAULT NULL,
    height_cm DECIMAL(5,2) DEFAULT NULL,
    weight_kg DECIMAL(5,2) DEFAULT NULL,
    health_status VARCHAR(50) DEFAULT NULL,
    religion VARCHAR(50) DEFAULT NULL,
    source_province VARCHAR(50) DEFAULT NULL,
    high_school VARCHAR(100) DEFAULT NULL,
    candidate_no VARCHAR(50) DEFAULT NULL,
    class_id      BIGINT      DEFAULT NULL            COMMENT '所在班级（→edu_class.id；NULL=未分班）',
    enroll_year   VARCHAR(10) DEFAULT NULL            COMMENT '入学年份，如 2024',
    status        TINYINT     NOT NULL DEFAULT 0      COMMENT '学籍状态：0在读 1休学 2退学 3毕业 4入伍保留学籍',
    dorm_building VARCHAR(50) DEFAULT NULL            COMMENT '宿舍楼',
    dorm_room     VARCHAR(50) DEFAULT NULL            COMMENT '宿舍号',
    deleted       TINYINT     NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_id (user_id),
    KEY idx_class (class_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生档案表';

-- 学生个人信息变更申请：正式档案在辅导员审核通过前保持不变。
CREATE TABLE IF NOT EXISTS stu_profile_change (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL COMMENT '学生档案ID',
    name VARCHAR(50) DEFAULT NULL, gender TINYINT DEFAULT NULL, birth_date DATE DEFAULT NULL,
    id_card VARCHAR(18) DEFAULT NULL, phone VARCHAR(20) DEFAULT NULL, email VARCHAR(100) DEFAULT NULL,
    native_place VARCHAR(100) DEFAULT NULL, former_name VARCHAR(50) DEFAULT NULL,
    english_name VARCHAR(100) DEFAULT NULL, nationality VARCHAR(30) DEFAULT NULL,
    political_status VARCHAR(50) DEFAULT NULL, political_join_date DATE DEFAULT NULL,
    household_address VARCHAR(200) DEFAULT NULL, blood_type VARCHAR(10) DEFAULT NULL,
    student_category VARCHAR(50) DEFAULT NULL, enrollment_date DATE DEFAULT NULL,
    education_level VARCHAR(30) DEFAULT NULL, study_length VARCHAR(20) DEFAULT NULL,
    enrollment_type VARCHAR(50) DEFAULT NULL, contact_address VARCHAR(200) DEFAULT NULL,
    home_phone VARCHAR(20) DEFAULT NULL, postal_code VARCHAR(10) DEFAULT NULL, qq VARCHAR(20) DEFAULT NULL,
    marital_status VARCHAR(20) DEFAULT NULL, height_cm DECIMAL(5,2) DEFAULT NULL,
    weight_kg DECIMAL(5,2) DEFAULT NULL, health_status VARCHAR(50) DEFAULT NULL,
    religion VARCHAR(50) DEFAULT NULL, source_province VARCHAR(50) DEFAULT NULL,
    high_school VARCHAR(100) DEFAULT NULL, candidate_no VARCHAR(50) DEFAULT NULL,
    status TINYINT NOT NULL DEFAULT 0 COMMENT '0待审核 1已通过 2已驳回',
    reviewer_id BIGINT DEFAULT NULL, review_remark VARCHAR(255) DEFAULT NULL,
    submit_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, review_time DATETIME DEFAULT NULL,
    KEY idx_profile_change_student (student_id, status),
    KEY idx_profile_change_status (status, submit_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生个人信息变更申请';

INSERT INTO sys_config (config_key, config_value, remark)
SELECT 'student.profile.edit.enabled', 'false', '是否允许学生提交个人信息变更申请'
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'student.profile.edit.enabled');

-- ----------------------------------------------------------------------------
-- 模块四：请假管理（状态机 + 审批留痕）
-- ----------------------------------------------------------------------------

-- 15. 请假申请表（status 承载结论态：0草稿 1审批中 3已批准 4已驳回 7已撤销；
--     走到第几级由 current_level 表达 —— 第 57 课起审批层级可配置）
CREATE TABLE IF NOT EXISTS leave_apply (
    id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id   BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    leave_type   VARCHAR(50)   NOT NULL                COMMENT '请假类型（字典 leave_type：sick病假/personal事假/official公假）',
    start_time   DATETIME      NOT NULL                COMMENT '请假开始时间',
    end_time     DATETIME      NOT NULL                COMMENT '请假结束时间',
    days         DECIMAL(4,1)  NOT NULL                COMMENT '请假天数（提交时计算，0.5 天步进）',
    reason       VARCHAR(500)  NOT NULL                COMMENT '请假事由',
    status       TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0草稿 1审批中 3已批准 4已驳回 7已撤销',
    current_level INT          NOT NULL DEFAULT 1      COMMENT '当前审批级别（第 57 课：多层级流程，status=1 时有效）',
    deleted      TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_student (student_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='请假申请表';

-- 15.1 请假审批层级配置表（第 57 课：层级数不限，每级可配角色与天数上限）
CREATE TABLE IF NOT EXISTS leave_flow_level (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    level_no    INT          NOT NULL                COMMENT '级别序号 1..N（连续，越小越先审批）',
    role_codes  VARCHAR(200) NOT NULL                COMMENT '本级审批角色编码（逗号分隔，如 counselor,dean）',
    max_days    DECIMAL(4,1) DEFAULT NULL            COMMENT '本级负责的天数上限；超过转下一级；NULL=不限（仅最后一级）',
    remark      VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_level_no (level_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='请假审批层级配置';

INSERT IGNORE INTO leave_flow_level (level_no, role_codes, max_days, remark) VALUES
    (1, 'counselor', 3.0,  '默认一级审批：辅导员（≤3 天）'),
    (2, 'secretary', NULL, '默认二级审批：学工书记（超过 3 天，不设上限）');

-- 16. 请假审批记录表（一条记录=一次审批动作，只增不改不删）
CREATE TABLE IF NOT EXISTS leave_approve (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    apply_id      BIGINT       NOT NULL                COMMENT '请假申请ID（→leave_apply.id）',
    approve_level TINYINT      NOT NULL                COMMENT '审批级别：1辅导员 2书记',
    approver_id   BIGINT       NOT NULL                COMMENT '审批人ID（→sys_user.id）',
    result        TINYINT      NOT NULL                COMMENT '审批结果：1同意 0驳回',
    opinion       VARCHAR(500) DEFAULT NULL            COMMENT '审批意见',
    approve_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审批时间',
    PRIMARY KEY (id),
    KEY idx_apply (apply_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='请假审批记录表';

-- ----------------------------------------------------------------------------
-- 模块五：违纪处分（审计类：事实表与流程表分离，只流转状态不删改）
-- ----------------------------------------------------------------------------

-- 17. 违纪事件表（"发生了什么"）
CREATE TABLE IF NOT EXISTS disc_case (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id  BIGINT        NOT NULL                COMMENT '违纪学生档案ID（→stu_student.id）',
    occur_time  DATETIME      NOT NULL                COMMENT '违纪发生时间',
    location    VARCHAR(100)  DEFAULT NULL            COMMENT '违纪地点',
    description VARCHAR(1000) NOT NULL                COMMENT '违纪事实描述',
    reporter_id BIGINT        NOT NULL                COMMENT '登记人ID（→sys_user.id，谁登记的谁负责）',
    status      TINYINT       NOT NULL DEFAULT 0      COMMENT '事件状态：0待处理 1已处分',
    deleted     TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_student (student_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='违纪事件表';

-- 18. 处分决定表（"怎么处分"：决定只有解除没有删除；student_id 冗余存储便于直查）
CREATE TABLE IF NOT EXISTS disc_decision (
    id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    case_id         BIGINT       NOT NULL                COMMENT '违纪事件ID（→disc_case.id）',
    student_id      BIGINT       NOT NULL                COMMENT '学生档案ID（冗余存储：查决定时不必回表事件表）',
    disc_level      TINYINT      NOT NULL                COMMENT '处分级别：1警告 2严重警告 3记过 4留校察看 5开除学籍',
    decision_no     VARCHAR(50)  DEFAULT NULL            COMMENT '处分决定文号，如 校学字〔2026〕12号',
    decision_date   DATE         DEFAULT NULL            COMMENT '决定日期',
    valid_period    INT          DEFAULT NULL            COMMENT '处分期限（月）；开除学籍无期限=NULL',
    status          TINYINT      NOT NULL DEFAULT 0      COMMENT '状态机：0决定中 1已生效 2已解除',
    remark          VARCHAR(500) DEFAULT NULL            COMMENT '备注',
    expire_notified TINYINT      NOT NULL DEFAULT 0      COMMENT '期满提醒是否已发：0未发 1已发（定时任务幂等去重标记）',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_case (case_id),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='处分决定表';

-- 19. 处分申诉表（针对决定发起的流程，独立建表；一个决定可能被多次申诉）
CREATE TABLE IF NOT EXISTS disc_appeal (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    decision_id BIGINT        NOT NULL                COMMENT '被申诉的处分决定ID（→disc_decision.id）',
    student_id  BIGINT        NOT NULL                COMMENT '申诉学生档案ID（→stu_student.id）',
    reason      VARCHAR(1000) NOT NULL                COMMENT '申诉理由',
    status      TINYINT       NOT NULL DEFAULT 0      COMMENT '状态：0待处理 1已处理',
    handle_by   BIGINT        DEFAULT NULL            COMMENT '处理人ID（→sys_user.id）',
    handle_time DATETIME      DEFAULT NULL            COMMENT '处理时间',
    remark      VARCHAR(500)  DEFAULT NULL            COMMENT '处理意见',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_decision (decision_id),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='处分申诉表';

-- 20. 解除处分申请表（表现总结 → 审批 → 解除）
CREATE TABLE IF NOT EXISTS disc_remove (
    id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    decision_id  BIGINT        NOT NULL                COMMENT '处分决定ID（→disc_decision.id）',
    student_id   BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    reason       VARCHAR(1000) NOT NULL                COMMENT '表现总结/解除理由',
    status       TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0待审批 1已批准 2已驳回',
    approve_by   BIGINT        DEFAULT NULL            COMMENT '审批人ID（→sys_user.id）',
    approve_time DATETIME      DEFAULT NULL            COMMENT '审批时间',
    remark       VARCHAR(500)  DEFAULT NULL            COMMENT '审批意见',
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_decision (decision_id),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='解除处分申请表';

-- ----------------------------------------------------------------------------
-- 模块六：资助工作（困难认定 + 项目申请 两条主线，共用评审表）
-- ----------------------------------------------------------------------------

-- 21. 资助项目表（"字典+规则"表：名额/金额/等级要求/申请窗口/状态机全在数据上）
CREATE TABLE IF NOT EXISTS aid_fund_item (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    item_name        VARCHAR(100)  NOT NULL                COMMENT '项目名称',
    fund_type        VARCHAR(50)   NOT NULL                COMMENT '项目类型（字典 fund_type：grant_first一档助学金/grant_second二档助学金/inspire励志奖学金/provincial省政府奖学金/national国家奖学金/school校奖学金/self_reliance自强奖学金/veteran退伍助学金）',
    academic_year    VARCHAR(20)   NOT NULL                COMMENT '学年，如 2025-2026',
    quota            INT           NOT NULL DEFAULT 0      COMMENT '名额（人），0=不限',
    amount           DECIMAL(10,2) NOT NULL                COMMENT '人均金额（元）',
    difficulty_level VARCHAR(50)   DEFAULT NULL            COMMENT '所需困难等级（字典 difficulty_level；NULL=不限）',
    start_date       DATE          NOT NULL                COMMENT '申请开始日期',
    end_date         DATE          NOT NULL                COMMENT '申请截止日期',
    status           TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0草稿 1报名中 2评审中 3已结束',
    remark           VARCHAR(500)  DEFAULT NULL            COMMENT '备注',
    deleted          TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_year_type (academic_year, fund_type),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资助项目表';

-- 22. 困难认定申请表（资助的前置资格，按学年可多次认定）
CREATE TABLE IF NOT EXISTS aid_difficulty_apply (
    id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id  BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    reason      VARCHAR(1000) NOT NULL                COMMENT '申请理由（家庭情况说明）',
    attachment_json TEXT       DEFAULT NULL            COMMENT '学生上传附件JSON数组：[{name,url,size}]',
    level       VARCHAR(50)   DEFAULT NULL            COMMENT '认定结果等级（字典 difficulty_level；通过后回填）',
    status      TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0待评议 1待学院审核 2已认定 3未通过',
    remark      VARCHAR(500)  DEFAULT NULL            COMMENT '审核意见',
    deleted     TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_student (student_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='困难认定申请表';

-- 23. 资助申请表（两个"快照"列是精髓：amount 与 difficulty_level 提交时定格，不随源数据漂移）
CREATE TABLE IF NOT EXISTS aid_application (
    id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id       BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    fund_item_id     BIGINT        NOT NULL                COMMENT '资助项目ID（→aid_fund_item.id）',
    difficulty_level VARCHAR(50)   DEFAULT NULL            COMMENT '困难等级快照（提交时的认定结果）',
    amount           DECIMAL(10,2) NOT NULL                COMMENT '申请金额（元，提交时快照）',
    reason           VARCHAR(1000) NOT NULL                COMMENT '申请理由',
    attachment_json  TEXT          DEFAULT NULL            COMMENT '学生上传附件JSON数组：[{name,url,size}]',
    status           TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0待评议 1待学院审核 2待学校审定 3已通过 4未通过',
    remark           VARCHAR(500)  DEFAULT NULL            COMMENT '结论备注',
    deleted          TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_fund_item (fund_item_id),
    KEY idx_student (student_id),
    KEY idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资助申请表';

-- 24. 资助评审记录表（通用审批记录：biz_type 区分业务，只 insert 不改不删）
CREATE TABLE IF NOT EXISTS aid_review (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    biz_type    VARCHAR(20)  NOT NULL                COMMENT '业务类型：difficulty=困难认定评审 / aid=资助申请评审',
    biz_id      BIGINT       NOT NULL                COMMENT '业务对象ID（对应两张申请表的 id）',
    review_level TINYINT     NOT NULL                COMMENT '评审级别：1班级评议 2学院审核 3学校审定',
    reviewer_id BIGINT       NOT NULL                COMMENT '评审人ID（→sys_user.id）',
    result      TINYINT      NOT NULL                COMMENT '结论：1通过 0不通过',
    opinion     VARCHAR(500) DEFAULT NULL            COMMENT '评审意见',
    review_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评审时间',
    PRIMARY KEY (id),
    KEY idx_biz (biz_type, biz_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资助评审记录表（通用审批记录）';

-- ----------------------------------------------------------------------------
-- 模块七：党团管理（档案 + 入党流程，流程表"一阶段一行"完整留痕）
-- ----------------------------------------------------------------------------

-- 25. 党团员档案表（一学生一档案，唯一键兜底重复建档）
CREATE TABLE IF NOT EXISTS party_profile (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id   BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id，唯一）',
    profile_type TINYINT      NOT NULL DEFAULT 1      COMMENT '档案类型：1入党流程（第 58 课起唯一；2预备党员为存量废弃值）',
    branch_name  VARCHAR(100) DEFAULT NULL            COMMENT '所在支部，如 计算机学院学生第一党支部',
    join_date    DATE         DEFAULT NULL            COMMENT '入团/入党日期',
    remark       VARCHAR(500) DEFAULT NULL            COMMENT '备注',
    deleted      TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='党团员档案表';

-- 26. 入党流程推进记录表（一阶段一行：推进=完成当前行+插入下一行，同事务）
CREATE TABLE IF NOT EXISTS party_process (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id    BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    stage         TINYINT      NOT NULL                COMMENT '阶段：1入党申请人 2积极分子 3发展对象 4预备党员 5正式党员',
    stage_status  TINYINT      NOT NULL DEFAULT 0      COMMENT '阶段状态：0进行中 1已完成',
    enter_date    DATE         DEFAULT NULL            COMMENT '进入本阶段的日期',
    complete_date DATE         DEFAULT NULL            COMMENT '完成日期（完成时回填）',
    approver_id   BIGINT       DEFAULT NULL            COMMENT '操作人ID（→sys_user.id）',
    opinion       VARCHAR(500) DEFAULT NULL            COMMENT '阶段意见',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_student_status (student_id, stage_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='入党流程推进记录表';


-- ============================================================================
-- 第三部分：初始数据（种子）
--     约定：显式主键 + INSERT IGNORE = 幂等可重复执行；
--           跨表关联一律按业务编码 JOIN（username/role_code），不写死自增 id。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 3.1 角色与用户种子
-- ----------------------------------------------------------------------------

-- 6 个固定角色（权限边界整改后：admin 只做系统管理，dean 为业务最高权限）
INSERT IGNORE INTO sys_role (role_code, role_name, sort, remark) VALUES
    ('admin',         '管理员',   1, '系统管理专用角色：用户/角色/菜单/字典/配置/日志/组织架构'),
    ('dean',          '院长',     2, '业务权限最大角色：功能兜底放行，数据范围本院'),
    ('secretary',     '学工书记', 3, '学院级业务审核（本院数据范围）'),
    ('counselor',     '辅导员',   4, '班级级业务操作（本班数据范围）'),
    ('student_admin', '学生管理员', 5, '学生岗管理员（本质仍是学生，本人数据范围）'),
    ('student',       '学生',     6, '学生本人：申请入口与进度查询');

-- 用户种子（密码统一为 123456 的 BCrypt 哈希，登录走 BCrypt matches 校验）
INSERT IGNORE INTO sys_user (username, password, real_name, user_type, user_no, college_id, status) VALUES
    ('admin',    '$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu', '系统管理员', 1, 'T0001',    NULL, 0),
    ('dean',     '$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu', '院长',       1, 'D0001',    1,    0),
    ('zhangsan', '$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu', '张三',       2, '20230001', NULL, 0),
    ('lisi',     '$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu', '李四',       2, '20230002', NULL, 0);

-- 用户-角色绑定：admin→管理员，dean→院长，zhangsan/lisi→学生
INSERT IGNORE INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM sys_user u JOIN sys_role r
WHERE u.username = 'admin' AND r.role_code = 'admin';
INSERT IGNORE INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM sys_user u JOIN sys_role r
WHERE u.username = 'dean' AND r.role_code = 'dean';
INSERT IGNORE INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM sys_user u JOIN sys_role r
WHERE r.role_code = 'student' AND u.username IN ('zhangsan', 'lisi');

-- ----------------------------------------------------------------------------
-- 3.2 组织架构种子（学院 → 专业 → 班级）
-- ----------------------------------------------------------------------------

-- 3 个学院（显式 id，供专业/班级/用户的 college_id 引用）
INSERT IGNORE INTO edu_college (id, college_code, college_name, sort) VALUES
    (1, 'CS', '计算机学院', 1),
    (2, 'FL', '外国语学院', 2),
    (3, 'BS', '商学院',     3);

-- 6 个专业（每学院 2 个；显式 id 对应班级种子的 major_id 引用）
INSERT IGNORE INTO edu_major (id, major_code, major_name, college_id, sort) VALUES
    (1, 'SE', '软件工程',         1, 1),
    (2, 'CS', '计算机科学与技术', 1, 2),
    (3, 'EN', '英语',             2, 1),
    (4, 'JP', '日语',             2, 2),
    (5, 'AC', '会计学',           3, 1),
    (6, 'MK', '市场营销',         3, 2);

-- 4 个班级（2024 级；college_id/major_id 对应上面显式 id）
INSERT IGNORE INTO edu_class (id, class_code, college_id, major_id, grade, class_name, sort) VALUES
    (1, 'SE2401', 1, 1, '2024', '2024级软件工程1班', 1),
    (2, 'SE2402', 1, 1, '2024', '2024级软件工程2班', 2),
    (3, 'CS2401', 1, 2, '2024', '2024级计算机科学与技术1班', 3),
    (4, 'EN2401', 2, 3, '2024', '2024级英语1班', 4);

-- ----------------------------------------------------------------------------
-- 3.3 字典与系统参数种子
-- ----------------------------------------------------------------------------

-- 字典类型（5 个）
INSERT IGNORE INTO sys_dict_type (dict_code, dict_name, remark) VALUES
    ('gender',          '性别',         '通用性别字典'),
    ('user_status',     '用户状态',     '0正常 1停用'),
    ('leave_type',      '请假类型',     '学生请假业务'),
    ('fund_type',       '奖助学金类型', '奖助学金管理模块'),
    ('difficulty_level','困难等级',     '困难认定结果等级');

-- 字典数据
-- 注意：gender 的取值口径必须与 stu_student.gender 列注释、StuStudent 实体、前端 GENDER_MAP 完全一致
--      —— 0未知 1男 2女（第 31 课修正：原为「男=0 女=1」，与学生表口径冲突，且缺「未知」）
INSERT IGNORE INTO sys_dict_data (dict_code, dict_label, dict_value, sort) VALUES
    ('gender',          '未知',     '0',  1),
    ('gender',          '男',       '1',  2),
    ('gender',          '女',       '2',  3),
    ('user_status',     '正常',     '0',  1),
    ('user_status',     '停用',     '1',  2),
    ('leave_type',      '病假',     'sick',     1),
    ('leave_type',      '事假',     'personal', 2),
    ('leave_type',      '公假',     'official', 3),
    ('fund_type',       '助学金（一档）', 'grant_first',   1),
    ('fund_type',       '助学金（二档）', 'grant_second',  2),
    ('fund_type',       '励志奖学金',     'inspire',       3),
    ('fund_type',       '省政府奖学金',   'provincial',    4),
    ('fund_type',       '国家奖学金',     'national',      5),
    ('fund_type',       '校奖学金',       'school',        6),
    ('fund_type',       '自强奖学金',     'self_reliance', 7),
    ('fund_type',       '退伍助学金',     'veteran',       8),
    ('difficulty_level','特别困难',   'special',     1),
    ('difficulty_level','比较困难',   'comparative', 2),
    ('difficulty_level','一般困难',   'general',     3);

-- 系统参数（2 个：系统名称 / 分页条数）
--   ⚠️ 请假审批流程不在 sys_config 里：第 57 课起改用 leave_flow_level 表
--   （层级数不限、每级角色 + 天数上限），页面在「系统管理 → 请假流程配置」。
INSERT IGNORE INTO sys_config (config_key, config_value, remark) VALUES
    ('system.name',     '学工管理系统', '系统名称（登录页/顶栏展示）'),
    ('system.pageSize', '10',           '前端分页默认条数');

-- ----------------------------------------------------------------------------
-- 3.4 菜单种子（完整菜单树，显式 id 1~58，幂等）
--     结构：系统管理(1) 下的 C 菜单 + F 按钮构成系统管理区（1~32）；
--           学生/请假/违纪/资助/党团五个业务入口挂在根节点下（33~58）。
-- ----------------------------------------------------------------------------

INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    -- ===== 系统管理（admin 专区，id 1~32）=====
    (1,  0,  '系统管理', 'D', '/system',         NULL,                   1),
    (2,  1,  '用户管理', 'C', '/system/user',    'system:user:list',     1),
    (3,  1,  '角色管理', 'C', '/system/role',    'system:role:list',     2),
    (4,  2,  '用户新增', 'F', NULL,              'system:user:add',      1),
    (5,  2,  '用户删除', 'F', NULL,              'system:user:delete',   2),
    (6,  3,  '角色新增', 'F', NULL,              'system:role:add',      1),
    (7,  3,  '角色删除', 'F', NULL,              'system:role:delete',   2),
    (11, 2,  '用户修改', 'F', NULL,              'system:user:update',   4),
    (12, 1,  '字典管理', 'C', '/system/dict',    'system:dict:list',     3),
    (13, 12, '字典新增', 'F', NULL,              'system:dict:add',      1),
    (14, 12, '字典修改', 'F', NULL,              'system:dict:update',   2),
    (15, 12, '字典删除', 'F', NULL,              'system:dict:delete',   3),
    (16, 1,  '参数管理', 'C', '/system/config',  'system:config:list',   4),
    (17, 16, '参数新增', 'F', NULL,              'system:config:add',    1),
    (18, 16, '参数修改', 'F', NULL,              'system:config:update', 2),
    (19, 16, '参数删除', 'F', NULL,              'system:config:delete', 3),
    (20, 1,  '日志管理', 'C', '/system/log',    'system:operlog:list',  5),
    (21, 1,  '学院管理', 'C', '/system/college','system:college:list',  6),
    (22, 21, '学院新增', 'F', NULL,              'system:college:add',    1),
    (23, 21, '学院修改', 'F', NULL,              'system:college:update',  2),
    (24, 21, '学院删除', 'F', NULL,              'system:college:delete', 3),
    (25, 1,  '专业管理', 'C', '/system/major',  'system:major:list',    7),
    (26, 25, '专业新增', 'F', NULL,              'system:major:add',     1),
    (27, 25, '专业修改', 'F', NULL,              'system:major:update',  2),
    (28, 25, '专业删除', 'F', NULL,              'system:major:delete',  3),
    (29, 1,  '班级管理', 'C', '/system/class',   'system:class:list',   8),
    (30, 29, '班级新增', 'F', NULL,              'system:class:add',     1),
    (31, 29, '班级修改', 'F', NULL,              'system:class:update',  2),
    (32, 29, '班级删除', 'F', NULL,              'system:class:delete',  3),
    -- ===== 业务区（id 33~58：学生档案 / 请假 / 违纪 / 资助 / 党团）=====
    (33, 1,  '学生管理', 'C', '/system/student', 'system:student:list', 9),
    (34, 33, '学生新增', 'F', NULL,              'system:student:add',    1),
    (35, 33, '学生修改', 'F', NULL,              'system:student:update', 2),
    (36, 33, '学生删除', 'F', NULL,              'system:student:delete', 3),
    (37, 0,  '请假管理', 'C', '/leave',          'leave:apply',          2),
    (38, 37, '请假审批', 'F', NULL,              'leave:approve',        1),
    (39, 0,  '违纪管理', 'C', '/disc',           'disc:case:list',      3),
    (40, 39, '事件登记', 'F', NULL,              'disc:case:add',        1),
    (41, 39, '处分决定', 'F', NULL,              'disc:decision:add',    2),
    (42, 39, '申诉提交', 'F', NULL,              'disc:appeal:add',       3),
    (43, 39, '解除审批', 'F', NULL,              'disc:remove:approve',   4),
    (44, 39, '解除申请', 'F', NULL,              'disc:remove:add',      5),
    (45, 39, '申诉处理', 'F', NULL,              'disc:appeal:handle',   6),
    (46, 0,  '奖助学金管理', 'C', '/aid',            'aid:fund:list',        4),
    (47, 46, '项目新增', 'F', NULL,              'aid:fund:add',          1),
    (48, 46, '项目编辑', 'F', NULL,              'aid:fund:update',       2),
    (49, 46, '项目删除', 'F', NULL,              'aid:fund:delete',       3),
    (50, 46, '项目操作', 'F', NULL,              'aid:fund:operate',      4),
    (51, 46, '认定申请', 'F', NULL,              'aid:difficulty:apply',  5),
    (52, 46, '认定列表', 'F', NULL,              'aid:difficulty:list',   6),
    (53, 46, '资助申请', 'F', NULL,              'aid:apply:apply',       7),
    (54, 46, '申请列表', 'F', NULL,              'aid:apply:list',        8),
    (55, 46, '奖助学金审核', 'F', NULL,              'aid:review:add',        9),
    (56, 0,  '党团管理', 'C', '/party',          'party:profile:list',   5),
    (57, 56, '档案管理', 'F', NULL,              'party:profile:add',     1),
    (58, 56, '流程推进', 'F', NULL,              'party:process:advance', 2);

-- ----------------------------------------------------------------------------
-- 3.5 角色-菜单授权（lesson21 权限边界整改后的最终口径）
--     授权规则：
--       admin     → 系统管理菜单 1~32（不参与实际业务）
--       dean      → 业务菜单 33~58 全部（业务最高权限，数据范围本院）
--       secretary → 各业务模块的"本院审核"权限（学生列表/请假审批/违纪决定/
--                    解除审批/申诉处理/资助审核/党团全部）
--       counselor → 各业务模块的"本班操作"权限（学生管理/请假审批/违纪登记/
--                    资助评议/党团建档）
--       student   → 各业务模块的"申请入口"权限（学生列表/请假申请/违纪查看/
--                    申诉与解除申请/资助申请/党团查看）
-- ----------------------------------------------------------------------------

-- admin：系统管理 1~32
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m
WHERE r.role_code = 'admin' AND m.id BETWEEN 1 AND 32;

-- dean：业务 33~58
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m
WHERE r.role_code = 'dean' AND m.id BETWEEN 33 AND 58;

-- secretary：学院级审核
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m
WHERE r.role_code = 'secretary'
  AND m.id IN (33, 38, 39, 41, 43, 45, 46, 52, 54, 55, 56, 57, 58);

-- counselor：班级级操作
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m
WHERE r.role_code = 'counselor'
  AND m.id IN (33, 34, 35, 38, 39, 40, 46, 52, 54, 55, 56, 57);

-- student：申请入口 + 查本人进度
-- （52/54 = 认定/申请列表：Service applyScope 按"学生本人"过滤，缺了学生申请后查不到自己的列表 403——
--   lesson19b 同款修复，口径保持一致）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m
WHERE r.role_code = 'student'
  AND m.id IN (33, 37, 39, 42, 44, 46, 51, 52, 53, 54, 56);


-- ============================================================================
-- 初始化完成
-- 验证账号（密码统一 123456）：
--   admin    —— 系统管理员（系统管理）
--   dean     —— 院长（业务最高权限，归属计算机学院）
--   zhangsan / lisi —— 学生
-- ============================================================================
