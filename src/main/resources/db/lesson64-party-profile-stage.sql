-- ============================================================
-- 第 64 课：party_profile 增加教师档案起始/当前阶段
--
-- 【背景】教师没有 stu_student.id，不能复用按学生挂载的 party_process；
-- 教师建档案时选择的起始阶段落在 party_profile.current_stage。
-- 学生档案该列保持 NULL，阶段仍以 party_process 为唯一事实源。
--
-- 可重复执行：先查 information_schema 再 ALTER。
-- ⚠️ 必须带 --default-character-set=utf8mb4。
-- ============================================================

DROP PROCEDURE IF EXISTS add_party_profile_current_stage;
DELIMITER $$
CREATE PROCEDURE add_party_profile_current_stage()
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'party_profile'
          AND column_name = 'current_stage'
    ) THEN
        ALTER TABLE party_profile
            ADD COLUMN current_stage TINYINT DEFAULT NULL
            COMMENT '教师档案起始/当前阶段（1~6；学生走 party_process）'
            AFTER profile_type;
    END IF;
END$$
DELIMITER ;

CALL add_party_profile_current_stage();
DROP PROCEDURE IF EXISTS add_party_profile_current_stage;
