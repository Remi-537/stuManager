-- ============================================================
-- 第 52 课：公寓管理（楼栋 → 房间 → 床位 → 入住学生）
-- ============================================================

CREATE TABLE IF NOT EXISTS apt_building (
    id            BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '楼栋 ID',
    building_code VARCHAR(20)  NOT NULL COMMENT '楼栋编码',
    building_name VARCHAR(50)  NOT NULL COMMENT '楼栋名称',
    gender_limit  TINYINT      NOT NULL DEFAULT 0 COMMENT '入住性别：0不限 1男 2女',
    floor_count   INT          NOT NULL DEFAULT 1 COMMENT '楼层数',
    manager_name  VARCHAR(50)  DEFAULT NULL COMMENT '楼管姓名',
    manager_phone VARCHAR(20)  DEFAULT NULL COMMENT '楼管电话',
    status        TINYINT      NOT NULL DEFAULT 0 COMMENT '状态：0正常 1停用',
    sort          INT          NOT NULL DEFAULT 0 COMMENT '排序',
    deleted       TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0否 1是',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_apt_building_code (building_code),
    KEY idx_apt_building_status (status, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生公寓楼栋';

CREATE TABLE IF NOT EXISTS apt_room (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '房间 ID',
    building_id BIGINT       NOT NULL COMMENT '楼栋 ID',
    room_no     VARCHAR(20)  NOT NULL COMMENT '房间号',
    floor_no    INT          NOT NULL COMMENT '楼层',
    capacity    INT          NOT NULL DEFAULT 4 COMMENT '床位容量',
    room_type   VARCHAR(30)  NOT NULL DEFAULT '标准间' COMMENT '房间类型',
    status      TINYINT      NOT NULL DEFAULT 0 COMMENT '状态：0正常 1停用',
    remark      VARCHAR(200) DEFAULT NULL COMMENT '备注',
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0否 1是',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_apt_room (building_id, room_no),
    KEY idx_apt_room_floor (building_id, floor_no, deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生公寓房间';

CREATE TABLE IF NOT EXISTS apt_bed (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '床位 ID',
    room_id     BIGINT      NOT NULL COMMENT '房间 ID',
    bed_no      VARCHAR(10) NOT NULL COMMENT '床位号',
    student_id  BIGINT      DEFAULT NULL COMMENT '入住学生 ID',
    status      TINYINT     NOT NULL DEFAULT 0 COMMENT '状态：0可用 1停用',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_apt_bed (room_id, bed_no),
    UNIQUE KEY uk_apt_bed_student (student_id),
    KEY idx_apt_bed_room (room_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生公寓床位';

-- 把学生档案中的历史宿舍文本迁入结构化公寓数据（可重复执行）。
INSERT IGNORE INTO apt_building (building_code, building_name, gender_limit, floor_count, status, sort, deleted)
SELECT LEFT(history.building_name, 20), history.building_name, 0, 20, 0, 0, 0
FROM (
    SELECT DISTINCT TRIM(dorm_building) AS building_name
    FROM stu_student
    WHERE deleted = 0 AND dorm_building IS NOT NULL AND TRIM(dorm_building) != ''
) history;

INSERT IGNORE INTO apt_room (building_id, room_no, floor_no, capacity, room_type, status, deleted)
SELECT b.id, history.room_no,
       GREATEST(1, CAST(COALESCE(NULLIF(REGEXP_SUBSTR(history.room_no, '^[0-9]+'), ''), '1') AS UNSIGNED) DIV 100),
       GREATEST(4, history.resident_count), '标准间', 0, 0
FROM (
    SELECT TRIM(dorm_building) AS building_name, TRIM(dorm_room) AS room_no, COUNT(*) AS resident_count
    FROM stu_student
    WHERE deleted = 0 AND dorm_building IS NOT NULL AND TRIM(dorm_building) != ''
      AND dorm_room IS NOT NULL AND TRIM(dorm_room) != ''
    GROUP BY TRIM(dorm_building), TRIM(dorm_room)
) history
JOIN apt_building b ON b.building_name = history.building_name AND b.deleted = 0;

-- 每个房间先生成 1~12 号床；超过 12 人的历史异常房间由页面维护时处理。
INSERT IGNORE INTO apt_bed (room_id, bed_no, status)
WITH RECURSIVE seq(n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 12
)
SELECT r.id, CAST(seq.n AS CHAR), 0
FROM apt_room r JOIN seq ON seq.n <= LEAST(r.capacity, 12)
WHERE r.deleted = 0;

UPDATE apt_bed bed
JOIN (
    SELECT r.id AS room_id, s.id AS student_id,
           ROW_NUMBER() OVER (PARTITION BY r.id ORDER BY s.id) AS bed_index
    FROM stu_student s
    JOIN apt_building b ON b.building_name = TRIM(s.dorm_building) AND b.deleted = 0
    JOIN apt_room r ON r.building_id = b.id AND r.room_no = TRIM(s.dorm_room) AND r.deleted = 0
    WHERE s.deleted = 0
) x ON x.room_id = bed.room_id AND bed.bed_no = CAST(x.bed_index AS CHAR)
SET bed.student_id = x.student_id
WHERE bed.student_id IS NULL;

-- 菜单与权限：学生不授权；教师角色可查看，院级角色可维护，辅导员也可办理入住。
INSERT IGNORE INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort)
VALUES (133, 1,   '公寓管理', 'C', '/apartment', 'apartment:list',   11),
       (134, 133, '公寓维护', 'F', NULL,         'apartment:manage', 1),
       (135, 133, '入住办理', 'F', NULL,         'apartment:assign', 2);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.id, m.id FROM sys_role r, sys_menu m
WHERE r.deleted = 0
  AND ((m.id = 133 AND r.role_code IN ('admin','dean','secretary','counselor'))
    OR (m.id = 134 AND r.role_code IN ('admin','dean','secretary'))
    OR (m.id = 135 AND r.role_code IN ('admin','dean','secretary','counselor')))
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = m.id);

SELECT '公寓管理表数量' AS 指标, COUNT(*) AS 值
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name IN ('apt_building','apt_room','apt_bed')
UNION ALL SELECT '公寓菜单数量', COUNT(*) FROM sys_menu WHERE id BETWEEN 133 AND 135
UNION ALL SELECT '公寓授权数量', COUNT(*) FROM sys_role_menu WHERE menu_id BETWEEN 133 AND 135;
