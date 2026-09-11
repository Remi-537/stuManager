package com.kk.stumanager.modules.assess.vo;

import lombok.Data;

/**
 * 打分导入用的"学号 → 档案"投影（第 36 课）。
 *
 * 为什么不用 StuStudent：导入按**学号**（sys_user.username）匹配，而 stu_student 表里没有学号列，
 * 逐行 findByStudentNo 会造成 3N 次往返。这里一次 JOIN 查全，只取导入需要的 4 个字段。
 */
@Data
public class AssessImportStudent {

    /** 学生档案 ID（stu_student.id） */
    private Long id;

    /** 学号（sys_user.username，导入表的匹配键） */
    private String studentNo;

    /** 登录账号 ID（数据范围复核 + 发通知用） */
    private Long userId;

    /** 所在班级 ID（数据范围复核用；未分班为 null） */
    private Long classId;
}
