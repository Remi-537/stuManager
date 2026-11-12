package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 小程序按学号查到的学生信息（只读回填）。 */
@Data
public class LateReturnStudentVO {
    /** 学生档案 ID */
    private Long studentId;
    /** 学号 */
    private String studentNo;
    /** 姓名 */
    private String name;
    /** 学院名称 */
    private String collegeName;
    /** 班级名称 */
    private String className;
    /** 宿舍楼 */
    private String buildingName;
    /** 房间号 */
    private String roomNo;
    /** 床号 */
    private String bedNo;
    /** 宿舍展示文本 */
    private String dormText;
}
