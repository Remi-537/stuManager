-- 第 39 课：媒体信息（教师登记型模块）—— 1 张核心表 + 种子 + 权限点（菜单 104~108，衔接应征 103）
-- ⚠️ 执行必须带 --default-character-set=utf8mb4（第 38~40 课曾因 GBK 通道把中文二次编码成乱码）：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < 本文件
-- ============================================================
-- 【设计总纲】教师为学生登记社交媒体账号信息，学生仅可查看本人记录。
--   教师登记（辅导员本班 / 书记本院）→ 教师编辑 / 删除（书记/院长）→ 学生查看本人
-- 关键设计：
--   ① 无状态机（标签型 status 自由切换，与应征分支状态机对比）；
--   ② 三列冗余同源（classId/collegeId 从学生档案带出）；
--   ③ 关联学生不可改（编辑时 studentId 锁定，与重点关注同款）。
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
-- 种子：2 条（student_id=1 的微信公众号 + 抖音）
-- ============================================================
INSERT IGNORE INTO media_info
    (id, student_id, class_id, college_id, platform, account_name, account_url, content_type,
     follower_count, status, remark, creator_id)
VALUES
    (1, 1, 1, 1, 1, '校园生活笔记', 'https://mp.weixin.qq.com/s/xxx', 2, 1200, 0, '知识分享类公众号', 3),
    (2, 1, 1, 1, 2, '小明同学', 'https://www.douyin.com/user/xxx', 2, 5800, 0, '校园日常记录', 3);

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

-- ============================================================
-- 末尾自检
-- ============================================================
SELECT 'media_info' AS item, COUNT(*) AS cnt FROM media_info
UNION ALL SELECT 'menu_104_108', COUNT(*) FROM sys_menu WHERE id BETWEEN 104 AND 108;