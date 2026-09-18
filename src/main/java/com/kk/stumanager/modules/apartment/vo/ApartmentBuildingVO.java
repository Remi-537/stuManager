package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 楼栋及实时入住统计。 */
@Data
public class ApartmentBuildingVO {
    private Long id;
    private String buildingCode;
    private String buildingName;
    private Integer genderLimit;
    private String genderLimitText;
    private Integer floorCount;
    private String managerName;
    private String managerPhone;
    private Integer status;
    private String statusText;
    private Integer sort;
    private Long roomCount;
    private Long bedCount;
    private Long occupiedCount;
}
