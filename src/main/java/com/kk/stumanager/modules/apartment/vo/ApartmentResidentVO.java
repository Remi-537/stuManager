package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 床位入住学生摘要。 */
@Data
public class ApartmentResidentVO {
    private Long studentId;
    private String studentNo;
    private String studentName;
    private Integer gender;
    private String collegeName;
    private String className;
}
