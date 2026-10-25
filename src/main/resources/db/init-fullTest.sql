-- =============================================================================
-- init-full.sql —— 学工管理系统 全量建库脚本（init.sql + 第 23~49 课增量，合并终态）
-- 用途：空库一次性执行（新环境 / 答辩演示 / 测试库 tools/init-test-db.ps1）。
-- 结构：① init.sql（第 2~22 课终态）② 第 23~49 课增量按课程顺序拼接 ③ admin 全量授权 + 自检
-- 注意：不保证重复执行（lesson29-party-person 的 ALTER 无防重）；重建请先 DROP DATABASE。
--   含 DELIMITER（mysql 客户端指令，来自 lesson36/43），必须用 mysql CLI 执行，不能走 JDBC。
-- ⚠️ 执行务必带 --default-character-set=utf8mb4，否则中文会被按 GBK 二次编码存进库（第 38~40 课踩过）。
-- 重新生成方式与缺口分析：docs/14-数据库初始化补齐说明.md
--
-- 【当前口径】仅保留建表 / DDL 与权限基础数据（角色、菜单、角色-菜单授权、admin 账号）；
--   业务演示数据与存量数据迁移已全部移除，业务数据由系统上线后录入。
-- =============================================================================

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
CREATE DATABASE IF NOT EXISTS stuwork_manager_test
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE stuwork_manager_test;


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
    avatar_url  VARCHAR(500) DEFAULT NULL            COMMENT '头像访问地址',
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
    uk_role_code_active VARCHAR(100) GENERATED ALWAYS AS (IF(deleted = 0, role_code, NULL)) VIRTUAL,
    UNIQUE KEY uk_role_code_active (uk_role_code_active)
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
    uk_college_code_active VARCHAR(20) GENERATED ALWAYS AS (IF(deleted = 0, college_code, NULL)) VIRTUAL,
    UNIQUE KEY uk_college_code_active (uk_college_code_active)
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
    uk_major_code_active VARCHAR(20) GENERATED ALWAYS AS (IF(deleted = 0, major_code, NULL)) VIRTUAL,
    UNIQUE KEY uk_major_code_active (uk_major_code_active),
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
    uk_class_code_active VARCHAR(20) GENERATED ALWAYS AS (IF(deleted = 0, class_code, NULL)) VIRTUAL,
    UNIQUE KEY uk_class_code_active (uk_class_code_active),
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
    fund_type        VARCHAR(50)   NOT NULL                COMMENT '项目类型（字典 fund_type：grant/inspire/subsidy/reduction/loan）',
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
                                             current_stage TINYINT     DEFAULT NULL            COMMENT '教师档案起始/当前阶段（1~6；学生走 party_process）',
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
-- 第三部分：权限基础数据（角色 / 菜单 / 角色授权 / 管理员账号）
--     约定：显式主键 + INSERT IGNORE = 幂等可重复执行；
--           跨表关联一律按业务编码 JOIN（username/role_code），不写死自增 id；
--           业务数据不在本脚本生成。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 3.1 角色与管理员账号
-- ----------------------------------------------------------------------------

-- 6 个固定角色（权限边界整改后：admin 只做系统管理，dean 为业务最高权限）
INSERT IGNORE INTO sys_role (role_code, role_name, sort, remark) VALUES
    ('admin',         '管理员',   1, '系统管理专用角色：用户/角色/菜单/字典/配置/日志/组织架构'),
    ('dean',          '院长',     2, '业务权限最大角色：功能兜底放行，数据范围本院'),
    ('secretary',     '学工书记', 3, '学院级业务审核（本院数据范围）'),
    ('counselor',     '辅导员',   4, '班级级业务操作（本班数据范围）'),
    ('student_admin', '学生管理员', 5, '学生岗管理员（本质仍是学生，本人数据范围）'),
    ('student',       '学生',     6, '学生本人：申请入口与进度查询');

-- 管理员账号（密码为 123456 的 BCrypt 哈希；其余账号由管理员登录后创建）
INSERT IGNORE INTO sys_user (username, password, real_name, user_type, user_no, college_id, status) VALUES
    ('admin',    '$2a$10$cVVo5U7JIbGf/Sd8kl5bRObbSohlTbyLp88z.w98N1yRyK3rTmHRu', '系统管理员', 1, 'T0001',    NULL, 0);

-- 管理员角色绑定
INSERT IGNORE INTO sys_user_role (user_id, role_id)
SELECT u.id, r.id FROM sys_user u JOIN sys_role r
WHERE u.username = 'admin' AND r.role_code = 'admin';



-- ----------------------------------------------------------------------------
-- 3.2 菜单基础数据（完整菜单树，显式 id 1~58，幂等）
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
    (46, 0,  '资助管理', 'C', '/aid',            'aid:fund:list',        4),
    (47, 46, '项目新增', 'F', NULL,              'aid:fund:add',          1),
    (48, 46, '项目编辑', 'F', NULL,              'aid:fund:update',       2),
    (49, 46, '项目删除', 'F', NULL,              'aid:fund:delete',       3),
    (50, 46, '项目操作', 'F', NULL,              'aid:fund:operate',      4),
    (51, 46, '认定申请', 'F', NULL,              'aid:difficulty:apply',  5),
    (52, 46, '认定列表', 'F', NULL,              'aid:difficulty:list',   6),
    (53, 46, '资助申请', 'F', NULL,              'aid:apply:apply',       7),
    (54, 46, '申请列表', 'F', NULL,              'aid:apply:list',        8),
    (55, 46, '资助评审', 'F', NULL,              'aid:review:add',        9),
    (56, 0,  '党团管理', 'C', '/party',          'party:profile:list',   5),
    (57, 56, '档案管理', 'F', NULL,              'party:profile:add',     1),
    (58, 56, '流程推进', 'F', NULL,              'party:process:advance', 2);

-- ----------------------------------------------------------------------------
-- 3.3 角色-菜单授权（lesson21 权限边界整改后的最终口径）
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
-- 唯一内置账号（密码 123456）：
--   admin —— 系统管理员（拥有全部菜单权限）
-- 其余角色账号、学院/专业/班级等业务基础数据由管理员登录后在系统中创建。
-- ============================================================================


-- =============================================================================
-- 增量：lesson23-assess.sql
-- =============================================================================
-- 第 23 课：综合素质测评 —— 5 张核心表 + 权限点（菜单 59~64，衔接党团 58）
-- ============================================================
-- 【设计总纲】综测的一生：
--   指标库（树形两层，全学年复用）
--     → 方案（选定叶子指标 + 配权重，多方案互不影响）
--     → 打分（自评/班评/辅导员评三类评分人，窗口期内可改）
--     → 计算（截止后：指标得分=三类平均；总分=Σ(得分×权重/100)；班/院排名同分并列）
--     → 发布/公示（结果对 学生 可见）
-- 关键设计（架构文档 11.3）：
--   权重放中间表带属性；计算全用 BigDecimal；锁定后禁止改分；
--   批量计算事务包裹，中途失败整体回滚。
-- ============================================================

