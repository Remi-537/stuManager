package com.kk.stumanager.modules.assess.vo;

import lombok.Data;

/**
 * 打分导入用的"学号 → 档案"投影（第 36 课）。
 *
 * 为什么不用 StuStudent：导入按**学号**（sys_user.username）匹配，而 stu_student 表里没有学号列，
 * 逐行 findByStudentNo 会造成 3N 次往返。这里一次 JOIN 查全，只取导入需要的字段
 * （第 43 课起多加一列班级学院，供"学生学院==方案学院"一致性校验）。
 */
@Data
public class AssessImportStudent {

    /** 学生档案 ID（stu_student.id） */
    /** 记录ID */
    private Long id;

    /** 学号（sys_user.username，导入表的匹配键） */
    /** 学号 */
    private String studentNo;

    /** 登录账号 ID（数据范围复核 + 发通知用） */
    /** 业务字段：userId */
    private Long userId;

    /** 所在班级 ID（数据范围复核用；未分班为 null） */
    /** 业务字段：classId */
    private Long classId;

    /** 班级所属学院 ID（第 43 课：学院一致性校验用——学生学院须等于方案学院；未分班为 null） */
    /** 业务字段：collegeId */
    private Long collegeId;
}
