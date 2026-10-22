package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 待分配学生下拉选项。 */
@Data
public class ApartmentStudentOptionVO {
    /** 记录ID */
    private Long id;
    /** 学号 */
    private String studentNo;
    /** 姓名 */
    private String name;
    /** 性别：0未知、1男、2女 */
    private Integer gender;
    /** 学院名称 */
    private String collegeName;
    /** 班级名称 */
    private String className;
}
