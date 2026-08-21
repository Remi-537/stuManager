-- 第 7 课补充：sys_user 增加 联系电话 / 邮箱（个人常用信息，先可空）
-- 设计取舍：不加 avatar（等上传功能）、不加 college_id（等 edu_college 表建立）；
--           学生家庭信息归 stu_student 档案表，不放进登录表。
ALTER TABLE sys_user
    ADD COLUMN phone VARCHAR(20)  DEFAULT NULL COMMENT '联系电话' AFTER user_no,
    ADD COLUMN email VARCHAR(100) DEFAULT NULL COMMENT '邮箱' AFTER phone;
