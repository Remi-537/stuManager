package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** Service 内部使用的床位上下文。 */
@Data
public class ApartmentBedDetailVO {
    private Long bedId;
    private Long roomId;
    private String bedNo;
    private Integer bedStatus;
    private Long studentId;
    private String roomNo;
    private Integer roomStatus;
    private Long buildingId;
    private String buildingName;
    private Integer buildingStatus;
    private Integer genderLimit;
}
