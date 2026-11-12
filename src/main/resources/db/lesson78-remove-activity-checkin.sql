-- ============================================================
-- 第 78 课：彻底移除活动扫码签到/签退
--
-- 口径调整：
--   活动不再要求到场签到；PU 改为"报名即产生待发放"，
--   主办组织管理员确认后到账。
--
-- 本脚本：
--   ① 历史报名状态 3已签到/4已签退 → 1已报名
--   ② 为没有 PU 流水的有效报名补一条待发放流水
--   ③ 删除 act_checkin_token
--   ④ 删除 act_activity / act_signup 上的签到相关列
--
-- 可重复执行（列/表存在性判断）。
-- ⚠️ 必须带 --default-character-set=utf8mb4。
-- ============================================================

-- ① 报名状态归一
UPDATE act_signup SET status = 1 WHERE status IN (3, 4);

-- ② 历史有效报名补待发放流水
INSERT INTO act_pu_ledger
    (student_id, source_type, source_id, pu_role_id, pu_score, status,
     occur_date, academic_year, create_time)
SELECT sg.student_id,
       1,
       sg.activity_id,
       sg.pu_role_id,
       COALESCE(sg.pu_score, apr.pu_score, r.default_pu, a.pu_score, 0),
       0,
       DATE(sg.signup_time),
       COALESCE(
           a.academic_year,
           CONCAT(YEAR(sg.signup_time) - IF(MONTH(sg.signup_time) < 9, 1, 0), '-',
                  YEAR(sg.signup_time) + IF(MONTH(sg.signup_time) < 9, 0, 1))
       ),
       NOW()
FROM act_signup sg
JOIN act_activity a ON a.id = sg.activity_id AND a.deleted = 0
LEFT JOIN act_pu_role r ON r.id = sg.pu_role_id
LEFT JOIN act_activity_pu_role apr
       ON apr.activity_id = sg.activity_id AND apr.pu_role_id = sg.pu_role_id
LEFT JOIN act_pu_ledger l
       ON l.source_type = 1 AND l.source_id = sg.activity_id AND l.student_id = sg.student_id
WHERE sg.deleted = 0
  AND sg.status = 1
  AND l.id IS NULL
  AND COALESCE(sg.pu_score, apr.pu_score, r.default_pu, a.pu_score, 0) > 0;

-- ③ + ④ 删表/删列
DROP PROCEDURE IF EXISTS drop_activity_checkin_columns;
DELIMITER $$
CREATE PROCEDURE drop_activity_checkin_columns()
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables
               WHERE table_schema = DATABASE() AND table_name = 'act_checkin_token') THEN
        DROP TABLE act_checkin_token;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'act_activity'
                 AND column_name = 'need_checkout') THEN
        ALTER TABLE act_activity
            DROP COLUMN need_checkout,
            DROP COLUMN checkin_advance_minutes,
            DROP COLUMN checkin_delay_minutes,
            DROP COLUMN checkout_advance_minutes,
            DROP COLUMN checkout_delay_minutes;
    END IF;

    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'act_signup'
                 AND column_name = 'checkin_time') THEN
        ALTER TABLE act_signup
            DROP COLUMN checkin_time,
            DROP COLUMN checkin_type,
            DROP COLUMN checkout_time,
            DROP COLUMN checkout_type;
    END IF;
END$$
DELIMITER ;

CALL drop_activity_checkin_columns();
DROP PROCEDURE IF EXISTS drop_activity_checkin_columns;
