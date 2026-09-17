-- ============================================================
-- 第 48 课：media 模块重构——"学生社交媒体账号登记" → "学院宣传统计"
-- ① 新表：media_platform（平台字典，动态维护，禁止枚举硬编码）+ media_article（宣传作品登记）
-- ② 旧表 media_info 直接 DROP（lesson39 的学生媒体业务下线，仅存种子/演示数据）
-- ③ 菜单改造：104 复用为"媒体宣传"（/media，media:article:list），105（学生"我的媒体信息"）删除，
--   106~108 perms 改为 media:article:add/edit/delete；新增 112/115~117 平台管理 F 权限点（113/114 已被公告占用——INSERT IGNORE 撞号会静默跳过，显式 id 段先查占用！）；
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
    UNIQUE KEY uk_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '媒体平台字典表（第 48 课，替代旧 MediaPlatform 枚举）';

INSERT IGNORE INTO media_platform (name, sort_order) VALUES
('外媒', 1), ('学校网站', 2), ('微信原创', 3), ('抖音、视频号', 4), ('云尚信息原创推文', 5);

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
-- 【整改 M-30】只删本授权矩阵内角色的行，保留其他（含管理员新建角色）的授权
DELETE rm FROM sys_role_menu rm
JOIN sys_role r ON r.id = rm.role_id
WHERE rm.menu_id IN (104, 106, 107, 108, 112, 115, 116, 117)
  AND r.role_code IN ('admin', 'dean', 'secretary', 'counselor', 'student', 'student_admin');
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

-- ⑥ 自检
SELECT '平台种子数' AS 指标, COUNT(*) AS 值 FROM media_platform WHERE deleted = 0
UNION ALL SELECT '作品表存在', (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'media_article')
UNION ALL SELECT '旧表已删', (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'media_info')
UNION ALL SELECT '菜单104', IFNULL(MAX(menu_name), '-') FROM sys_menu WHERE id = 104
UNION ALL SELECT '菜单105已删', IFNULL(COUNT(*), 0) FROM sys_menu WHERE id = 105
UNION ALL SELECT '新权限点授权行', COUNT(*) FROM sys_role_menu WHERE menu_id IN (104, 106, 107, 108, 112, 115, 116, 117)
UNION ALL SELECT '缺失权限点(期望0)', (SELECT COUNT(*) FROM (SELECT 'media:platform:list' x UNION SELECT 'media:platform:add' UNION SELECT 'media:platform:edit' UNION SELECT 'media:platform:delete') need WHERE NOT EXISTS (SELECT 1 FROM sys_menu mm WHERE mm.perms = need.x));