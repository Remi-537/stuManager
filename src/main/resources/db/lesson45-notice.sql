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

-- 种子：一条全校公告 + 一条计算机学院公告（admin/书记可见效果）
INSERT IGNORE INTO sys_notice (id, title, content, notice_type, status, publisher_id, college_id, publish_time, deleted)
VALUES (1, '欢迎使用学工管理系统', '系统已上线请假、违纪、资助、党团、综测、评奖、危机、活动、组织等模块，请按需使用。', 1, 1, 1, NULL, NOW(), 0),
       (2, '计算机学院本学期评奖通知', '请符合条件同学在申报期内通过"评奖评优"提交申请，逾期不再受理。', 2, 1, 267, 1, NOW(), 0);

-- 自检
SELECT '公告总数' AS 指标, COUNT(*) AS 值 FROM sys_notice WHERE deleted = 0
UNION ALL SELECT '已发布', COUNT(*) FROM sys_notice WHERE deleted = 0 AND status = 1
UNION ALL SELECT '菜单113/114', COUNT(*) FROM sys_menu WHERE id IN (113, 114)
UNION ALL SELECT '授权行数', COUNT(*) FROM sys_role_menu WHERE menu_id IN (113, 114);
