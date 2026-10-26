-- ============================================================================
-- 第 68 课：资助管理 → 奖助学金管理
--
-- 一、模块改名：菜单 46「资助管理」→「奖助学金管理」，菜单 55「资助评审」→「奖助学金审核」
-- 二、项目类型重建（字典 fund_type）：助学金（一档/二档）、励志奖学金、省政府奖学金、
--     国家奖学金、校奖学金、自强奖学金、退伍助学金
-- 三、存量项目类型迁移：grant（旧助学金）→ grant_first
-- 四、审核权限口径：奖助学金申请改为【单级审核】——拥有 aid:review:add(菜单 55) 的教师
--     即可审核本院申请，不再绑定固定角色；admin 可在「菜单权限」中把 55 授予任意角色。
--
-- 脚本幂等，可重复执行。
-- ============================================================================
USE stuwork_manager;

-- ----------------------------------------------------------------------------
-- 1. 菜单改名
-- ----------------------------------------------------------------------------
UPDATE sys_menu SET menu_name = '奖助学金管理' WHERE id = 46;
UPDATE sys_menu SET menu_name = '奖助学金审核' WHERE id = 55;

-- ----------------------------------------------------------------------------
-- 2. 字典类型 + 字典数据（编码入库、文案出库）
--    旧值 grant/inspire/subsidy/reduction/loan 全量重建为新口径；
--    14~18 复用原 id，103~105 为新增项（当前字典最大 id 102）。
-- ----------------------------------------------------------------------------
UPDATE sys_dict_type
SET dict_name = '奖助学金类型', remark = '奖助学金管理模块'
WHERE dict_code = 'fund_type';

DELETE FROM sys_dict_data WHERE dict_code = 'fund_type';

INSERT INTO sys_dict_data (id, dict_code, dict_label, dict_value, sort, status, remark, create_time) VALUES
    (14,  'fund_type', '助学金（一档）', 'grant_first',   1, 0, NULL, NOW()),
    (15,  'fund_type', '助学金（二档）', 'grant_second',  2, 0, NULL, NOW()),
    (16,  'fund_type', '励志奖学金',     'inspire',       3, 0, NULL, NOW()),
    (17,  'fund_type', '省政府奖学金',   'provincial',    4, 0, NULL, NOW()),
    (18,  'fund_type', '国家奖学金',     'national',      5, 0, NULL, NOW()),
    (103, 'fund_type', '校奖学金',       'school',        6, 0, NULL, NOW()),
    (104, 'fund_type', '自强奖学金',     'self_reliance', 7, 0, NULL, NOW()),
    (105, 'fund_type', '退伍助学金',     'veteran',       8, 0, NULL, NOW())
ON DUPLICATE KEY UPDATE
    dict_label = VALUES(dict_label),
    dict_value = VALUES(dict_value),
    sort       = VALUES(sort),
    status     = VALUES(status),
    remark     = VALUES(remark);

-- ----------------------------------------------------------------------------
-- 3. 存量项目类型迁移（旧 grant → 新一档助学金）
-- ----------------------------------------------------------------------------
UPDATE aid_fund_item SET fund_type = 'grant_first' WHERE fund_type = 'grant';
