package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

import java.time.LocalDate;

/** 公寓场景中的学生基本信息与当前住宿信息。 */
@Data
public class ApartmentStudentDetailVO {
    private Long id;
    private String studentNo;
    private String name;
    private Integer gender;
    private String genderText;
    private LocalDate birthDate;
    private String phone;
    private String nativePlace;
    private String enrollYear;
    private Integer status;
    private String statusText;
    private String collegeName;
    private String majorName;
    private String className;
    private Long bedId;
    private Long buildingId;
    private String buildingName;
    private String roomNo;
    private String bedNo;
}
