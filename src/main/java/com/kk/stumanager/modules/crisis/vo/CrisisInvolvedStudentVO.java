package com.kk.stumanager.modules.crisis.vo;

import lombok.Data;

/**
 * 危机事件涉及学生（详情展示用）。
 *
 * 只返回姓名 / 学号 / 班级 / 学院，不把内部学生档案 ID 暴露给页面。
 */
@Data
public class CrisisInvolvedStudentVO {

    /** 学生姓名 */
    private String name;

    /** 学号 */
    private String studentNo;

    /** 班级名称 */
    private String className;

    /** 学院名称 */
    private String collegeName;
}
