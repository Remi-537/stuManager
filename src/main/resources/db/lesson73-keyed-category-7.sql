-- 第 73 课：重点建档类别口径调整（6 类 → 7 类）
-- 新口径：1心理健康 2宗教信仰 3身体疾病 4学业困难 5行为困难 6经济困难 7其他
-- 历史数据映射（原第 37 课 6 类）：
--   1心理关注 → 1心理健康    2学业困难 → 4学业困难    3经济困难 → 6经济困难
--   4行为异常 → 5行为困难    5家庭变故 → 7其他        6其他     → 7其他
-- 幂等：以 category 列注释是否仍含「家庭变故」判断是否尚未迁移；重复执行不会二次映射。
-- ⚠️ 执行必须带 --default-character-set=utf8mb4：
--    mysql --default-character-set=utf8mb4 -uroot -p stuwork_manager < 本文件
use stuwork_manager_test;
SET @keyed_category_old := (
    SELECT COLUMN_COMMENT
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'keyed_student'
      AND COLUMN_NAME = 'category'
);

UPDATE keyed_student
SET category = CASE category
    WHEN 1 THEN 1
    WHEN 2 THEN 4
    WHEN 3 THEN 6
    WHEN 4 THEN 5
    WHEN 5 THEN 7
    WHEN 6 THEN 7
    ELSE category
END
WHERE @keyed_category_old LIKE '%家庭变故%';

ALTER TABLE keyed_student
    MODIFY COLUMN category TINYINT NOT NULL COMMENT '关注类别：1心理健康 2宗教信仰 3身体疾病 4学业困难 5行为困难 6经济困难 7其他';

-- 自检：迁移后类别分布（正常情况下不应再出现 0 或 >7）
SELECT category, COUNT(*) AS cnt FROM keyed_student GROUP BY category ORDER BY category;
