-- 第 9 课：学生档案 stu_student（阶段 2 核心）+ 数据权限第一版所需的两处增列
-- 本课新知识点：① 学生档案通过 user_id 挂登录账号（一学生一账号，学号主权在 sys_user.user_no）；
--              ② 数据权限第一版：admin 全部 / 书记本院（sys_user.college_id）/ 辅导员本班（edu_class.counselor_id）/ 学生本人
CREATE TABLE IF NOT EXISTS stu_student (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id       BIGINT      NOT NULL                COMMENT '登录账号ID（→sys_user.id，一学生一账号）',
    name          VARCHAR(50) NOT NULL                COMMENT '姓名',
    gender        TINYINT     NOT NULL DEFAULT 0      COMMENT '性别：0未知 1男 2女',
    birth_date    DATE        DEFAULT NULL            COMMENT '出生日期',
    id_card       VARCHAR(18) DEFAULT NULL            COMMENT '身份证号（接口输出脱敏）',
    phone         VARCHAR(20) DEFAULT NULL            COMMENT '联系电话',
    native_place  VARCHAR(100) DEFAULT NULL           COMMENT '籍贯',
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

-- 数据权限第一版的两处增列（注意：MySQL 8 的 ALTER ADD COLUMN 没有 IF NOT EXISTS，本脚本只执行一次）
ALTER TABLE edu_class ADD COLUMN counselor_id BIGINT DEFAULT NULL COMMENT '辅导员ID（→sys_user.id，数据权限"本班"的来源）' AFTER major_id;
ALTER TABLE sys_user  ADD COLUMN college_id   BIGINT DEFAULT NULL COMMENT '所属学院ID（教师/管理岗归属，书记"本院"数据权限的来源）' AFTER user_no;

-- 权限点：学生管理（菜单 33 C + 34~36 F，显式 id 幂等；sort=9 排在班级(8)之后）
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort) VALUES
    (33, 1, '学生管理', 'C', '/system/student', 'system:student:list', 9),
    (34, 33, '学生新增', 'F', NULL, 'system:student:add', 1),
    (35, 33, '学生修改', 'F', NULL, 'system:student:update', 2),
    (36, 33, '学生删除', 'F', NULL, 'system:student:delete', 3);

-- 角色授权：按 role_code 关联（角色 id 可能因历史数据/回滚漂移，不能写死；教训见踩坑 7）
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0 AND m.id BETWEEN 33 AND 36
  AND (
       (r.role_code = 'admin'     AND m.id IN (33, 34, 35, 36))
    OR (r.role_code = 'secretary' AND m.id = 33)
    OR (r.role_code = 'counselor' AND m.id IN (33, 34, 35))
    OR (r.role_code = 'student'   AND m.id = 33)
  );
