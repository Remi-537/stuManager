package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 更换寝室时可选的目标床位，occupiedStudentId 非空表示将执行互换。 */
@Data
public class ApartmentBedOptionVO {
    private Long bedId;
    private Long buildingId;
    private String buildingName;
    private Integer genderLimit;
    private String roomNo;
    private Integer floorNo;
    private String bedNo;
    private Long occupiedStudentId;
    private String occupiedStudentNo;
    private String occupiedStudentName;
    private Integer occupiedStudentGender;
}
