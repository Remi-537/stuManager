package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 床位入住学生摘要。 */
@Data
public class ApartmentResidentVO {
    /** 学生档案ID */
    private Long studentId;
    /** 学号 */
    private String studentNo;
    /** 学生姓名 */
    private String studentName;
    /** 性别：0未知、1男、2女 */
    private Integer gender;
    /** 学院名称 */
    private String collegeName;
    /** 班级名称 */
    private String className;
}
