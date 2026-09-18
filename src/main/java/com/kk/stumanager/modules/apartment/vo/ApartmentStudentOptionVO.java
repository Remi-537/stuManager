package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 待分配学生下拉选项。 */
@Data
public class ApartmentStudentOptionVO {
    private Long id;
    private String studentNo;
    private String name;
    private Integer gender;
    private String collegeName;
    private String className;
}