-- ── 表 1：assess_indicator 测评指标（树形两层）─────────────────
-- 一级=维度（parent_id=0，仅分组展示）；二级=叶子（打分对象，max_score 生效）。
-- 多学年复用同一指标库；方案通过中间表"选指标+配权重"，与指标本身解耦。
CREATE TABLE IF NOT EXISTS assess_indicator (
                                                id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                                parent_id   BIGINT       NOT NULL DEFAULT 0      COMMENT '父指标ID（0=一级维度）',
                                                name        VARCHAR(100) NOT NULL                COMMENT '指标名称',
    code        VARCHAR(50)  NOT NULL                COMMENT '指标编码（唯一，如 IDEO-11）',
    level       TINYINT      NOT NULL                COMMENT '层级：1一级维度 2二级叶子（打分对象）',
    max_score   DECIMAL(5,2) NOT NULL DEFAULT 100.00 COMMENT '满分（仅叶子生效；统一 100 便于加权）',
    sort        INT          NOT NULL DEFAULT 0      COMMENT '显示排序',
    status      TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0正常 1停用',
    deleted     TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_code (code),
    KEY idx_parent (parent_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测评指标表（树形）';

-- ── 表 2：assess_scheme 测评方案 ──────────────────────────────
-- 一个方案 = 某学年某学期的一次综测；状态机 草稿(0)→启用(1)→锁定(2) 单向。
-- 草稿：配权重/日期；启用：窗口期内打分；锁定：结果冻结（计算完成后操作）。
CREATE TABLE IF NOT EXISTS assess_scheme (
                                             id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
                                             name          VARCHAR(100) NOT NULL                COMMENT '方案名称，如 2025-2026学年第一学期综测',
    academic_year VARCHAR(20) NOT NULL                 COMMENT '学年，如 2025-2026',
    term          TINYINT     NOT NULL DEFAULT 1       COMMENT '学期：1上 2下',
    status        TINYINT     NOT NULL DEFAULT 0       COMMENT '状态机：0草稿 1启用 2锁定',
    start_date    DATE        NOT NULL                 COMMENT '打分开放日期',
    end_date      DATE        NOT NULL                 COMMENT '打分截止日期（截止后才能计算）',
    deleted       TINYINT     NOT NULL DEFAULT 0       COMMENT '逻辑删除：0正常 1已删除',
    create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_year_term (academic_year, term)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测评方案表';

-- ── 表 3：assess_scheme_indicator 方案-指标-权重（中间表）─────
-- 多方案复用同一指标库互不影响——"选指标+配权重"是中间表带属性的标准建模。
-- weight 为百分数（如 12.50 = 12.5%）；启用方案时校验全部叶子权重之和=100。
CREATE TABLE IF NOT EXISTS assess_scheme_indicator (
                                                       id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                                       scheme_id    BIGINT       NOT NULL                COMMENT '方案ID（→assess_scheme.id）',
                                                       indicator_id BIGINT       NOT NULL                COMMENT '叶子指标ID（→assess_indicator.id）',
                                                       weight       DECIMAL(5,2) NOT NULL                COMMENT '权重（百分数，全部叶子之和须=100）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_scheme_indicator (scheme_id, indicator_id),
    KEY idx_scheme (scheme_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='方案-指标-权重表';

-- ── 表 4：assess_record 测评打分记录 ─────────────────────────
-- 打分与"评审留痕"不同：窗口期内允许改（upsert），锁定后冻结。
-- 唯一键 (scheme, student, indicator, scorer_type) 是 upsert 的判重依据；
-- 指标得分 = 该指标下三类评分的算术平均（缺的角色不计入平均）。
CREATE TABLE IF NOT EXISTS assess_record (
                                             id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                             scheme_id   BIGINT       NOT NULL                COMMENT '方案ID',
                                             student_id  BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
                                             indicator_id BIGINT      NOT NULL                COMMENT '叶子指标ID（→assess_indicator.id）',
                                             scorer_type TINYINT      NOT NULL                COMMENT '评分人类型：1自评 2班评 3辅导员评',
                                             scorer_id   BIGINT       NOT NULL                COMMENT '评分人用户ID（→sys_user.id，审计）',
                                             score       DECIMAL(5,2) NOT NULL                COMMENT '分值（0~指标满分）',
    remark      VARCHAR(500) DEFAULT NULL            COMMENT '评分备注',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间（upsert 时间戳）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_score (scheme_id, student_id, indicator_id, scorer_type),
    KEY idx_student (student_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测评打分记录表';

-- ── 表 5：assess_result 测评结果（含排名）─────────────────────
-- 一个方案一个学生一行；total_score 由计算任务生成（BigDecimal 定格）；
-- class_rank/college_rank 同分并列（1,1,3 式）；status 由发布动作推进。
CREATE TABLE IF NOT EXISTS assess_result (
                                             id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                             scheme_id    BIGINT       NOT NULL                COMMENT '方案ID',
                                             student_id   BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
                                             total_score  DECIMAL(10,2) NOT NULL               COMMENT '总分（加权求和结果，计算时快照）',
    class_rank   INT          DEFAULT NULL            COMMENT '班级排名（同分并列）',
    college_rank INT          DEFAULT NULL            COMMENT '学院排名（同分并列）',
    status       TINYINT      NOT NULL DEFAULT 0      COMMENT '状态机：0草稿 1已发布 2已公示',
    deleted      TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_scheme_student (scheme_id, student_id),
    KEY idx_scheme (scheme_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='测评结果表（含排名）';


-- ============================================================
-- 权限点种子（显式 id 59~64，衔接党团 56~58）
-- 59 方案列表（页面入口） 60 方案管理（dean：建/配权重/启用/锁定/计算）
-- 61 指标维护（dean）     62 打分录入（counselor 班评/辅导员评、student 自评、student_admin 协助）
-- 63 结果查看（按数据范围）64 发布公示（dean/secretary）
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (59, 0, '综合素质测评', 'C', '/assess', 'assess:scheme:list', 6),
    (60, 59, '方案管理', 'F', NULL, 'assess:scheme:manage', 1),
    (61, 59, '指标维护', 'F', NULL, 'assess:indicator:manage', 2),
    (62, 59, '打分录入', 'F', NULL, 'assess:record:add', 3),
    (63, 59, '结果查询', 'F', NULL, 'assess:result:list', 4),
    (64, 59, '结果发布', 'F', NULL, 'assess:result:publish', 5);

-- 自愈式授权（先删范围内不合规则的旧授权，再按规则重建——第 21~22 课定稿口径）
-- admin 不参与业务；dean 全量；secretary 本院结果线；counselor 本班打分+查结果；
-- student_admin 协助录入；student 自评+查本人结果
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 59 AND 64
  AND NOT (
       (r.role_code = 'dean'         AND m.id BETWEEN 59 AND 64)
    OR (r.role_code = 'secretary'    AND m.id IN (59, 63, 64))
    OR (r.role_code = 'counselor'    AND m.id IN (59, 62, 63))
    OR (r.role_code = 'student_admin' AND m.id IN (59, 62))
    OR (r.role_code = 'student'      AND m.id IN (59, 62, 63))
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 59 AND 64
  AND (
    (r.role_code = 'dean'         AND m.id BETWEEN 59 AND 64)
        OR (r.role_code = 'secretary'    AND m.id IN (59, 63, 64))
        OR (r.role_code = 'counselor'    AND m.id IN (59, 62, 63))
        OR (r.role_code = 'student_admin' AND m.id IN (59, 62))
        OR (r.role_code = 'student'      AND m.id IN (59, 62, 63))
    );


-- =============================================================================
-- 增量：lesson24-admin-superuser.sql
-- =============================================================================
-- 第 24 课：权限模型回调 —— admin 恢复"系统最高权限"（含业务，覆盖 dean）
-- 背景：第 21 课曾把 admin 限定为"仅系统管理"。新需求：
--   admin = 系统最高权限（业务全通 + 全量数据范围，高于 dean）。
-- 本脚本只做菜单授权补全；Service 层放行已由代码注入（admin 分支进 requireRole/范围助手）。
-- dean 保持"业务第二高、本院范围"不动。幂等可重放。

-- admin 授权全部菜单（含已有 1~32 与业务 33~64；将来新增菜单重跑本脚本即自动纳入）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin';


-- =============================================================================
-- 增量：lesson25-award.sql
-- =============================================================================
-- 第 25 课：评奖评优 —— 4 张核心表 + 权限点（菜单 65~70，衔接综测 64）
-- ============================================================
-- 【设计总纲】一个奖项的一生（业务规则类模块）：
--   建奖项（名额/金额/评选条件）
--     → 发布申报（0草稿→1申报中，窗口期开放）
--     → 学生自荐 / 辅导员推荐（★资格自动校验：跨模块查综测排名、违纪、困难认定）
--     → 学院审核（1/2）→ 学校审定（3/4）
--     → 定名单（★名额竞争：按综测排名取前 N）→ 公示 → 发文生效
-- 关键设计（架构文档 11.6）：
--   ① 资格自动校验——本模块最大亮点：调 assess 查综测排名、调 disc 查未解除处分、
--      调 aid 查困难认定，任一不满足自动拦截（跨模块 Service 协作的典型实战）；
--   ② 名额竞争——按排名取前 quota，落选者状态自动置"未获奖"；
--   ③ 审核记录 insert-only——评奖是审计数据，只增不改不删。
-- ============================================================

-- ── 表 1：award_item 奖项（评优项目）──────────────────────────
-- 一个奖项 = 一次评选活动：名额、金额、学年、申报窗口 + 评选条件（综测/违纪/困难）。
-- 评选条件直接落在奖项行上（而不是另开"条件表"）：条件数量固定且与奖项一对一，
-- 单独建表只会多一次 JOIN——"一对一不必拆表"是建模常识（对比：指标库多对多才拆）。
CREATE TABLE IF NOT EXISTS award_item (
                                          id                    BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
                                          item_name             VARCHAR(100)  NOT NULL                COMMENT '奖项名称，如 2025-2026学年国家奖学金',
    item_type             TINYINT       NOT NULL                COMMENT '奖项类型：1奖学金 2荣誉称号 3单项奖',
    award_level           TINYINT       NOT NULL                COMMENT '奖项级别：1国家级 2省级 3校级 4院级',
    amount                DECIMAL(10,2) NOT NULL DEFAULT 0.00   COMMENT '奖金金额（荣誉称号=0.00）',
    quota                 INT           NOT NULL                COMMENT '名额（获奖人数上限）',
    academic_year         VARCHAR(20)   NOT NULL                COMMENT '评选学年，如 2025-2026',
    apply_start           DATE          NOT NULL                COMMENT '申报开始日期',
    apply_end             DATE          NOT NULL                COMMENT '申报截止日期',
    assess_scheme_id      BIGINT        DEFAULT NULL            COMMENT '综测方案ID（→assess_scheme.id；NULL=不要求综测排名）',
    max_class_rank        INT           DEFAULT NULL            COMMENT '班级排名要求（≤该值，NULL=不限）',
    max_college_rank      INT           DEFAULT NULL            COMMENT '学院排名要求（≤该值，NULL=不限）',
    require_no_discipline TINYINT       NOT NULL DEFAULT 0      COMMENT '是否要求无未解除处分：0否 1是',
    require_difficulty    TINYINT       NOT NULL DEFAULT 0      COMMENT '是否要求已通过困难认定：0否 1是',
    status                TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0草稿 1申报中 2学院审核中 3学校审定中 4公示中 5已结束 6已取消',
    remark                VARCHAR(500)  DEFAULT NULL            COMMENT '评选说明',
    deleted               TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time           DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_year (academic_year),
    KEY idx_status (status)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优奖项表';

-- ── 表 2：award_application 申请/推荐 ─────────────────────────
-- 唯一键 (item_id, student_id)：同一奖项一人只能申请一次（重复申请靠数据库兜底，
-- Service 先查一次给出友好提示，唯一键是最后防线——"先查后插 + 唯一键"双保险）。
CREATE TABLE IF NOT EXISTS award_application (
                                                 id           BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
                                                 item_id      BIGINT        NOT NULL                COMMENT '奖项ID（→award_item.id）',
                                                 student_id   BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
                                                 apply_type   TINYINT       NOT NULL DEFAULT 1      COMMENT '申请方式：1自荐 2辅导员推荐',
                                                 reason       VARCHAR(1000) NOT NULL                COMMENT '申请理由 / 推荐意见',
    materials    VARCHAR(500)  DEFAULT NULL            COMMENT '证明材料说明（附件清单/路径）',
    status       TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0待审核 1学院通过 2学院驳回 3学校通过 4学校驳回 5已获奖 6未获奖',
    recommend_by BIGINT        DEFAULT NULL            COMMENT '推荐人用户ID（apply_type=2 时必填）',
    deleted      TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_student (item_id, student_id),
    KEY idx_student (student_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优申请表';

-- ── 表 3：award_review 审核记录（insert-only）─────────────────
-- 通用评审表模式（与 aid_review 同源）：只插入、不更新、不删除——审核意见是审计证据。
-- review_level 区分学院/学校两级；同一申请最多两条（每级一条，由 Service 状态机保证）。
CREATE TABLE IF NOT EXISTS award_review (
                                            id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                            application_id BIGINT       NOT NULL                COMMENT '申请ID（→award_application.id）',
                                            review_level   TINYINT      NOT NULL                COMMENT '审核层级：1学院 2学校',
                                            reviewer_id    BIGINT       NOT NULL                COMMENT '审核人用户ID（→sys_user.id，审计）',
                                            result         TINYINT      NOT NULL                COMMENT '审核结论：1通过 2驳回',
                                            opinion        VARCHAR(500) DEFAULT NULL            COMMENT '审核意见',
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_application (application_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优审核记录表';

-- ── 表 4：award_result 获奖结果（含公示/发文）─────────────────
-- rank_no = 项目内名次（名额竞争的产物，1~quota）；status 由公示/发文动作推进。
-- 落选者不写本表——结果表只记"获奖者"，落选在申请状态里体现（5已获奖/6未获奖）。
CREATE TABLE IF NOT EXISTS award_result (
                                            id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                            item_id         BIGINT       NOT NULL                COMMENT '奖项ID（→award_item.id）',
                                            application_id  BIGINT       NOT NULL                COMMENT '申请ID（→award_application.id）',
                                            student_id      BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id，冗余便于查询）',
                                            rank_no         INT          NOT NULL                COMMENT '项目内获奖名次（1~名额，名额竞争的排序键）',
                                            status          TINYINT      NOT NULL DEFAULT 0      COMMENT '状态机：0待公示 1公示中 2已生效',
                                            publicize_start DATE         DEFAULT NULL            COMMENT '公示开始日期',
                                            publicize_end   DATE         DEFAULT NULL            COMMENT '公示结束日期',
                                            doc_no          VARCHAR(100) DEFAULT NULL            COMMENT '发文号（生效时回填，如 校学字〔2026〕8号）',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_student (item_id, student_id),
    KEY idx_item (item_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优结果表';


-- ============================================================
-- 权限点种子（显式 id 65~70，衔接综测 59~64）
-- 65 奖项列表（页面入口） 66 奖项管理（建/编辑/发布/流转）
-- 67 申请推荐（学生自荐 / 辅导员推荐） 68 审核（学院/学校两级）
-- 69 结果查看（按数据范围） 70 结果发布（定名单/公示/发文）
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (65, 0, '评奖评优', 'C', '/award', 'award:item:list', 7),
    (66, 65, '奖项管理', 'F', NULL, 'award:item:manage', 1),
    (67, 65, '申请推荐', 'F', NULL, 'award:apply:add', 2),
    (68, 65, '审核', 'F', NULL, 'award:review:handle', 3),
    (69, 65, '结果查询', 'F', NULL, 'award:result:list', 4),
    (70, 65, '结果发布', 'F', NULL, 'award:result:publish', 5);

-- 自愈式授权（先删范围内不合规则的旧授权，再按规则重建——第 21~22 课定稿口径）
-- dean 全量（业务第二高）；secretary 本院审核线；counselor 推荐+查结果；student 自荐+查本人结果。
-- admin 由第 24 课"系统最高权限"口径统一授权（本文件末尾单独补一条，避免依赖执行顺序）。
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 65 AND 70
  AND NOT (
       (r.role_code = 'dean'      AND m.id BETWEEN 65 AND 70)
    OR (r.role_code = 'secretary' AND m.id IN (65, 68, 69, 70))
    OR (r.role_code = 'counselor' AND m.id IN (65, 67, 69))
    OR (r.role_code = 'student'   AND m.id IN (65, 67, 69))
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 65 AND 70
  AND (
    (r.role_code = 'dean'      AND m.id BETWEEN 65 AND 70)
        OR (r.role_code = 'secretary' AND m.id IN (65, 68, 69, 70))
        OR (r.role_code = 'counselor' AND m.id IN (65, 67, 69))
        OR (r.role_code = 'student'   AND m.id IN (65, 67, 69))
    );

-- admin 系统最高权限（第 24 课口径的增量补齐：新模块菜单发布后必须同步给 admin）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND m.id BETWEEN 65 AND 70;


-- =============================================================================
-- 增量：lesson26-crisis.sql
-- =============================================================================
-- 第 26 课：危机处理（突发事件）—— 3 张核心表 + 权限点（菜单 71~76，衔接评奖 70）
-- ============================================================
-- 【设计总纲】一起突发事件的一生（事件类模块，强调时效性与留痕）：
--   上报（★上报即存，不允许草稿拖延；自动生成事件编号）
--     → 处置过程时间线（crisis_action：措施 + 执行人 + 效果，append-only）
--     → 标记已处置 → 总结复盘（crisis_summary：原因/经过/教训/改进）
-- 关键设计（架构文档 11.8）：
--   ① 上报即存——危机事件没有"草稿"这个状态，晚一分钟都是风险；
--   ② 重大事件（等级 ≥ 重大）自动站内通知书记/管理员（即时提醒）；
--   ③ 时间线数据组织——处置记录按时间正序排列，构成可追溯的处置过程；
--   ④ 分级分类统计——按类型/等级/学院 GROUP BY 聚合，支撑态势研判。
-- ============================================================

-- ── 表 1：crisis_incident 突发事件 ────────────────────────────
-- incident_no 是业务编号（CJ + 日期 + 3 位流水），对外展示与归档用；
-- student_id/class_id/college_id 三列冗余：student_id 是"主责学生"（可空，如公共卫生事件），
-- class_id/college_id 用于数据范围过滤（避免每次 JOIN 学生表算范围）。
CREATE TABLE IF NOT EXISTS crisis_incident (
                                               id                  BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
                                               incident_no         VARCHAR(32)   NOT NULL                COMMENT '事件编号（CJ+日期+流水，唯一）',
    incident_type       TINYINT       NOT NULL                COMMENT '类型：1人身安全 2心理危机 3舆情 4公共卫生 5自然灾害 6其他',
    incident_level      TINYINT       NOT NULL                COMMENT '等级：1一般 2较大 3重大 4特别重大（≥3 触发通知）',
    title               VARCHAR(100)  NOT NULL                COMMENT '事件标题',
    occur_time          DATETIME      NOT NULL                COMMENT '发生时间',
    location            VARCHAR(200)  DEFAULT NULL            COMMENT '发生地点',
    description         VARCHAR(2000) NOT NULL                COMMENT '事件描述（必填，上报即存）',
    student_id          BIGINT        DEFAULT NULL            COMMENT '主责学生档案ID（→stu_student.id，可空）',
    class_id            BIGINT        DEFAULT NULL            COMMENT '班级ID（冗余：辅导员本班范围）',
    college_id          BIGINT        DEFAULT NULL            COMMENT '学院ID（冗余：书记/院长本院范围）',
    involve_student_ids VARCHAR(500)  DEFAULT NULL            COMMENT '涉及学生ID列表（逗号分隔，仅展示用）',
    reporter_id         BIGINT        NOT NULL                COMMENT '上报人用户ID（→sys_user.id）',
    report_time         DATETIME      NOT NULL                COMMENT '上报时间',
    status              TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0待处置 1处置中 2已处置 3已复盘',
    conclusion          VARCHAR(500)  DEFAULT NULL            COMMENT '处置结论（标记已处置时写入）',
    deleted             TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除（审计数据一般不允许删）',
    create_time         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_incident_no (incident_no),
    KEY idx_status (status),
    KEY idx_level (incident_level),
    KEY idx_college (college_id),
    KEY idx_class (class_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='突发事件表';

-- ── 表 2：crisis_action 处置过程记录（时间线，append-only）─────
-- 与 award_review 同源：只有 insert + 查询，没有 update/delete——
-- 处置过程是事后复盘的证据，改了就失去追溯价值。
CREATE TABLE IF NOT EXISTS crisis_action (
                                             id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
                                             incident_id BIGINT        NOT NULL                COMMENT '事件ID（→crisis_incident.id）',
                                             action_time DATETIME      NOT NULL                COMMENT '处置时间',
                                             measure     VARCHAR(1000) NOT NULL                COMMENT '处置措施',
    executor_id BIGINT        NOT NULL                COMMENT '执行人用户ID（→sys_user.id）',
    effect      VARCHAR(500)  DEFAULT NULL            COMMENT '处置效果',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_incident (incident_id, action_time)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='危机处置过程表（时间线）';

-- ── 表 3：crisis_summary 处置总结与复盘（与事件一对一）────────
-- 一对一关系用唯一键 uk_incident 表达：一个事件只能写一份总结（要改就覆盖，见 Service）。
CREATE TABLE IF NOT EXISTS crisis_summary (
                                              id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
                                              incident_id      BIGINT        NOT NULL                COMMENT '事件ID（→crisis_incident.id）',
                                              cause_analysis   VARCHAR(2000) DEFAULT NULL            COMMENT '原因分析',
    handling_process VARCHAR(2000) DEFAULT NULL            COMMENT '处置经过与结果',
    lesson           VARCHAR(2000) DEFAULT NULL            COMMENT '经验教训',
    improvement      VARCHAR(2000) DEFAULT NULL            COMMENT '改进措施',
    summary_by       BIGINT        NOT NULL                COMMENT '总结人用户ID',
    summary_time     DATETIME      NOT NULL                COMMENT '总结时间',
    create_time      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_incident (incident_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='危机处置总结表';


-- ============================================================
-- 权限点种子（显式 id 71~76，衔接评奖 70）
-- 71 事件列表（页面入口） 72 事件上报 73 处置记录 74 处置流转（标记已处置）
-- 75 总结复盘 76 统计分析
-- 角色口径（架构文档 8.2）：管理员●、书记◐本院处置、辅导员◐本班上报/处置、学生不可见。
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (71, 0, '危机处理', 'C', '/crisis', 'crisis:incident:list', 8),
    (72, 71, '事件上报', 'F', NULL, 'crisis:incident:add', 1),
    (73, 71, '处置记录', 'F', NULL, 'crisis:action:add', 2),
    (74, 71, '处置流转', 'F', NULL, 'crisis:incident:handle', 3),
    (75, 71, '总结复盘', 'F', NULL, 'crisis:summary:add', 4),
    (76, 71, '统计分析', 'F', NULL, 'crisis:incident:stats', 5);

-- 自愈式授权（先删范围内不合规则的旧授权，再按规则重建——第 21~22 课定稿口径）
-- dean 全量（业务第二高）；secretary 本院处置线（不含上报）；counselor 本班上报+处置；student 无权限。
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 71 AND 76
  AND NOT (
       (r.role_code = 'dean'      AND m.id BETWEEN 71 AND 76)
    OR (r.role_code = 'secretary' AND m.id IN (71, 73, 74, 75, 76))
    OR (r.role_code = 'counselor' AND m.id IN (71, 72, 73, 74))
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 71 AND 76
  AND (
    (r.role_code = 'dean'      AND m.id BETWEEN 71 AND 76)
        OR (r.role_code = 'secretary' AND m.id IN (71, 73, 74, 75, 76))
        OR (r.role_code = 'counselor' AND m.id IN (71, 72, 73, 74))
    );

-- admin 系统最高权限（第 24 课口径：新模块菜单发布后同步给 admin）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND m.id BETWEEN 71 AND 76;


-- =============================================================================
-- 增量：lesson27-perm-fix.sql
-- =============================================================================
-- 第 27 课（系统模块补齐）：权限点缺失修复 + 用户新增
-- ============================================================
-- 【问题】代码里 @SaCheckPermission 用了 3 个权限点，但 sys_menu 里从来没有这些行：
--   system:role:update  → 角色编辑（PUT /system/role/{id}）
--   system:role:assign  → 菜单权限页 + 分配菜单（GET/PUT /system/menu/**）
--   system:user:assign  → 用户分配角色（POST /system/user/{id}/roles）
-- 后果：按钮 v-if 恒 false（界面看不到），即使调接口也恒 403（admin 的权限同样来自菜单表）。
-- 【教训】权限点是"数据"，不是"代码常量"——写 @SaCheckPermission 时必须同步种菜单，
-- 否则功能"看起来实现了，实际永远进不去"。
-- ============================================================

-- 显式 id 77~79（衔接危机 71~76）；parent 2=用户管理、3=角色管理
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (77, 3, '角色修改', 'F', NULL, 'system:role:update', 3),
    (78, 3, '分配菜单', 'F', NULL, 'system:role:assign', 4),
    (79, 2, '分配角色', 'F', NULL, 'system:user:assign', 3);

-- 系统管理权限只授 admin（系统维护模块的口径：其他角色只有通知/参数只读）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND m.id IN (77, 78, 79);

-- 校验：这三个权限点现在应能查到且 admin 已授权
SELECT m.id, m.menu_name, m.perms, COUNT(rm.role_id) AS granted_roles
FROM sys_menu m
         LEFT JOIN sys_role_menu rm ON rm.menu_id = m.id
WHERE m.id IN (77, 78, 79)
GROUP BY m.id, m.menu_name, m.perms;


-- =============================================================================
-- 增量：lesson29-party-person.sql
-- =============================================================================
-- 第 29 课：党团档案支持教师（整改 17/18）
-- ============================================================
-- 现状：party_profile.student_id NOT NULL UNIQUE —— 只能存学生档案。
-- 整改：
--   ① student_id 允许 NULL（教师档案没有学生档案）；
--   ② 新增 person_type（1教师 2学生，默认 2）区分师生；
--   ③ 新增 user_id（教师/学生对应的登录账号），并对教师档案建唯一键（MySQL 唯一键允许多个 NULL）。
-- ============================================================

-- 【整改 M-29】原为裸 ALTER：重复执行报 1060（Duplicate column）会让 mysql CLI 中止，
-- 其后 lesson44~49 的种子与迁移标记全部不再执行。改为 information_schema 守卫的动态 DDL。
DROP PROCEDURE IF EXISTS party_profile_v2_alter;
DELIMITER $$
CREATE PROCEDURE party_profile_v2_alter()
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'party_profile' AND column_name = 'person_type') = 0 THEN
        ALTER TABLE party_profile
            MODIFY COLUMN student_id BIGINT NULL COMMENT '学生档案ID（→stu_student.id；教师档案为 NULL）',
            ADD COLUMN person_type TINYINT NOT NULL DEFAULT 2 COMMENT '人员类型：1教师 2学生' AFTER student_id,
            ADD COLUMN user_id BIGINT NULL COMMENT '登录账号ID（→sys_user.id；教师档案必填）' AFTER person_type,
            ADD UNIQUE KEY uk_user (user_id);
    END IF;
END$$
DELIMITER ;
CALL party_profile_v2_alter();
DROP PROCEDURE IF EXISTS party_profile_v2_alter;



-- =============================================================================
-- 增量：lesson29-party-crud.sql
-- =============================================================================
-- 第 29 课：党团档案增删改查权限（整改 17/18）
-- 80 编辑档案 / 81 删除档案（父菜单 56 党团管理）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (80, 56, '编辑档案', 'F', NULL, 'party:profile:update', 3),
    (81, 56, '删除档案', 'F', NULL, 'party:profile:delete', 4);

-- dean/secretary/counselor 可维护（数据范围：本院/本班）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id IN (80, 81) AND r.role_code IN ('dean', 'secretary', 'counselor');

-- admin 系统最高权限
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND m.id IN (80, 81);

SELECT r.role_code, GROUP_CONCAT(m.perms ORDER BY m.id) party_perms
FROM sys_role r JOIN sys_role_menu rm ON rm.role_id = r.id JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.perms LIKE 'party:%'
GROUP BY r.role_code;


-- =============================================================================
-- 增量：lesson29-perm-fixes.sql
-- =============================================================================
-- 第 29 课：整改权限补齐（书记/辅导员参与违纪与资助管理）
-- ============================================================
-- 依据用户整改单：
--   14 学工书记要可以新增违纪事件        → secretary 补 disc:case:add(40)
--   15 学工书记要可以对资助管理增删改查  → secretary 补 aid:fund:add/update/delete/operate(47~50)
--   10 辅导员可以对资助进行管理申请      → counselor 补 aid:fund:add/update(47,48)
-- 说明：菜单权限是"入口"，Service 层角色闸同步放开（AidServiceImpl/DiscServiceImpl）。
-- ============================================================

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0
  AND (
    (r.role_code = 'secretary' AND m.id IN (40, 47, 48, 49, 50))
        OR (r.role_code = 'counselor' AND m.id IN (47, 48))
    );

-- 校验：各角色的违纪/资助权限点
SELECT r.role_code, GROUP_CONCAT(m.perms ORDER BY m.id) perms
FROM sys_role r
         JOIN sys_role_menu rm ON rm.role_id = r.id
         JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.perms LIKE 'disc:%' OR m.perms LIKE 'aid:fund%'
GROUP BY r.role_code;


-- =============================================================================
-- 增量：lesson29-stuadmin-as-student.sql
-- =============================================================================
-- 第 29 课：学生管理员 = 学生（先完全等同，后续再单独扩展"活动管理"）
-- ============================================================
-- 用户口径：学生管理员本质仍是学生 → 先与学生完全相同的权限与界面；
-- 后续新增"活动"模块时，再单独授予学生管理员活动管理权限（见 docs/03 后续计划）。
-- 做法：把 student 角色的全部菜单复制给 student_admin（幂等）。
-- ============================================================

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT sa.id, rm.menu_id
FROM sys_role sa
         JOIN sys_role st ON st.role_code = 'student'
         JOIN sys_role_menu rm ON rm.role_id = st.id
WHERE sa.role_code = 'student_admin' AND sa.deleted = 0;

-- 校验：两角色菜单应完全一致
SELECT r.role_code, GROUP_CONCAT(rm.menu_id ORDER BY rm.menu_id) menus
FROM sys_role r JOIN sys_role_menu rm ON rm.role_id = r.id
WHERE r.role_code IN ('student', 'student_admin')
GROUP BY r.role_code;



-- =============================================================================
-- 增量：lesson30-student-crud-perms.sql
-- =============================================================================
-- 第 30 课：学生管理操作按钮可见性（整改：学生以上身份可增删改查）
-- ============================================================
-- 用户口径：
--   ① 学生以上的身份（辅导员/书记/院长）在学生管理中可查看学生信息；
--   ② 操作按钮可以显示——因为数据范围已限制为"本院/本班"，越权由 Service 复核兜底。
-- 现状：admin/dean 已有 33~36；counselor 有 33,34,35（缺删除）；secretary 只有 33。
-- 本次：secretary 补 34(新增)/35(修改)/36(删除)；counselor 补 36(删除)。
-- ============================================================

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0
  AND (
    (r.role_code = 'secretary' AND m.id IN (34, 35, 36))
        OR (r.role_code = 'counselor' AND m.id IN (36))
    );

-- 校验
SELECT r.role_code, GROUP_CONCAT(m.id ORDER BY m.id) student_menus
FROM sys_role r JOIN sys_role_menu rm ON rm.role_id = r.id JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 33 AND 36
GROUP BY r.role_code;



-- =============================================================================
-- 增量：lesson32-activity.sql
-- =============================================================================
-- 第 32 课：活动管理模块（学生管理员的第一个"管理权限"）
-- ============================================================
-- 需求（用户口径，见 docs/03 后续计划）：
--   学生可浏览并报名活动；学生管理员在"与学生完全同权"的基线上，
--   额外获得活动管理权限（创建/发布/编辑/取消/名单）。
--
-- 本脚本做三件事：
--   ① 建两张表：act_activity（活动）、act_signup（报名）
--   ② 种 4 个菜单权限点（82~85，接着现有最大 id=81 往下编）
--   ③ 授权：student 只看+报名；student_admin 追加管理权；admin 全通
--
-- 幂等：建表用 IF NOT EXISTS，菜单/授权用 INSERT IGNORE，可重复执行。
-- ============================================================

-- ---------------------------------------------------------------------------
-- ① 活动主表
-- ---------------------------------------------------------------------------
-- 设计要点（对照 AidFundItem 那张表体会差异）：
--   · status 是状态机（0草稿 1报名中 2报名结束 3进行中 4已结束 5已取消），
--     合法流转由 Java 枚举 ActActivityStatus 的转移表声明，SQL 不参与判断；
--   · signup_count 是"冗余计数"：报名/取消时在同一事务里 +1 / -1。
--     为什么不每次 COUNT(*)？——列表页要显示"已报 12/50"，逐行 COUNT 会 N+1；
--     冗余计数的代价是必须保证一致性（本课的重点之一）；
--   · capacity = 0 表示不限名额（与 AidFundItem.quota 同口径）。
CREATE TABLE IF NOT EXISTS act_activity (
                                            id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                            title           VARCHAR(100) NOT NULL                COMMENT '活动标题',
    category        TINYINT      NOT NULL DEFAULT 1      COMMENT '活动类别：1文体艺术 2学术创新 3实习创业 4道德修养 5技能培训 6身心发展 7社会工作 8志愿服务 9其它（ActCategory 枚举）',
    content         TEXT         DEFAULT NULL            COMMENT '活动详情',
    location        VARCHAR(100) DEFAULT NULL            COMMENT '活动地点',
    start_time      DATETIME     NOT NULL                COMMENT '活动开始时间',
    end_time        DATETIME     NOT NULL                COMMENT '活动结束时间',
    signup_deadline DATETIME     NOT NULL                COMMENT '报名截止时间（须早于开始时间）',
    capacity        INT          NOT NULL DEFAULT 0      COMMENT '名额上限，0=不限',
    signup_count    INT          NOT NULL DEFAULT 0      COMMENT '已报名人数（冗余计数，事务内维护）',
    status          TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0草稿 1报名中 2报名结束 3进行中 4已结束 5已取消（ActActivityStatus 枚举）',
    publisher_id    BIGINT       NOT NULL                COMMENT '发布人（sys_user.id）',
    academic_year   VARCHAR(20)  DEFAULT NULL            COMMENT '所属学年（如 2026-2027；决定本活动 PU 的学年归属）',
    remark          VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted         TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    KEY idx_status_start (status, start_time),
    KEY idx_publisher (publisher_id),
    KEY idx_academic_year (academic_year, status)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生活动';

-- ---------------------------------------------------------------------------
-- ② 报名表
-- ---------------------------------------------------------------------------
-- 设计要点：
--   · UNIQUE KEY uk_activity_student：同一活动同一学生只能有一条记录。
--     这是"防重复报名"的**最后一道闸门**——并发下 Service 的"先查后插"会双双通过，
--     只有数据库唯一键能兜住（第 10 课建档撞 uk_username 的同款套路）；
--   · status：1已报名 2已取消 3已签到（取消不删行，保留痕迹，方便统计与恢复）；
--   · student_id 指向 stu_student.id（学生档案），不是 sys_user.id —— 与全项目口径一致。
CREATE TABLE IF NOT EXISTS act_signup (
                                          id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                          activity_id  BIGINT       NOT NULL                COMMENT '活动 ID',
                                          student_id   BIGINT       NOT NULL                COMMENT '学生档案 ID（stu_student.id）',
                                          status       TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：1已报名 2已取消 3已签到（ActSignupStatus 枚举）',
                                          remark       VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    signup_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报名时间',
    cancel_time  DATETIME     DEFAULT NULL            COMMENT '取消时间',
    deleted      TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_activity_student (activity_id, student_id),
    KEY idx_student (student_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动报名';

-- ---------------------------------------------------------------------------
-- ③ 菜单权限点（82~85）
-- ---------------------------------------------------------------------------
-- 82 活动管理（C 菜单）：进列表页；学生/学生管理员/管理岗都能看
-- 83 活动维护（F 按钮）：创建/发布/编辑/取消/删除——只有学生管理员 + admin
-- 84 报名名单（F 按钮）：看某活动的报名名单——只有学生管理员 + admin
-- 85 我的活动（C 菜单）：学生侧入口（我的报名/取消报名）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (82, 0,  '活动管理', 'C', '/activity',    'activity:list',        6),
    (83, 82, '活动维护', 'F', NULL,           'activity:manage',      1),
    (84, 82, '报名名单', 'F', NULL,           'activity:signup:list', 2),
    (85, 0,  '我的活动', 'C', '/my-activity', 'activity:signup',      7);

-- ---------------------------------------------------------------------------
-- ④ 授权
-- ---------------------------------------------------------------------------
-- student：活动列表 + 我的活动（报名/取消/查看本人报名）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND r.role_code = 'student' AND m.id IN (82, 85);

-- student_admin：在"与学生同权"的基线上，追加 83（维护）与 84（名单）
--   ⚠️ 注意：student_admin 的基线菜单由 lesson29-stuadmin-as-student.sql 复制自 student，
--   本脚本只追加"多出来的"两个按钮权限，不动基线（用户口径：不动基线）。
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND r.role_code = 'student_admin' AND m.id IN (82, 83, 84, 85);

-- 管理岗（dean/secretary/counselor）：只读浏览活动列表
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND r.role_code IN ('dean', 'secretary', 'counselor') AND m.id = 82;

-- admin：系统最高权限，四个都拿
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND m.id IN (82, 83, 84, 85);

-- ---------------------------------------------------------------------------
-- ⑤ 校验（执行后应看到各角色的活动权限点）
-- ---------------------------------------------------------------------------
SELECT r.role_code, GROUP_CONCAT(m.perms ORDER BY m.id) activity_perms
FROM sys_role r
         JOIN sys_role_menu rm ON rm.role_id = r.id
         JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.perms LIKE 'activity:%'
GROUP BY r.role_code;


-- =============================================================================
-- 增量：lesson35-org.sql
-- =============================================================================
-- 第 35 课：社团与学生会（组织地基）
-- ============================================================
-- 需求口径（完整设计见 docs/13-社团与学生会模块设计方案.md）：
--   · 统一组织模型 org_unit（1社团 2学生会，parent_id 自关联表达"学生会→部门"）；
--   · 成员表 org_member：身份存业务表——绝不给每个社团建系统角色（100 个社团 = 100 个角色）；
--   · 身份只存"正/副"rank，不存称谓：部长 ≡ 负责人（同为正职），权限判定只认 1/2/3；
--     正职可多人（学生会主席团 3 人）；一人管几个部门 = 成员表多行；
--   · 除团委书记（老师）外全部是学生：团委书记 = secretary 角色账号（审批人）+ 学生会 advisor，
--     不进 org_member（成员表 student_id 指向 stu_student，教师没有学生档案）；
--   · 成立/解散走审批：org_apply 单级审批一张表，审批人 = 院团委（secretary），admin 系统兜底。
-- 本脚本三段（全部幂等，可重复执行）：
--   ① 建表  ② 菜单 86~92 + 角色 club_leader  ③ 授权
-- 说明：sys_role_menu 上有唯一键 uk_role_menu(role_id, menu_id)（见 init.sql 建表段），
--       所以 INSERT IGNORE 本身就能防重；下面的授权语句额外写了 NOT EXISTS，属显式防重（非必需，便于阅读）。
-- ============================================================

-- ---------------------------------------------------------------------------
-- ① 建表
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS org_unit (
                                        id                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                        unit_code         VARCHAR(50)  NOT NULL                COMMENT '组织编号（唯一，如 CLUB_CS/SU_ORG/SU_ORG_PROP）',
    unit_name         VARCHAR(100) NOT NULL                COMMENT '组织名称',
    unit_type         TINYINT      NOT NULL                COMMENT '类型：1社团 2学生会（含其部门）（OrgUnitType 枚举）',
    parent_id         BIGINT       NOT NULL DEFAULT 0      COMMENT '上级组织 ID，0=顶层；学生会部门指向所属学生会',
    college_id        BIGINT       NOT NULL                COMMENT '挂靠学院 ID（edu_college.id，院级口径下必填）',
    advisor           VARCHAR(50)  DEFAULT NULL            COMMENT '指导老师（团委书记/指导老师，教师，可空）',
    description       VARCHAR(500) DEFAULT NULL            COMMENT '组织简介',
    founded_date      DATE         DEFAULT NULL            COMMENT '成立日期',
    status            TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：1正常 2已解散（OrgUnitStatus 枚举）',
    sort              INT          NOT NULL DEFAULT 0      COMMENT '排序号',
    create_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted           TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    uk_unit_code_active VARCHAR(100) GENERATED ALWAYS AS (IF(deleted = 0, unit_code, NULL)) VIRTUAL,
    UNIQUE KEY uk_unit_code_active (uk_unit_code_active),
    KEY idx_parent (parent_id),
    KEY idx_college (college_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生组织（社团/学生会）';
-- 注：负责人不设单列——学生会主席团 3 人（正职可多人），
--     负责人/团委副书记从 org_member（member_role IN (1,3)）推导，避免维护第二份事实。

-- 设计要点：uk_unit_student 是"防重复入社"的最后一道闸门——并发下 Service 的"先查后插"
-- 会双双通过，只有数据库唯一键能兜住（与 act_signup 的 uk_activity_student 同款套路）。
CREATE TABLE IF NOT EXISTS org_member (
                                          id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                          unit_id     BIGINT       NOT NULL                COMMENT '组织 ID（org_unit.id）',
                                          student_id  BIGINT       NOT NULL                COMMENT '学生档案 ID（stu_student.id，与全项目口径一致，不是 sys_user.id）',
                                          member_role TINYINT      NOT NULL DEFAULT 5      COMMENT '身份：1正职(主席/部长/负责人/社长,可多人) 2副职 3团委副书记 4干事 5成员（OrgMemberRole 枚举）',
                                          join_date   DATE         DEFAULT NULL            COMMENT '加入日期',
                                          quit_date   DATE         DEFAULT NULL            COMMENT '退出日期（在册时为空）',
                                          status      TINYINT      NOT NULL DEFAULT 1      COMMENT '状态：1在册 2已退出（OrgMemberStatus 枚举）',
                                          remark      VARCHAR(255) DEFAULT NULL            COMMENT '备注（可记具体称谓，如"宣传部部长"）',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted     TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_unit_student (unit_id, student_id),
    KEY idx_student (student_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='组织成员';

-- 单级审批一张表：status + 审批人 + 意见直接放主表（对照 leave_apply+leave_approve 体会差异）
CREATE TABLE IF NOT EXISTS org_apply (
                                         id                   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                         apply_type           TINYINT      NOT NULL                COMMENT '申请类型：1成立 2解散（OrgApplyType 枚举）',
                                         target_unit_id       BIGINT       DEFAULT NULL            COMMENT '解散时必填：要解散的组织 ID',
                                         applicant_student_id BIGINT       NOT NULL                COMMENT '申请人学生档案 ID（stu_student.id）',
                                         unit_type            TINYINT      DEFAULT NULL            COMMENT '成立时必填：1社团 2学生会',
                                         unit_name            VARCHAR(100) DEFAULT NULL            COMMENT '成立时的组织名称',
    parent_id            BIGINT       DEFAULT NULL            COMMENT '成立"部门"时指向所属学生会 ID',
    college_id           BIGINT       NOT NULL                COMMENT '归属学院 ID（由申请人档案推导，服务端落库，前端不传）',
    advisor              VARCHAR(50)  DEFAULT NULL            COMMENT '指导老师',
    reason               VARCHAR(500) DEFAULT NULL            COMMENT '申请理由',
    status               TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0待审批 1通过 2驳回 3撤回（OrgApplyStatus 枚举）',
    reviewer_id          BIGINT       DEFAULT NULL            COMMENT '审批人（sys_user.id，教师=团委书记口径）',
    review_opinion       VARCHAR(255) DEFAULT NULL            COMMENT '审批意见（驳回时必填）',
    review_time          DATETIME     DEFAULT NULL            COMMENT '审批时间',
    apply_time           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    create_time          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted              TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    KEY idx_status_college (status, college_id),
    KEY idx_applicant (applicant_student_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='组织成立/解散申请';

-- 入社/任职申请（第 35 课补充口径）：
--   · 普通学生可报名加入组织（可选部门）→ 该组织管理身份（正职/副职/团委副书记）或院级审批；
--   · 在册成员可申请任职（正职/副职/团委副书记）→ 该组织正职/团委副书记或院级审批（人事是建制）。
--   两类申请共用一张表，apply_type 区分；审批 UPDATE 带 status=0 前置条件防并发双击。
CREATE TABLE IF NOT EXISTS org_member_apply (
                                                id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                                apply_type     TINYINT      NOT NULL                COMMENT '申请类型：1入社 2任职（OrgMemberApplyType 枚举）',
                                                unit_id        BIGINT       NOT NULL                COMMENT '目标组织 ID（org_unit.id）',
                                                student_id     BIGINT       NOT NULL                COMMENT '申请人学生档案 ID（stu_student.id）',
                                                target_role    TINYINT      DEFAULT NULL            COMMENT '任职申请必填：1正职 2副职 3团委副书记',
                                                reason         VARCHAR(500) DEFAULT NULL            COMMENT '申请理由',
    status         TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0待审批 1通过 2驳回（OrgApplyStatus 枚举）',
    reviewer_id    BIGINT       DEFAULT NULL            COMMENT '审批人（sys_user.id）',
    review_opinion VARCHAR(255) DEFAULT NULL            COMMENT '审批意见（驳回时必填）',
    review_time    DATETIME     DEFAULT NULL            COMMENT '审批时间',
    apply_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted        TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    PRIMARY KEY (id),
    KEY idx_unit_status (unit_id, status),
    KEY idx_student (student_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='入社/任职申请';

-- ---------------------------------------------------------------------------
-- ② 菜单 86~92（接现有 max=85；93 活动审批留给第 37 课）
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (86, 0,  '社团与学生会', 'C', '/org',    'org:list',           8),
    (87, 86, '组织维护',     'F', NULL,      'org:manage',         1),
    (88, 86, '成员名单',     'F', NULL,      'org:member:list',    2),
    (89, 86, '成员维护',     'F', NULL,      'org:member:manage',  3),
    (90, 0,  '我的组织',     'C', '/my-org', 'org:my',             9),
    (91, 86, '组织申请',     'F', NULL,      'org:apply',          4),
    (92, 86, '组织审批',     'F', NULL,      'org:approve',        5);

-- 新角色：社团负责人（功能权限由角色给，数据范围由 org_member 给——身份不是角色）
-- sys_role.role_code 有唯一键 → INSERT IGNORE 天然幂等；不写死 id（角色 id 可能漂移，教训见踩坑 7）
INSERT IGNORE INTO sys_role (role_code, role_name, sort, status, deleted, remark)
VALUES ('club_leader', '社团负责人', 5, 0, 0,
        '社团/学生会负责人：管本组织的事务；数据范围由 org_member.member_role 决定（第 35 课）');

-- ---------------------------------------------------------------------------
-- ④ 授权（7 角色矩阵，见 docs/13 第 7.2 节）
--    sys_role_menu 没有唯一键 → 用 NOT EXISTS 防重，才能做到"脚本可重复执行"
-- ---------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id
FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 86 AND 92
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id)
  AND (
    (r.role_code = 'admin'         AND m.id IN (86, 87, 88, 89, 90, 91, 92))
        OR (r.role_code = 'dean'          AND m.id IN (86, 87, 88, 89, 92))
        OR (r.role_code = 'secretary'     AND m.id IN (86, 87, 88, 89, 92))
        OR (r.role_code = 'counselor'     AND m.id IN (86, 88))
        OR (r.role_code = 'student_admin' AND m.id IN (86, 87, 88, 89, 90, 91))
        OR (r.role_code = 'student'       AND m.id IN (86, 90, 91))
        OR (r.role_code = 'club_leader'   AND m.id IN (86, 87, 88, 89, 90, 91))
    );



-- =============================================================================
-- 增量：lesson36-index-fix.sql
-- =============================================================================
-- 第 36 课：索引与冗余索引整改（性能审查 P1-5 / P1-9 的落地）
-- ============================================================
-- 为什么需要：性能审查发现 6 个"每次请求都会走"的查询列没有索引（数据量上百就会全表扫描/filesort），
--            另有 5 个索引是冗余或完全用不到的（纯写放大）。
--
-- 【知识点：MySQL 8 没有 CREATE INDEX IF NOT EXISTS】
--   ADD COLUMN / ADD KEY 重复执行都会报 1060/1061。想让 DDL 脚本可重放，标准做法是：
--   先查 information_schema.statistics 判断索引在不在，再用 PREPARE/EXECUTE 拼动态 SQL。
--   这里把这套逻辑封成一个临时存储过程，脚本末尾再 DROP 掉（不留在库里）。
--   ⚠️ DELIMITER 是 mysql **客户端**指令（不是 SQL），所以本脚本必须用 mysql CLI 执行：
--      mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < lesson36-index-fix.sql
-- ============================================================

DROP PROCEDURE IF EXISTS add_key_if_absent;
DROP PROCEDURE IF EXISTS drop_key_if_exists;

DELIMITER $$

CREATE PROCEDURE add_key_if_absent(IN tbl VARCHAR(64), IN idx VARCHAR(64), IN cols VARCHAR(255))
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND table_name = tbl AND index_name = idx) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD KEY `', idx, '` (', cols, ')');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
END IF;
END$$

CREATE PROCEDURE drop_key_if_exists(IN tbl VARCHAR(64), IN idx VARCHAR(64))
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND table_name = tbl AND index_name = idx) > 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` DROP KEY `', idx, '`');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
END IF;
END$$

DELIMITER ;

-- ---------------------------------------------------------------------------
-- ① 补索引：都落在"每次请求都会执行"的路径上
-- ---------------------------------------------------------------------------
-- 辅导员"本班"数据范围的来源：EduClassMapper.findClassIdsByCounselorId
--   WHERE counselor_id = ? AND deleted = 0 —— 每个辅导员的每个列表请求都要跑一次
CALL add_key_if_absent('edu_class', 'idx_counselor', 'counselor_id');

-- 综测结果分页排名：ORDER BY total_score DESC（AssessResultMapper.findByQuery）
--   没有覆盖索引就每次 filesort；(scheme_id, total_score) 复合索引可同时服务过滤与排序
CALL add_key_if_absent('assess_result', 'idx_scheme_score', 'scheme_id, total_score');

-- 活动列表：ORDER BY start_time DESC（ActActivityMapper.findByQuery / findBySignupStudent）
--   现有 idx_status_start(status, start_time) 的最左列是 status，不传 status 时用不上
CALL add_key_if_absent('act_activity', 'idx_start_time', 'start_time');

-- 用户列表按身份/状态过滤（SysUserMapper），sys_user 会随学生数一起增长
CALL add_key_if_absent('sys_user', 'idx_user_type', 'user_type');
CALL add_key_if_absent('sys_user', 'idx_status', 'status');

-- 危机事件：按类型过滤（统计分组）+ 按发生时间倒序分页
CALL add_key_if_absent('crisis_incident', 'idx_incident_type', 'incident_type');
CALL add_key_if_absent('crisis_incident', 'idx_occur_time', 'occur_time');

-- 资助项目：现有 idx_year_type(academic_year, fund_type) 的最左列是 academic_year，
--   但所有查询只按 fund_type 过滤 → 那个索引对现有查询完全用不上，这里补一个以 fund_type 打头的
CALL add_key_if_absent('aid_fund_item', 'idx_fund_type', 'fund_type');

-- ---------------------------------------------------------------------------
-- ② 删冗余/无用索引（纯写放大，删除零风险）
-- ---------------------------------------------------------------------------
-- 最左前缀已被唯一键覆盖：uk_scheme_student(scheme_id, student_id) 已含 scheme_id
CALL drop_key_if_exists('assess_result', 'idx_scheme');
-- uk_scheme_indicator(scheme_id, indicator_id) 已含 scheme_id
CALL drop_key_if_exists('assess_scheme_indicator', 'idx_scheme');
-- uk_item_student(item_id, student_id) 已含 item_id
CALL drop_key_if_exists('award_result', 'idx_item');
-- sys_oper_log 的唯一读取查询只有 LIKE 过滤 + ORDER BY id DESC，这两个索引永远不会被用到
CALL drop_key_if_exists('sys_oper_log', 'idx_create_time');
CALL drop_key_if_exists('sys_oper_log', 'idx_user');

-- 上面 idx_year_type 已被 idx_fund_type 取代（academic_year 无任何查询过滤），一并删掉
CALL drop_key_if_exists('aid_fund_item', 'idx_year_type');

DROP PROCEDURE IF EXISTS add_key_if_absent;
DROP PROCEDURE IF EXISTS drop_key_if_exists;

-- ---------------------------------------------------------------------------
-- ③ 校验：应看到新增的 8 个索引，且冗余的 6 个已消失
-- ---------------------------------------------------------------------------
SELECT table_name, index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
FROM information_schema.statistics
WHERE table_schema = DATABASE()
  AND (
    (table_name = 'edu_class'        AND index_name = 'idx_counselor')
        OR (table_name = 'assess_result'    AND index_name IN ('idx_scheme_score', 'idx_scheme'))
        OR (table_name = 'act_activity'     AND index_name = 'idx_start_time')
        OR (table_name = 'sys_user'         AND index_name IN ('idx_user_type', 'idx_status'))
        OR (table_name = 'crisis_incident'  AND index_name IN ('idx_incident_type', 'idx_occur_time'))
        OR (table_name = 'aid_fund_item'    AND index_name IN ('idx_fund_type', 'idx_year_type'))
        OR (table_name = 'assess_scheme_indicator' AND index_name = 'idx_scheme')
        OR (table_name = 'award_result'     AND index_name = 'idx_item')
        OR (table_name = 'sys_oper_log'     AND index_name IN ('idx_create_time', 'idx_user'))
    )
GROUP BY table_name, index_name
ORDER BY table_name, index_name;


-- =============================================================================
-- 增量：lesson37-keyed.sql
-- =============================================================================
-- 第 37 课：重点建档（长期关注类模块）—— 2 张核心表 + 权限点（菜单 93~98，衔接组织 92）
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课曾因 GBK 通道把中文二次编码成乱码）：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < 本文件
-- ============================================================
-- 【设计总纲】一份重点档案的一生（与危机模块分工：crisis 管突发事件，keyed 管长期关注）：
--   建档（辅导员为本班学生建立关注档案，类别/等级/原因）
--     → 跟踪帮扶时间线（keyed_record：帮扶时间 + 内容 + 帮扶人 + 效果，append-only）
--     → 解除（在档 → 已解除，写解除原因；终态不可回退）
-- 关键设计：
--   ① 一行 = 一个完整关注周期：同学生同类别在档不允许重复建档；
--      解除后再出现同类问题 → 新建档案（跟踪记录不跨周期混合）；
--   ② 解除用 CAS（WHERE status=0）防并发双击（第 36 课口径延续）；
--   ③ 学生角色对模块完全不可见（隐私红线，同危机模块）。
-- ============================================================

-- ── 表 1：keyed_student 重点学生档案 ──────────────────────────
-- student_id/class_id/college_id 三列冗余（与危机事件同款）：
-- class_id/college_id 用于数据范围过滤，建档时从学生档案同源带出。
CREATE TABLE IF NOT EXISTS keyed_student (
                                             id             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
                                             student_id     BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
                                             class_id       BIGINT        DEFAULT NULL            COMMENT '班级ID（冗余：辅导员本班范围）',
                                             college_id     BIGINT        DEFAULT NULL            COMMENT '学院ID（冗余：书记/院长本院范围）',
                                             category       TINYINT       NOT NULL                COMMENT '关注类别：1心理关注 2学业困难 3经济困难 4行为异常 5家庭变故 6其他',
                                             level          TINYINT       NOT NULL                COMMENT '关注等级：1一般 2重点 3紧急',
                                             reason         VARCHAR(1000) NOT NULL                COMMENT '建档原因',
    status         TINYINT       NOT NULL DEFAULT 0      COMMENT '状态：0在档 1已解除',
    resolve_reason VARCHAR(500)  DEFAULT NULL            COMMENT '解除原因（解除时必填）',
    resolve_by     BIGINT        DEFAULT NULL            COMMENT '解除人用户ID（→sys_user.id）',
    resolve_time   DATETIME      DEFAULT NULL            COMMENT '解除时间',
    creator_id     BIGINT        NOT NULL                COMMENT '建档人用户ID（→sys_user.id）',
    deleted        TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_student (student_id),
    KEY idx_status (status),
    KEY idx_category (category),
    KEY idx_college (college_id),
    KEY idx_class (class_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='重点建档学生表';

-- ── 表 2：keyed_record 跟踪帮扶记录（时间线，append-only）─────
-- 与 crisis_action 同源：只有 insert + 查询，没有 update/delete。
CREATE TABLE IF NOT EXISTS keyed_record (
                                            id          BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
                                            keyed_id    BIGINT        NOT NULL                COMMENT '重点档案ID（→keyed_student.id）',
                                            record_time DATETIME      NOT NULL                COMMENT '帮扶时间',
                                            content     VARCHAR(1000) NOT NULL                COMMENT '帮扶内容',
    helper_id   BIGINT        NOT NULL                COMMENT '帮扶人用户ID（→sys_user.id）',
    effect      VARCHAR(500)  DEFAULT NULL            COMMENT '帮扶效果',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_keyed (keyed_id, record_time)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='重点学生跟踪帮扶记录表';


-- ============================================================
-- 权限点种子（显式 id 93~98，衔接组织 92）
-- 93 档案列表（页面入口） 94 建档 95 编辑 96 解除 97 跟踪记录 98 删除
-- 角色口径：管理员●、院长●全量、书记◐本院（无建档）、辅导员◐本班、学生不可见。
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (93, 0, '重点建档', 'C', '/keyed', 'keyed:case:list', 10),
    (94, 93, '建档', 'F', NULL, 'keyed:case:add', 1),
    (95, 93, '编辑', 'F', NULL, 'keyed:case:update', 2),
    (96, 93, '解除', 'F', NULL, 'keyed:case:resolve', 3),
    (97, 93, '跟踪记录', 'F', NULL, 'keyed:record:add', 4),
    (98, 93, '删除', 'F', NULL, 'keyed:case:delete', 5);

-- 自愈式授权（先删范围内不合规则的旧授权，再按规则重建——第 21~22 课定稿口径）
-- dean 本院（第 35 课口径：业务最高到院级，dean=书记同权）；secretary 本院列表/编辑/解除/跟踪（无建档/删除）；counselor 本班除删除外全操作；student 无权限。
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 93 AND 98
  AND NOT (
       (r.role_code = 'dean'       AND m.id BETWEEN 93 AND 98)
    OR (r.role_code = 'secretary'  AND m.id IN (93, 95, 96, 97))
    OR (r.role_code = 'counselor'  AND m.id IN (93, 94, 95, 96, 97))
    OR (r.role_code = 'admin'      AND m.id BETWEEN 93 AND 98)
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 93 AND 98
  AND (
    (r.role_code = 'dean'       AND m.id BETWEEN 93 AND 98)
        OR (r.role_code = 'secretary'  AND m.id IN (93, 95, 96, 97))
        OR (r.role_code = 'counselor'  AND m.id IN (93, 94, 95, 96, 97))
        OR (r.role_code = 'admin'      AND m.id BETWEEN 93 AND 98)
    );


-- =============================================================================
-- 增量：lesson38-enlist.sql
-- =============================================================================
-- 第 38 课：征兵入伍（学生申请型模块）—— 1 张核心表 + 权限点（菜单 99~103，衔接重点建档 98）
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课曾因 GBK 通道把中文二次编码成乱码）：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < 本文件
-- ============================================================
-- 【设计总纲】一条应征记录的一生（学生申请 → 教师审核的完整闭环）：
--   学生登记（本人，一人一年一条；驳回后可重新登记 = 新记录）
--     → 辅导员初审（本班；0→1）
--     → 书记/院长终审（本院；1→2，站内通知学生）
--     → 标记入伍（2→3，站内通知学生）
--   驳回旁路：0/1 → 9（写明原因 + 通知学生；驳回为终态）
-- 关键设计：
--   ① 分支状态机（主干线性 + 驳回旁路）用转移表表达（与 LeaveStatus 同族）；
--   ② 状态流转全 CAS（WHERE status=期望状态，第 36 课口径）；
--   ③ 三列冗余同源（classId/collegeId 从学生档案带出）。
-- ============================================================

CREATE TABLE IF NOT EXISTS enlist_record (
                                             id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                             student_id      BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
                                             class_id        BIGINT       DEFAULT NULL            COMMENT '班级ID（冗余：辅导员本班范围）',
                                             college_id      BIGINT       DEFAULT NULL            COMMENT '学院ID（冗余：书记/院长本院范围）',
                                             apply_year      VARCHAR(4)   NOT NULL                COMMENT '应征年份（yyyy，一人一年一条在途）',
    branch          TINYINT      NOT NULL                COMMENT '军种意向：1陆军 2海军 3空军 4火箭军 5武警 6其他',
    contact_phone   VARCHAR(20)  DEFAULT NULL            COMMENT '联系电话',
    remark          VARCHAR(500) DEFAULT NULL            COMMENT '备注',
    status          TINYINT      NOT NULL DEFAULT 0      COMMENT '状态机：0已登记 1初审通过 2终审通过 3已入伍 9已驳回',
    confirm_by      BIGINT       DEFAULT NULL            COMMENT '初审人用户ID（→sys_user.id）',
    confirm_time    DATETIME     DEFAULT NULL            COMMENT '初审时间',
    confirm_opinion VARCHAR(500) DEFAULT NULL            COMMENT '初审意见',
    audit_by        BIGINT       DEFAULT NULL            COMMENT '终审人用户ID（→sys_user.id）',
    audit_time      DATETIME     DEFAULT NULL            COMMENT '终审时间',
    audit_opinion   VARCHAR(500) DEFAULT NULL            COMMENT '终审意见',
    reject_by       BIGINT       DEFAULT NULL            COMMENT '驳回人用户ID（→sys_user.id）',
    reject_time     DATETIME     DEFAULT NULL            COMMENT '驳回时间',
    reject_reason   VARCHAR(500) DEFAULT NULL            COMMENT '驳回原因（驳回时必填）',
    enlist_time     DATETIME     DEFAULT NULL            COMMENT '入伍时间',
    deleted         TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_student_year (student_id, apply_year),
    KEY idx_status (status),
    KEY idx_college (college_id),
    KEY idx_class (class_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='应征登记表';


-- ============================================================
-- 权限点种子（显式 id 99~103，衔接重点建档 98）
-- 99 我的应征（学生登记/查看入口） 100 应征管理（列表入口）
-- 101 初审 102 终审/驳回 103 标记入伍
-- 角色口径：学生=登记/查看本人；辅导员=本班列表+初审+驳回；
--           书记=本院列表+终审/驳回+标记入伍；dean 全量；admin 全量。
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (99, 0, '征兵入伍', 'C', '/enlist', 'enlist:apply', 11),
    (100, 0, '征兵管理', 'C', '/enlist-admin', 'enlist:record:list', 12),
    (101, 100, '初审', 'F', NULL, 'enlist:record:confirm', 1),
    (102, 100, '终审/驳回', 'F', NULL, 'enlist:record:audit', 2),
    (103, 100, '标记入伍', 'F', NULL, 'enlist:record:complete', 3);

-- 自愈式授权（先删范围内不合规则的旧授权，再按规则重建）
-- 注意：菜单 99 与 100 共用一个页面路由（/enlist，学生看"我的应征"、教师看管理视图），
-- 但权限点分开：学生只授 99；教师不授 99（教师的"我的应征"不存在——教师无档案不能登记）。
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 99 AND 103
  AND NOT (
       (r.role_code = 'dean'       AND m.id IN (100, 101, 102, 103))
    OR (r.role_code = 'secretary'  AND m.id IN (100, 102, 103))
    OR (r.role_code = 'counselor'  AND m.id IN (100, 101, 102))
    OR (r.role_code = 'student'    AND m.id = 99)
    OR (r.role_code = 'student_admin' AND m.id = 99)
    OR (r.role_code = 'admin'      AND m.id BETWEEN 99 AND 103)
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 99 AND 103
  AND (
    (r.role_code = 'dean'       AND m.id IN (100, 101, 102, 103))
        OR (r.role_code = 'secretary'  AND m.id IN (100, 102, 103))
        OR (r.role_code = 'counselor'  AND m.id IN (100, 101, 102))
        OR (r.role_code = 'student'    AND m.id = 99)
        OR (r.role_code = 'student_admin' AND m.id = 99)
        OR (r.role_code = 'admin'      AND m.id BETWEEN 99 AND 103)
    );


-- =============================================================================
-- 增量：lesson39-media.sql
-- =============================================================================
-- 第 39 课：媒体信息（教师登记型模块）—— 1 张核心表 + 权限点（菜单 104~108，衔接应征 103）
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课曾因 GBK 通道把中文二次编码成乱码）：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < 本文件
-- ============================================================
-- 【设计总纲】教师为学生登记社交媒体账号信息，学生仅可查看本人记录。
--   教师登记（辅导员本班 / 书记本院）→ 教师编辑 / 删除（书记/院长）→ 学生查看本人
-- 关键设计：
--   ① 无状态机（标签型 status 自由切换，与应征分支状态机对比）；
--   ② 三列冗余同源（classId/collegeId 从学生档案带出）；
--   ③ 关联学生不可改（编辑时 studentId 锁定，与重点建档同款）。
-- ============================================================

CREATE TABLE IF NOT EXISTS media_info (
                                          id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                          student_id      BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
                                          class_id        BIGINT       DEFAULT NULL            COMMENT '班级ID（冗余：辅导员本班范围）',
                                          college_id      BIGINT       DEFAULT NULL            COMMENT '学院ID（冗余：书记/院长本院范围）',
                                          platform        TINYINT      NOT NULL                COMMENT '平台：1微信公众号 2抖音 3B站 4微博 5小红书 6其他',
                                          account_name    VARCHAR(100) NOT NULL                COMMENT '账号名称',
    account_url     VARCHAR(500) DEFAULT NULL            COMMENT '账号链接',
    content_type    TINYINT      DEFAULT NULL            COMMENT '内容类型：1知识分享 2生活记录 3校园宣传 4其他',
    follower_count  INT          DEFAULT NULL            COMMENT '粉丝数',
    status          TINYINT      NOT NULL DEFAULT 0      COMMENT '状态：0在运营 1已停更 2已注销',
    remark          VARCHAR(500) DEFAULT NULL            COMMENT '备注',
    creator_id      BIGINT       NOT NULL                COMMENT '登记人用户ID（→sys_user.id）',
    deleted         TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME     DEFAULT NULL            COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_student (student_id),
    KEY idx_status (status),
    KEY idx_college (college_id),
    KEY idx_class (class_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='媒体信息表';


-- ============================================================
-- 权限点种子（显式 id 104~108，衔接应征 103）
-- 104 媒体信息管理（教师列表入口） 105 我的媒体信息（学生入口）
-- 106 登记 107 编辑 108 删除
-- 角色口径：学生=查看本人；辅导员=本班列表+登记+编辑；
--           书记/院长=本院列表+登记+编辑+删除；admin 全量。
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (104, 0, '媒体信息管理', 'C', '/media-admin', 'media:info:list', 13),
    (105, 0, '我的媒体信息', 'C', '/media', 'media:info:my', 14),
    (106, 104, '登记', 'F', NULL, 'media:info:add', 1),
    (107, 104, '编辑', 'F', NULL, 'media:info:edit', 2),
    (108, 104, '删除', 'F', NULL, 'media:info:delete', 3);

-- 自愈式授权
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 104 AND 108
  AND NOT (
       (r.role_code = 'dean'       AND m.id IN (104, 106, 107, 108))
    OR (r.role_code = 'secretary'  AND m.id IN (104, 106, 107, 108))
    OR (r.role_code = 'counselor'  AND m.id IN (104, 106, 107))
    OR (r.role_code = 'student'    AND m.id = 105)
    OR (r.role_code = 'student_admin' AND m.id = 105)
    OR (r.role_code = 'admin'      AND m.id BETWEEN 104 AND 108)
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 104 AND 108
  AND (
    (r.role_code = 'dean'       AND m.id IN (104, 106, 107, 108))
        OR (r.role_code = 'secretary'  AND m.id IN (104, 106, 107, 108))
        OR (r.role_code = 'counselor'  AND m.id IN (104, 106, 107))
        OR (r.role_code = 'student'    AND m.id = 105)
        OR (r.role_code = 'student_admin' AND m.id = 105)
        OR (r.role_code = 'admin'      AND m.id BETWEEN 104 AND 108)
    );


-- =============================================================================
-- 增量：lesson40-employment.sql
-- =============================================================================
-- 第 40 课：就业升学（学生填报型模块）—— 1 张核心表 + 权限点（菜单 109~111，衔接媒体 108）
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课曾因 GBK 通道把中文二次编码成乱码）：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < 本文件
-- ============================================================
-- 【设计总纲】学生填报毕业去向 → 辅导员确认/驳回 → 书记/院长查看统计。
--   学生填报（本人，一人一年一条；驳回后可重新填报 = 新记录）
--     → 辅导员确认（本班；0→1）或驳回（0→2）
--   统计：按去向类型汇总已确认记录，含占比。
-- 关键设计：
--   ① 简单状态机（0→1/2，无分支旁路）；
--   ② 三列冗余同源；
--   ③ 统计接口（学院就业率分析基础）。
-- ============================================================

CREATE TABLE IF NOT EXISTS employment_info (
                                               id               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
                                               student_id       BIGINT        NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
                                               class_id         BIGINT        DEFAULT NULL            COMMENT '班级ID（冗余）',
                                               college_id       BIGINT        DEFAULT NULL            COMMENT '学院ID（冗余）',
                                               graduate_year    VARCHAR(4)    NOT NULL                COMMENT '毕业年份（yyyy，一人一年一条）',
    destination_type TINYINT       NOT NULL                COMMENT '去向类型：1就业 2升学 3考公 4创业 5待就业 6其他',
    company_name     VARCHAR(200)  DEFAULT NULL            COMMENT '单位名称',
    position         VARCHAR(100)  DEFAULT NULL            COMMENT '职位',
    school_name      VARCHAR(200)  DEFAULT NULL            COMMENT '录取院校',
    major            VARCHAR(100)  DEFAULT NULL            COMMENT '录取专业',
    salary           DECIMAL(10,2) DEFAULT NULL            COMMENT '薪资（元/月）',
    status           TINYINT       NOT NULL DEFAULT 0      COMMENT '状态机：0待确认 1已确认 2已驳回',
    confirm_by       BIGINT        DEFAULT NULL            COMMENT '确认人用户ID',
    confirm_time     DATETIME      DEFAULT NULL            COMMENT '确认时间',
    reject_reason    VARCHAR(500)  DEFAULT NULL            COMMENT '驳回原因',
    remark           VARCHAR(500)  DEFAULT NULL            COMMENT '备注',
    deleted          TINYINT       NOT NULL DEFAULT 0      COMMENT '逻辑删除：0正常 1已删除',
    create_time      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time      DATETIME      DEFAULT NULL            COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_student_year (student_id, graduate_year),
    KEY idx_status (status),
    KEY idx_college (college_id),
    KEY idx_class (class_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='就业升学信息表';


-- ============================================================
-- 权限点种子（显式 id 109~111，衔接媒体 108）
-- 109 就业升学填报（学生入口） 110 就业升学管理（教师列表入口） 111 确认
-- 角色口径：学生=填报/查看本人；辅导员=本班列表+确认；
--           书记/院长=本院列表+统计；admin 全量。
-- ============================================================
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (109, 0, '就业升学填报', 'C', '/employment', 'employment:fill', 15),
    (110, 0, '就业升学管理', 'C', '/employment-admin', 'employment:list', 16),
    (111, 110, '确认', 'F', NULL, 'employment:confirm', 1);

-- 自愈式授权
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
JOIN sys_menu m ON m.id = rm.menu_id
WHERE m.id BETWEEN 109 AND 111
  AND NOT (
       (r.role_code = 'dean'       AND m.id = 110)
    OR (r.role_code = 'secretary'  AND m.id = 110)
    OR (r.role_code = 'counselor'  AND m.id IN (110, 111))
    OR (r.role_code = 'student'    AND m.id = 109)
    OR (r.role_code = 'student_admin' AND m.id = 109)
    OR (r.role_code = 'admin'      AND m.id BETWEEN 109 AND 111)
  );

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 109 AND 111
  AND (
    (r.role_code = 'dean'       AND m.id = 110)
        OR (r.role_code = 'secretary'  AND m.id = 110)
        OR (r.role_code = 'counselor'  AND m.id IN (110, 111))
        OR (r.role_code = 'student'    AND m.id = 109)
        OR (r.role_code = 'student_admin' AND m.id = 109)
        OR (r.role_code = 'admin'      AND m.id BETWEEN 109 AND 111)
    );


-- =============================================================================
-- 增量：lesson43-college-scope.sql
-- =============================================================================
-- ============================================================
-- 第 43 课：院级收口 · 数据层（"全校级"四张表补学院归属）
-- 背景：业务权限第 29/36 课已收口到院级（dean=secretary=最高），但这四张表**没有学院字段**，
--       实质还是"全校级功能"：奖项全校共享、活动全校共享、综测方案全校共享、资助项目全校共享。
--       本课把它们的**数据范围**也收到院级：加 college_id + 回填 + 索引；
--       Service 层（同课代码改动）按"发布人学院"写入、查询按 applyScope 过滤本院。
-- 幂等：MySQL 8 的 ADD COLUMN 没有 IF NOT EXISTS → 临时存储过程查 information_schema 后动态执行
--       （同 lesson36 索引段的做法）。DELIMITER 是 mysql 客户端指令 → 必须 CLI 执行。
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课乱码教训）。
-- ============================================================

DROP PROCEDURE IF EXISTS add_col_if_absent;
DELIMITER $$
CREATE PROCEDURE add_col_if_absent(IN tbl VARCHAR(64), IN col VARCHAR(64), IN def TEXT)
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = col) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD COLUMN `', col, '` ', def);
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
END IF;
END$$
DELIMITER ;

-- ① 奖项：全校发布 → 本院发布（存量都是计算机学院演示场景，回填 1）
CALL add_col_if_absent('award_item', 'college_id',
    'BIGINT NOT NULL DEFAULT 1 COMMENT ''主办学院（第 43 课：奖项院级化，发布人学院，dean/书记恒本院）''');

-- ② 活动：全校池 → 本院池（按发布者回填学院；发布者查不到学院的（admin 等）落 1）
CALL add_col_if_absent('act_activity', 'college_id',
    'BIGINT NOT NULL DEFAULT 1 COMMENT ''主办学院（第 43 课：活动院级化，取发布者学院；学生只见本院）''');

-- ③ 综测方案：全校模板 → 本院方案（指标树仍是全校"标准库"，方案本身归属学院）
CALL add_col_if_absent('assess_scheme', 'college_id',
    'BIGINT NOT NULL DEFAULT 1 COMMENT ''归属学院（第 43 课：综测方案院级化，维护/可见范围=本院）''');

-- ④ 资助项目：全校池 → 本院项目
CALL add_col_if_absent('aid_fund_item', 'college_id',
    'BIGINT NOT NULL DEFAULT 1 COMMENT ''主办学院（第 43 课：资助项目院级化，书记/院长恒本院）''');

-- 索引：四张表的范围过滤都按 college_id（列表页每请求必走）
DROP PROCEDURE IF EXISTS add_key_if_absent43;
DELIMITER $$
CREATE PROCEDURE add_key_if_absent43(IN tbl VARCHAR(64), IN idx VARCHAR(64), IN cols VARCHAR(255))
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND table_name = tbl AND index_name = idx) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD KEY `', idx, '` (', cols, ')');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
END IF;
END$$
DELIMITER ;
CALL add_key_if_absent43('award_item',     'idx_college', 'college_id');
CALL add_key_if_absent43('act_activity',   'idx_college', 'college_id');
CALL add_key_if_absent43('assess_scheme',  'idx_college', 'college_id');
CALL add_key_if_absent43('aid_fund_item',  'idx_college', 'college_id');
DROP PROCEDURE add_key_if_absent43;

DROP PROCEDURE IF EXISTS add_col_if_absent;


-- ③ 菜单名对齐第 44 课④口径：管理端侧栏改叫"社团学生会管理"
UPDATE sys_menu SET menu_name = '社团学生会管理' WHERE id = 86 AND menu_name = '社团与学生会';


-- =============================================================================
-- 增量：lesson45-notice.sql
-- =============================================================================
-- ============================================================
-- 第 44 课⑥：公告通知（sys_notice）——教师发布、全员可见的院内广播
-- 设计口径（与全项目一致）：
--   · 业务最高院级：书记/院长发本院公告（college_id=本院）；admin 可发"全校可见"（college_id=NULL，系统兜底）；
--   · 学生/辅导员只能看"已发布"且（本院 或 全校）的公告；
--   · 草稿(0)→已发布(1)→可撤回(0)；删除仅草稿/已撤回可删（已发布先撤回再删，状态 CAS）。
-- 幂等：IF NOT EXISTS + 显式主键 INSERT IGNORE + 授权 NOT EXISTS。
-- ⚠️ 执行必须带 --default-character-set=utf8mb4。
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_notice (
                                          id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                          title        VARCHAR(100) NOT NULL COMMENT '标题',
    content      VARCHAR(5000) NOT NULL COMMENT '正文（纯文本/简单换行）',
    notice_type  TINYINT      NOT NULL DEFAULT 1 COMMENT '类型：1公告 2通知 3紧急',
    status       TINYINT      NOT NULL DEFAULT 0 COMMENT '状态：0草稿/已撤回 1已发布',
    publisher_id BIGINT       NOT NULL COMMENT '发布人（sys_user.id）',
    college_id   BIGINT       DEFAULT NULL COMMENT '归属学院：教师=本院；NULL=admin发布的全校可见',
    publish_time DATETIME     DEFAULT NULL COMMENT '最近一次发布时间',
    deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删除',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_college (college_id),
    KEY idx_status (status)
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '公告通知';

-- 公告附件：文件本体走 /file/upload（本地 uploads 或 OSS），这里只存展示与下载元数据
CREATE TABLE IF NOT EXISTS sys_notice_attachment (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    notice_id   BIGINT       NOT NULL COMMENT '公告 ID（sys_notice.id）',
    file_name   VARCHAR(200) NOT NULL COMMENT '原始文件名（仅展示与下载名）',
    file_url    VARCHAR(500) NOT NULL COMMENT '访问地址（/file/view/... 或 OSS 公网地址）',
    file_size   BIGINT       NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
    sort_no     INT          NOT NULL DEFAULT 0 COMMENT '展示顺序',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_notice (notice_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT '公告附件';

-- 菜单：113 公告通知（全员可见的浏览页）+ 114 公告管理（发布/编辑/撤回/删除按钮权限）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort)
VALUES (113, 0, '公告通知', 'C', '/notice', 'notice:list', 17),
       (114, 113, '公告管理', 'F', NULL, 'notice:manage', 1);

-- 授权（自愈式：先删非目标角色残留，再按 role_code 绑定）
DELETE rm FROM sys_role_menu rm
JOIN sys_menu m ON m.id = rm.menu_id
JOIN sys_role r ON r.id = rm.role_id
WHERE m.id IN (113, 114)
  AND r.role_code NOT IN ('admin', 'dean', 'secretary', 'counselor', 'student', 'student_admin', 'club_leader');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0
  AND (
    (m.id = 113 AND r.role_code IN ('admin','dean','secretary','counselor','student','student_admin','club_leader'))
        OR (m.id = 114 AND r.role_code IN ('admin','dean','secretary'))
    )
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);




-- =============================================================================
-- 增量：lesson48-media-publicity.sql
-- =============================================================================
-- ============================================================
-- 第 48 课：media 模块重构——"学生社交媒体账号登记" → "学院宣传统计"
-- ① 新表：media_platform（平台字典，动态维护，禁止枚举硬编码）+ media_article（宣传作品登记）
-- ② 旧表 media_info 直接 DROP（lesson39 的学生媒体业务下线，仅存种子/演示数据）
-- ③ 菜单改造：104 复用为"媒体宣传"（/media，media:article:list），105（学生"我的媒体信息"）删除，
--   106~108 perms 改为 media:article:add/edit/delete；新增 112~115 平台管理 F 权限点；
--   授权矩阵按"院级收口"重排（学生端不再有本模块入口）。
-- 级别用 VARCHAR 自由存储（国家级/省级/市级/校级…），需要动态化时再建字典。
-- 幂等：CREATE TABLE IF NOT EXISTS + INSERT IGNORE/NOT EXISTS；UPDATE/DELETE 天然幂等。
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课乱码教训）。
-- ============================================================

-- ① 平台字典表
CREATE TABLE IF NOT EXISTS media_platform (
                                              id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
                                              name         VARCHAR(50)  NOT NULL COMMENT '平台名称，如：外媒、学校网站、微信原创、抖音、视频号、云尚信息原创推文',
    sort_order   INT          NOT NULL DEFAULT 0 COMMENT '排序号，越小越靠前',
    status       TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用（停用不出现在登记下拉，历史作品不受影响）',
    deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1删除',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time  DATETIME     NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    uk_name_active VARCHAR(100) GENERATED ALWAYS AS (IF(deleted = 0, name, NULL)) VIRTUAL,
    UNIQUE KEY uk_name_active (uk_name_active)
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '媒体平台字典表（第 48 课，替代旧 MediaPlatform 枚举）';


-- ② 宣传作品表（college_id=登记人所属学院：宣传作品是院级资产，书记/院长/辅导员按本院过滤）
CREATE TABLE IF NOT EXISTS media_article (
                                             id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
                                             platform_id   BIGINT        NOT NULL COMMENT '平台 ID → media_platform.id',
                                             platform_name VARCHAR(50)   NOT NULL COMMENT '平台名称快照（冗余：平台改名不篡改历史统计口径）',
    college_id    BIGINT        NOT NULL COMMENT '归属学院（登记时取登记人学院；数据范围过滤列）',
    title         VARCHAR(200)  NOT NULL COMMENT '标题',
    level         VARCHAR(20)   DEFAULT NULL COMMENT '级别：国家级/省级/市级/校级等（字符串存储，暂不枚举）',
    publish_time  DATE          NOT NULL COMMENT '发布时间',
    url           VARCHAR(500)  DEFAULT NULL COMMENT '作品链接',
    author        VARCHAR(200)  DEFAULT NULL COMMENT '作者，多人逗号分隔',
    content       VARCHAR(500)  DEFAULT NULL COMMENT '内容简介',
    cover_image   VARCHAR(500)  DEFAULT NULL COMMENT '佐证图片地址（文件上传功能返回的 url）',
    read_count    INT           NOT NULL DEFAULT 0 COMMENT '阅读量',
    like_count    INT           NOT NULL DEFAULT 0 COMMENT '点赞数',
    watch_count   INT           NOT NULL DEFAULT 0 COMMENT '在看数',
    comment_count INT           NOT NULL DEFAULT 0 COMMENT '评论数',
    score         DECIMAL(5,2)  NOT NULL DEFAULT 0 COMMENT '考核分值',
    remark        VARCHAR(500)  DEFAULT NULL COMMENT '备注',
    creator_id    BIGINT        NOT NULL COMMENT '登记人（sys_user.id）',
    deleted       TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除：0正常 1已删除',
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time   DATETIME      NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_platform (platform_id),
    KEY idx_college (college_id),
    KEY idx_level (level),
    KEY idx_publish_time (publish_time)
    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '学院宣传作品登记表（第 48 课）';

-- ③ 旧表下线
DROP TABLE IF EXISTS media_info;

-- ④ 菜单与权限点改造
UPDATE sys_menu SET menu_name = '媒体宣传', path = '/media', perms = 'media:article:list', sort = 13
WHERE id = 104;
UPDATE sys_menu SET menu_name = '登记作品', perms = 'media:article:add'   WHERE id = 106;
UPDATE sys_menu SET menu_name = '编辑作品', perms = 'media:article:edit'  WHERE id = 107;
UPDATE sys_menu SET menu_name = '删除作品', perms = 'media:article:delete' WHERE id = 108;
-- 学生"我的媒体信息"入口下线
DELETE FROM sys_role_menu WHERE menu_id = 105;
DELETE FROM sys_menu WHERE id = 105;
-- 平台管理权限点（挂在 104 媒体宣传下）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
(112, 104, '平台查看', 'F', NULL, 'media:platform:list',  4),
(116, 104, '平台新增', 'F', NULL, 'media:platform:add',   5),
(117, 104, '平台编辑', 'F', NULL, 'media:platform:edit',  6),
(115, 104, '平台删除', 'F', NULL, 'media:platform:delete', 7);

-- ⑤ 授权重排：先清 104~108 旧授权，再按新矩阵绑定（admin 全量兜底）
DELETE FROM sys_role_menu WHERE menu_id IN (104, 106, 107, 108, 112, 115, 116, 117);
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r
                           JOIN sys_menu m ON m.id IN (104, 106, 107, 108, 112, 115, 116, 117)
WHERE r.deleted = 0 AND (
    r.role_code = 'admin'
        -- 书记/院长：作品全权限 + 平台管理
        OR (r.role_code IN ('secretary', 'dean') AND m.perms LIKE 'media:%')
        -- 辅导员：看/登记作品 + 平台下拉（只读平台字典入口用 article:list 页内 tab，platform:list 单独授）
        OR (r.role_code = 'counselor' AND m.perms IN ('media:article:list', 'media:article:add', 'media:platform:list'))
    )
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);



-- =============================================================================
-- 增量：lesson49-party-steps.sql
-- =============================================================================
-- ============================================================


-- 第 49 课：党团发展流程改造——五大阶段拆为 39 个材料步骤，材料图片审核制


-- 业务规则（与用户确认版）：


--   ① 阶段=PartyStage 1~5 五组流程，6=正式党员终态（存量 stage 4→5、5→6 迁移）；


--   ② 步骤字典 party_dev_step：required=0 可选（预备期/延长预备期/继续教育考察）；




--   ③ 材料 party_dev_material：一步多图（≤9），audit_status 0待审 1通过 2打回；


--      图片文件本身走第 44 课 /file/upload（local/OSS 双模式），这里只存 url；


--   ④ 推进闸：当前阶段"全部必答步骤各有 ≥1 张已审核通过(audit=1)材料"才允许进入下一阶段


--      （学生点"提交审核"置 stage_status=1，教师逐条审核，通过后由书记/院长推进）。


-- 幂等：CREATE IF NOT EXISTS + 显式 id INSERT IGNORE + 授权 NOT EXISTS + 迁移 UPDATE 条件天然幂等。


-- ⚠️ 必须带 --default-character-set=utf8mb4。


-- ============================================================





-- ---------- ① 步骤字典 ----------


CREATE TABLE IF NOT EXISTS party_dev_step (


                                              id          INT          NOT NULL COMMENT '显式 id：101 起按阶段分段',


                                              stage       TINYINT      NOT NULL COMMENT '所属大阶段：1~5（PartyStage 码）',


                                              step_name   VARCHAR(50)  NOT NULL COMMENT '步骤名称',


    sort_order  INT          NOT NULL DEFAULT 0 COMMENT '阶段内排序',


    required    TINYINT      NOT NULL DEFAULT 1 COMMENT '1 必答（进门闸计入） 0 可选（记录性）',


    

    time_hint   VARCHAR(100) DEFAULT NULL COMMENT '时限提示文案（仅提醒，不做硬校验）',


    deleted     TINYINT      NOT NULL DEFAULT 0,


    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,


    PRIMARY KEY (id),


    KEY idx_stage (stage, sort_order)


    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '入党发展步骤字典（第 49 课）';










-- ---------- ② 材料表 ----------


CREATE TABLE IF NOT EXISTS party_dev_material (


                                                  id           BIGINT       NOT NULL AUTO_INCREMENT,


                                                  profile_id   BIGINT       NOT NULL COMMENT '党团档案 ID（party_profile.id，入党类档案）',


                                                  step_id      INT          NOT NULL COMMENT '步骤 ID → party_dev_step.id',


                                                  step_name    VARCHAR(50)  NOT NULL COMMENT '步骤名快照（字典改名不篡改历史材料）',


    title        VARCHAR(100) DEFAULT NULL COMMENT '材料标题（可空默认取步骤名）',


    image_url    VARCHAR(500) NOT NULL COMMENT '图片地址（/file/upload 返回的 url，支持一步多图）',


    audit_status TINYINT      NOT NULL DEFAULT 0 COMMENT '0待审核 1已通过 2已打回（打回后学生可改）',


    audit_by     BIGINT       DEFAULT NULL COMMENT '审核人',


    audit_time   DATETIME     DEFAULT NULL COMMENT '最近审核时间',


    audit_opinion VARCHAR(200) DEFAULT NULL COMMENT '审核意见/打回原因',


    uploader_id  BIGINT       NOT NULL COMMENT '上传人（学生本人或教师代传）',


    deleted      TINYINT      NOT NULL DEFAULT 0,


    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,


    PRIMARY KEY (id),


    KEY idx_profile_step (profile_id, step_id),


    KEY idx_audit (audit_status)


    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '入党发展材料（图片登记，第 49 课）';





CREATE TABLE IF NOT EXISTS ddl_migration_done (


                                                  name      VARCHAR(64) NOT NULL COMMENT '迁移标识',


    done_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '执行时间',


    PRIMARY KEY (name)


    ) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '一次性迁移执行标记（第 49 课引入）';





-- ---------- ④ 菜单与权限点 ----------


-- 56 党团管理 → 党员管理（教师页只出入党流程档案）


UPDATE sys_menu SET menu_name = '党员管理' WHERE id = 56;


-- 新菜单：118 团员管理（教师）、119 我的入党、120 我的团员（学生）


INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES




(119, 0, '我的入党',   'C', '/my-party',  'party:my:develop',    6),




(121, 56, '材料上传', 'F', NULL, 'party:material:add',    10),


(122, 56, '材料编辑', 'F', NULL, 'party:material:edit',   11),


(123, 56, '材料删除', 'F', NULL, 'party:material:delete', 12),


(124, 56, '材料审核', 'F', NULL, 'party:material:audit',  13),


(125, 119, '提交阶段审核', 'F', NULL, 'party:process:apply', 1),


(126, 119, '递交入党申请书', 'F', NULL, 'party:apply:submit', 2);





-- 授权矩阵：教师（管理+审核）、学生（本人材料+提交+申请入党）


-- 【整改 M-30】原为无条件 DELETE：重放会清掉此后新建角色的授权且不恢复。
-- 改为「只删本授权矩阵内角色的行」，其他角色的授权一律保留（对齐 lesson20 的自愈式写法）。
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
WHERE rm.menu_id BETWEEN 118 AND 126
  AND r.role_code IN ('admin', 'dean', 'secretary', 'counselor', 'student', 'student_admin');


INSERT INTO sys_role_menu (role_id, menu_id)


SELECT r.id, m.id FROM sys_role r


                           JOIN sys_menu m ON m.id BETWEEN 118 AND 126


WHERE r.deleted = 0 AND (


    r.role_code = 'admin'


        OR (r.role_code IN ('dean', 'secretary', 'counselor')


        AND m.id IN (118, 121, 122, 123, 124))                       -- 团员管理页 + 材料增删改审


        OR (r.role_code IN ('student', 'student_admin')


        AND m.id IN (119, 120, 121, 122, 123, 125, 126))             -- 我的入党/团员 + 本人材料 + 提交审核 + 申请入党


    )


  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);











-- ---------- ⑥b 唯一键改造（G 工包前置阻塞修复）：团员档案与入党流程档案并存 ----------


-- 旧 uk_student(student_id) 一学生一行，与"type=1 流程档案 + type=3 团员档案"双档案语义冲突；


-- 升级为按身份类型的复合唯一键（服务层查重随之按类型分口径）。


DROP PROCEDURE IF EXISTS fix49_profile_uk;


DELIMITER $$


CREATE PROCEDURE fix49_profile_uk()
BEGIN
    -- 【整改 F2/M-09】旧复合唯一键不含 deleted：软删档案后查询过滤 deleted=0 查不到，
    -- 但唯一键仍占位 → 重新申请必然撞键 400，列表里又看不到档案、无法定位 → 学生永久死锁。
    -- 改为「活跃行唯一」：生成列仅在 deleted=0 时有值，deleted=1 的行生成 NULL（NULL 不参与唯一约束）。
    IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
               AND table_name = 'party_profile' AND index_name = 'uk_student') THEN
        ALTER TABLE party_profile DROP INDEX uk_student;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
               AND table_name = 'party_profile' AND index_name = 'uk_student_type') THEN
        ALTER TABLE party_profile DROP INDEX uk_student_type;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
               AND table_name = 'party_profile' AND index_name = 'uk_user') THEN
        ALTER TABLE party_profile DROP INDEX uk_user;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema = DATABASE()
               AND table_name = 'party_profile' AND index_name = 'uk_user_type') THEN
        ALTER TABLE party_profile DROP INDEX uk_user_type;
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE()
        AND table_name = 'party_profile' AND column_name = 'uk_student_active') = 0 THEN
        ALTER TABLE party_profile
            ADD COLUMN uk_student_active VARCHAR(64) GENERATED ALWAYS AS
                (IF(deleted = 0 AND student_id IS NOT NULL, CONCAT(student_id, '-', profile_type), NULL)) VIRTUAL,
            ADD UNIQUE KEY uk_student_active (uk_student_active);
    END IF;
    IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE()
        AND table_name = 'party_profile' AND column_name = 'uk_user_active') = 0 THEN
        ALTER TABLE party_profile
            ADD COLUMN uk_user_active BIGINT GENERATED ALWAYS AS (IF(deleted = 0, user_id, NULL)) VIRTUAL,
            ADD UNIQUE KEY uk_user_active (uk_user_active);
    END IF;
END$$


DELIMITER ;


CALL fix49_profile_uk();


DROP PROCEDURE IF EXISTS fix49_profile_uk;








-- ---------- ⑥c 学生侧权限收紧（第 49 课）----------
-- 旧版学生借 menu56(party:profile:list) 复用教师列表接口显示"我的党团"；新语义学生一律走
-- /party/my/develop、/party/my/league（party:my:* 两点已授），列表口只留教师——堵住学生直访 /#/party。
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
WHERE rm.menu_id = 56 AND r.role_code IN ('student', 'student_admin');




-- 增量：lesson51-teacher-manage.sql（教师管理菜单与授权）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort)
VALUES (127, 1,   '教师管理', 'C', '/teacher', 'system:teacher:list',   10),
       (128, 127, '教师新增', 'F', NULL,       'system:teacher:add',     1),
       (129, 127, '教师编辑', 'F', NULL,       'system:teacher:update',  2),
       (130, 127, '教师删除', 'F', NULL,       'system:teacher:delete',  3),
       (131, 127, '教师导入', 'F', NULL,       'system:teacher:import',  4),
       (132, 127, '教师导出', 'F', NULL,       'system:teacher:export',  5);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0
  AND ((m.id IN (127,129) AND r.role_code IN ('admin','dean','secretary','counselor'))
    OR (m.id IN (128,130,131,132) AND r.role_code IN ('admin','dean','secretary')))
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);

-- 增量：lesson52-apartment.sql（空库终态不需要历史宿舍文本迁移）
CREATE TABLE IF NOT EXISTS apt_building (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    building_code VARCHAR(20) NOT NULL,
    building_name VARCHAR(50) NOT NULL,
    gender_limit TINYINT NOT NULL DEFAULT 0,
    floor_count INT NOT NULL DEFAULT 1,
    manager_name VARCHAR(50) DEFAULT NULL,
    manager_phone VARCHAR(20) DEFAULT NULL,
    status TINYINT NOT NULL DEFAULT 0,
    sort INT NOT NULL DEFAULT 0,
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    uk_building_code_active VARCHAR(100) GENERATED ALWAYS AS (IF(deleted = 0, building_code, NULL)) VIRTUAL,
    UNIQUE KEY uk_building_code_active (uk_building_code_active),
    KEY idx_apt_building_status (status, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生公寓楼栋';

CREATE TABLE IF NOT EXISTS apt_room (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    building_id BIGINT NOT NULL,
    room_no VARCHAR(20) NOT NULL,
    floor_no INT NOT NULL,
    capacity INT NOT NULL DEFAULT 4,
    room_type VARCHAR(30) NOT NULL DEFAULT '标准间',
    status TINYINT NOT NULL DEFAULT 0,
    remark VARCHAR(200) DEFAULT NULL,
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    uk_apt_room_active VARCHAR(100) GENERATED ALWAYS AS (IF(deleted = 0, CONCAT(building_id, ':', room_no), NULL)) VIRTUAL,
    UNIQUE KEY uk_apt_room_active (uk_apt_room_active),
    KEY idx_apt_room_floor (building_id, floor_no, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生公寓房间';

CREATE TABLE IF NOT EXISTS apt_bed (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    room_id BIGINT NOT NULL,
    bed_no VARCHAR(10) NOT NULL,
    student_id BIGINT DEFAULT NULL,
    status TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_apt_bed (room_id, bed_no),
    UNIQUE KEY uk_apt_bed_student (student_id),
    KEY idx_apt_bed_room (room_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生公寓床位';

INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort)
VALUES (133, 1, '公寓管理', 'C', '/apartment', 'apartment:list', 11),
       (134, 133, '公寓维护', 'F', NULL, 'apartment:manage', 1),
       (135, 133, '入住办理', 'F', NULL, 'apartment:assign', 2);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0
  AND ((m.id = 133 AND r.role_code IN ('admin','dean','secretary','counselor'))
    OR (m.id = 134 AND r.role_code IN ('admin','dean','secretary'))
    OR (m.id = 135 AND r.role_code IN ('admin','dean','secretary','counselor')))
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);

-- 增量：学生个人信息自助编辑与辅导员审核
CREATE TABLE IF NOT EXISTS stu_profile_change (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    name VARCHAR(50) DEFAULT NULL,
    gender TINYINT DEFAULT NULL,
    birth_date DATE DEFAULT NULL,
    id_card VARCHAR(18) DEFAULT NULL,
    phone VARCHAR(20) DEFAULT NULL,
    email VARCHAR(100) DEFAULT NULL,
    native_place VARCHAR(100) DEFAULT NULL,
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
    status TINYINT NOT NULL DEFAULT 0,
    reviewer_id BIGINT DEFAULT NULL,
    review_remark VARCHAR(255) DEFAULT NULL,
    submit_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    review_time DATETIME DEFAULT NULL,
    KEY idx_profile_change_student (student_id, status),
    KEY idx_profile_change_status (status, submit_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生个人信息变更申请';

-- =============================================================================
-- 增量：lesson60-activity-pu-checkin.sql（活动 PU 档位 + 二维码签到/签退）
-- =============================================================================
DROP PROCEDURE IF EXISTS add_col_if_absent60;
DELIMITER $$
CREATE PROCEDURE add_col_if_absent60(IN tbl VARCHAR(64), IN col VARCHAR(64), IN def TEXT)
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = tbl AND column_name = col) = 0 THEN
        SET @ddl := CONCAT('ALTER TABLE `', tbl, '` ADD COLUMN `', col, '` ', def);
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
END IF;
END$$
DELIMITER ;

CALL add_col_if_absent60('act_activity', 'org_unit_id',
    'BIGINT DEFAULT NULL COMMENT ''主办组织（→org_unit.id；NULL=学院/校级活动）''');
CALL add_col_if_absent60('act_activity', 'pu_score',
    'DECIMAL(4,1) NOT NULL DEFAULT 0 COMMENT ''兜底 PU 单值（未启用角色档位时使用；0=不计分）''');
CALL add_col_if_absent60('act_activity', 'need_checkout',
    'TINYINT NOT NULL DEFAULT 0 COMMENT ''是否需要签退：0否 1是（开签退的活动签退成功才计分）''');
CALL add_col_if_absent60('act_activity', 'checkin_advance_minutes',
    'INT NOT NULL DEFAULT 30 COMMENT ''可提前签到分钟（相对 start_time）''');
CALL add_col_if_absent60('act_activity', 'checkin_delay_minutes',
    'INT NOT NULL DEFAULT 30 COMMENT ''可延后签到分钟（相对 end_time）''');
CALL add_col_if_absent60('act_activity', 'checkout_advance_minutes',
    'INT NOT NULL DEFAULT 0 COMMENT ''可提前签退分钟（相对 end_time）''');
CALL add_col_if_absent60('act_activity', 'checkout_delay_minutes',
    'INT NOT NULL DEFAULT 30 COMMENT ''可延后签退分钟（相对 end_time）''');

CALL add_col_if_absent60('act_signup', 'pu_role_id',
    'BIGINT DEFAULT NULL COMMENT ''报名时选择的 PU 角色档位（→act_pu_role.id）''');
CALL add_col_if_absent60('act_signup', 'checkin_time',
    'DATETIME DEFAULT NULL COMMENT ''签到时间''');
CALL add_col_if_absent60('act_signup', 'checkin_type',
    'TINYINT DEFAULT NULL COMMENT ''签到方式：1扫码 2教师补签''');
CALL add_col_if_absent60('act_signup', 'checkout_time',
    'DATETIME DEFAULT NULL COMMENT ''签退时间''');
CALL add_col_if_absent60('act_signup', 'checkout_type',
    'TINYINT DEFAULT NULL COMMENT ''签退方式：1扫码 2教师补签''');
CALL add_col_if_absent60('act_signup', 'pu_score',
    'DECIMAL(4,1) DEFAULT NULL COMMENT ''计分快照（按所选档位定格；NULL=未计分）''');

DROP PROCEDURE IF EXISTS add_col_if_absent60;

CREATE TABLE IF NOT EXISTS act_pu_role (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id BIGINT       DEFAULT NULL            COMMENT '归属活动：NULL=全局模板；非空=该活动自定义身份',
    role_code   VARCHAR(30)  NOT NULL                COMMENT '角色编码，如 audience/player/organizer',
    role_name   VARCHAR(30)  NOT NULL                COMMENT '角色名称：观众/参赛者/组织者',
    default_pu  DECIMAL(4,1) NOT NULL DEFAULT 0      COMMENT '默认 PU（活动未覆盖时用它）',
    sort        INT          NOT NULL DEFAULT 0      COMMENT '显示排序',
    status      TINYINT      NOT NULL DEFAULT 0      COMMENT '0启用 1停用',
    remark      VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code),
    KEY idx_pu_role_activity (activity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动 PU 角色档位（全局模板 + 活动专属身份）';

INSERT IGNORE INTO act_pu_role (role_code, role_name, default_pu, sort, status, remark) VALUES
    ('audience',    '观众',   0.5, 1, 0, '到场观赛/旁听'),
    ('player',      '参赛者', 1.0, 2, 0, '上场参赛/登台演出'),
    ('volunteer',   '志愿者', 1.0, 3, 0, '现场服务与保障'),
    ('organizer',   '组织者', 2.0, 4, 0, '策划与执行（含社团干事）');

CREATE TABLE IF NOT EXISTS act_activity_pu_role (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id BIGINT       NOT NULL                COMMENT '活动 ID（→act_activity.id）',
    pu_role_id  BIGINT       NOT NULL                COMMENT '档位 ID（→act_pu_role.id）',
    pu_score    DECIMAL(4,1) DEFAULT NULL            COMMENT '本活动该档位分值（NULL=取档位默认值）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_activity_role (activity_id, pu_role_id),
    KEY idx_activity (activity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动开放的 PU 角色档位';

CREATE TABLE IF NOT EXISTS act_pu_ledger (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    student_id   BIGINT       NOT NULL                COMMENT '学生档案ID（→stu_student.id）',
    source_type  TINYINT      NOT NULL                COMMENT '来源：1活动 2组织任职 3其他',
    source_id    BIGINT       DEFAULT NULL            COMMENT '来源业务ID（活动ID / org_member.id…）',
    pu_role_id   BIGINT       DEFAULT NULL            COMMENT '活动来源时的角色档位（→act_pu_role.id）',
    pu_score     DECIMAL(4,1) NOT NULL                COMMENT '分值，可正可负（负=冲正）',
    status       TINYINT      NOT NULL DEFAULT 0      COMMENT '发放状态：0待发放 1已到账 2已撤销',
    occur_date   DATE         NOT NULL                COMMENT '发生日期（学年窗口按它过滤）',
    academic_year VARCHAR(20) NOT NULL                COMMENT '学年，如 2026-2027（入库定格）',
    reverse_of   BIGINT       DEFAULT NULL            COMMENT '冲正指向的原流水ID',
    issue_by     BIGINT       DEFAULT NULL            COMMENT '确认发放人（组织管理员/教师兜底）',
    issue_time   DATETIME     DEFAULT NULL            COMMENT '发放时间',
    issue_remark VARCHAR(255) DEFAULT NULL            COMMENT '发放备注',
    remark       VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_source (source_type, source_id, student_id),
    KEY idx_student_year (student_id, academic_year, status),
    KEY idx_source_status (source_type, source_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='PU 流水（待发放→已到账；撤销用负值冲正）';

CREATE TABLE IF NOT EXISTS act_checkin_token (
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    activity_id BIGINT      NOT NULL                COMMENT '活动 ID',
    token       VARCHAR(64) NOT NULL                COMMENT '随机 token（二维码内容，非鉴权凭证）',
    purpose     TINYINT     NOT NULL DEFAULT 1      COMMENT '用途：1签到 2签退',
    expire_time DATETIME    NOT NULL                COMMENT '过期时间',
    status      TINYINT     NOT NULL DEFAULT 1      COMMENT '1有效 2已失效（刷新/手动作废）',
    created_by  BIGINT      NOT NULL                COMMENT '生成人（sys_user.id）',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_token (token),
    KEY idx_activity_status (activity_id, purpose, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动签到/签退二维码 token';

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'club_leader' AND m.perms = 'activity:manage';

INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (136, 1, '活动PU档位', 'C', '/pu-role', 'activity:pu:role', 20);

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND m.perms = 'activity:pu:role';

-- ===== 收尾：admin 全量授权 + 完整性自检 =====
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.role_code = 'admin' AND r.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);

SELECT '表数量' AS 指标, COUNT(*) AS 值 FROM information_schema.tables WHERE table_schema = DATABASE()
UNION ALL SELECT '菜单总数', COUNT(*) FROM sys_menu
UNION ALL SELECT '菜单最大id', MAX(id) FROM sys_menu
UNION ALL SELECT '角色数', COUNT(*) FROM sys_role WHERE deleted = 0
UNION ALL SELECT 'admin账号数', COUNT(*) FROM sys_user WHERE username = 'admin' AND deleted = 0
UNION ALL SELECT 'admin已授菜单数', COUNT(*) FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id WHERE r.role_code = 'admin';

-- ===== 入党发展步骤字典补齐（第 49 课 38 步）=====
-- 旧版 init-fullTest 只建了 party_dev_step 表、漏了字典数据，导致：
-- 主流程五个阶段仍在（阶段来自 PartyStage 枚举），但每个阶段下没有步骤/材料清单。
-- 与 init-full.sql / 代码实体保持一致：不含 only_league 列（当前实体未落该字段）。
INSERT IGNORE INTO party_dev_step (id, stage, step_name, sort_order, required, time_hint) VALUES
(101, 1, '入党申请书', 1, 1, NULL),
(102, 1, '谈话', 2, 1, '递交入党申请书后一个月内完成谈话'),
(103, 1, '入党申请人公示', 3, 1, NULL),
(111, 2, '双推会（党员推荐+群众推优）', 2, 1, NULL),
(112, 2, '群众推优报告单', 3, 1, NULL),
(113, 2, '拟吸收入党积极分子公示', 4, 1, NULL),
(114, 2, '支委会研究确定入党积极分子', 5, 1, '支委会召开时间即确定积极分子时间'),
(115, 2, '积极分子备案报告', 6, 1, NULL),
(116, 2, '积极分子备案批复', 7, 1, NULL),
(117, 2, '指定培养联系人', 8, 1, NULL),
(118, 2, '入党积极分子的培养考察', 9, 1, '含参加基层党校培训等；培养考察满1年后方可确定发展对象'),
(120, 3, '发展对象座谈会', 1, 1, NULL),
(121, 3, '支委会讨论确定发展对象', 2, 1, NULL),
(122, 3, '发展对象备案', 3, 1, NULL),
(123, 3, '发展对象党委批复', 4, 1, '批复时间即确定发展对象时间'),
(124, 3, '确定入党介绍人', 5, 1, NULL),
(125, 3, '写自传', 6, 1, '确定发展对象之后、政审之前'),
(126, 3, '函调政审', 7, 1, NULL),
(127, 3, '发展对象公示', 8, 1, NULL),
(128, 3, '政审综合报告', 9, 1, NULL),
(129, 3, '集中培训', 10, 1, NULL),
(130, 4, '支委会审查', 1, 1, NULL),
(131, 4, '拟吸收预备党员的公示', 2, 1, NULL),
(132, 4, '公示结果报告单', 3, 1, NULL),
(133, 4, '预备预审请示', 4, 1, NULL),
(134, 4, '预备预审意见', 5, 1, NULL),
(135, 4, '写入党志愿书', 6, 1, NULL),
(136, 4, '吸收预备党员支部党员大会', 7, 1, NULL),
(137, 4, '宣誓', 8, 1, NULL),
(140, 5, '预备期', 1, 0, '预备期一年，期满方可申请转正'),
(141, 5, '延长预备期', 2, 0, '可选：发生延长情况时上传决议材料'),
(142, 5, '继续教育考察', 3, 0, '有继续考察安排时上传'),
(143, 5, '转正申请书', 4, 1, NULL),
(144, 5, '政审考察期内预备党员的情况', 5, 1, NULL),
(145, 5, '支委会提前讨论党员转正情况', 6, 1, NULL),
(146, 5, '转正公示', 7, 1, NULL),
(147, 5, '预备党员转正支部党员大会', 8, 1, NULL),
(148, 5, '党委审批', 9, 1, '批复日期即转正为正式党员日期');

-- ============================================================================
-- 第 67 课：评奖评优重建（终态）
-- 奖项院级 + 6 条资格线 + 两级审核（一审辅导员 / 二审权限点可配置）
-- 旧 award 结构若存在（award_item 无 min_pu）先删再建
-- 注意不能只看 academic_year：旧表在后续课中也补过该列，会误判为新表
-- ============================================================================
DELETE rm FROM sys_role_menu rm
    JOIN sys_menu m ON m.id = rm.menu_id
    WHERE m.perms LIKE 'award:%' OR m.path LIKE '/award%';
DELETE FROM sys_menu
    WHERE perms LIKE 'award:%' OR path LIKE '/award%' OR path LIKE '/my-award%';

DROP PROCEDURE IF EXISTS drop_old_award67;
DELIMITER $$
CREATE PROCEDURE drop_old_award67()
BEGIN
    DECLARE old_col INT DEFAULT 0;
    DECLARE has_tbl INT DEFAULT 0;
    SELECT COUNT(*) INTO has_tbl FROM information_schema.tables
        WHERE table_schema = DATABASE() AND table_name = 'award_item';
    IF has_tbl > 0 THEN
        SELECT COUNT(*) INTO old_col FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'award_item' AND column_name = 'min_pu';
        IF old_col = 0 THEN
            DROP TABLE IF EXISTS award_review;
            DROP TABLE IF EXISTS award_application;
            DROP TABLE IF EXISTS award_item;
        END IF;
    END IF;
END$$
DELIMITER ;
CALL drop_old_award67();
DROP PROCEDURE IF EXISTS drop_old_award67;

CREATE TABLE IF NOT EXISTS award_item (
    id                        BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    item_name                 VARCHAR(100) NOT NULL                COMMENT '奖项名称',
    item_type                 TINYINT      NOT NULL DEFAULT 1      COMMENT '1奖学金 2荣誉称号 3其他',
    academic_year             VARCHAR(20)  NOT NULL                COMMENT '所属学年',
    quota                     INT          NOT NULL DEFAULT 0      COMMENT '名额，0=不限',
    amount                    DECIMAL(10,2) DEFAULT NULL           COMMENT '金额',
    apply_start               DATETIME     NOT NULL                COMMENT '申报开始',
    apply_end                 DATETIME     NOT NULL                COMMENT '申报截止',
    min_pu                    DECIMAL(6,1) DEFAULT NULL             COMMENT '最低已到账 PU',
    require_activity_category TINYINT      DEFAULT NULL             COMMENT '活动类别要求',
    require_activity_count    INT          DEFAULT NULL             COMMENT '活动次数下限',
    require_org_role          TINYINT      DEFAULT NULL             COMMENT '组织职务上限码',
    require_assess_rank_type  TINYINT      DEFAULT NULL             COMMENT '1班排 2院排',
    require_assess_rank       INT          DEFAULT NULL             COMMENT '名次上限',
    require_difficulty_level  VARCHAR(10)  DEFAULT NULL             COMMENT '困难认定等级要求',
    require_no_discipline     TINYINT      NOT NULL DEFAULT 0      COMMENT '无未解除处分硬门槛',
    college_id                BIGINT       NOT NULL                COMMENT '主办学院',
    publisher_id              BIGINT       NOT NULL                COMMENT '发布人',
    status                    TINYINT      NOT NULL DEFAULT 0      COMMENT '0草稿 1申报中 2审核中 3已结束 9已取消',
    remark                    VARCHAR(255) DEFAULT NULL            COMMENT '备注',
    create_time               DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time               DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted                   TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除',
    PRIMARY KEY (id),
    KEY idx_year_status (academic_year, status),
    KEY idx_college (college_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优奖项（院级）';

CREATE TABLE IF NOT EXISTS award_application (
    id                           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    item_id                      BIGINT       NOT NULL                COMMENT '奖项 ID',
    student_id                   BIGINT       NOT NULL                COMMENT '学生档案 ID',
    apply_reason                 VARCHAR(1000) DEFAULT NULL            COMMENT '申请理由',
    pu_snapshot                  DECIMAL(6,1) NOT NULL DEFAULT 0      COMMENT 'PU 快照',
    activity_count_snapshot      INT          NOT NULL DEFAULT 0      COMMENT '活动次数快照',
    org_role_snapshot            TINYINT      DEFAULT NULL            COMMENT '组织职务快照',
    assess_class_rank_snapshot   INT          DEFAULT NULL            COMMENT '班排快照',
    assess_college_rank_snapshot INT          DEFAULT NULL            COMMENT '院排快照',
    difficulty_snapshot          VARCHAR(10)  DEFAULT NULL            COMMENT '困难认定快照',
    discipline_snapshot          TINYINT      NOT NULL DEFAULT 0      COMMENT '处分快照（0否1是）',
    status                       TINYINT      NOT NULL DEFAULT 0      COMMENT '0待一审 1待二审 2已通过 3一审驳回 4二审驳回',
    review_remark                VARCHAR(500) DEFAULT NULL            COMMENT '审核意见',
    apply_time                   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '报名时间',
    update_time                  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted                      TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除',
    PRIMARY KEY (id),
    UNIQUE KEY uk_item_student (item_id, student_id),
    KEY idx_item_status (item_id, status),
    KEY idx_student (student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优报名申请';

CREATE TABLE IF NOT EXISTS award_review (
    id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    application_id BIGINT       NOT NULL                COMMENT '报名申请 ID',
    level          TINYINT      NOT NULL                COMMENT '1一审 2二审',
    reviewer_id    BIGINT       NOT NULL                COMMENT '审核人',
    conclusion     TINYINT      NOT NULL                COMMENT '1通过 0驳回',
    opinion        VARCHAR(500) DEFAULT NULL            COMMENT '审核意见',
    review_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审核时间',
    PRIMARY KEY (id),
    KEY idx_application (application_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评奖评优审核留痕';

INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (137, 1, '评奖评优', 'C', '/award', 'award:item:list', 21),
    (138, 137, '奖项配置', 'F', NULL, 'award:item:manage', 1),
    (139, 137, '一级审核', 'F', NULL, 'award:review:level1', 2),
    (140, 137, '二级审核', 'F', NULL, 'award:review:level2', 3),
    (141, 1, '我的评奖', 'C', '/my-award', 'award:my:list', 22),
    (142, 141, '报名', 'F', NULL, 'award:apply:add', 1);

INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m ON m.perms = 'award:item:list'
WHERE r.role_code IN ('dean', 'secretary', 'counselor', 'admin');
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m ON m.perms = 'award:item:manage'
WHERE r.role_code IN ('dean', 'admin');
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m ON m.perms = 'award:review:level1'
WHERE r.role_code IN ('counselor', 'admin');
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m ON m.perms = 'award:review:level2'
WHERE r.role_code IN ('dean', 'admin');
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r JOIN sys_menu m ON m.perms IN ('award:my:list', 'award:apply:add')
WHERE r.role_code IN ('student', 'student_admin');
