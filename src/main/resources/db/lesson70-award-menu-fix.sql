-- ============================================================================
-- 第 70 课：修复「奖项配置」菜单 ID 冲突
--
-- 【问题】lesson65 用菜单 138 承载「结果导出」(assess:result:export)，
--        lesson67 又用 138 承载「奖项配置」(award:item:manage)；
--        INSERT IGNORE 在已有 138 的库里静默跳过 → 院长/书记没有 award:item:manage，
--        前端「评奖评优」退化成只读的「奖项列表」，看不到「新建奖项」。
--
-- 【修复】若奖助配置权限点不存在，则用 MAX(id)+1 新建一个菜单并授权；
--        已有该权限点的库不做任何重复插入（幂等）。
-- ============================================================================
USE stuwork_manager;

-- ----------------------------------------------------------------------------
-- 1. 缺失则补建「奖项配置」菜单（id 动态取当前最大值 +1，避开 138）
-- ----------------------------------------------------------------------------
SET @award_manage_id = (SELECT id FROM sys_menu WHERE perms = 'award:item:manage' LIMIT 1);
SET @next_menu_id = (SELECT IFNULL(MAX(id), 0) + 1 FROM sys_menu);

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, perms, sort, status, create_time)
SELECT @next_menu_id, 137, '奖项配置', 'F', NULL, 'award:item:manage', 1, 0, NOW()
WHERE @award_manage_id IS NULL;

SET @award_manage_id = IFNULL(@award_manage_id, @next_menu_id);

-- ----------------------------------------------------------------------------
-- 2. 授权：院长 / 管理员 / 书记（书记在本项目口径中也可配置奖项，与开发库一致）
-- ----------------------------------------------------------------------------
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.id, @award_manage_id
FROM sys_role r
WHERE r.deleted = 0 AND r.role_code IN ('dean', 'admin', 'secretary');

-- 校验：应恰好一行
SELECT id, parent_id, menu_name, perms FROM sys_menu WHERE perms = 'award:item:manage';
