package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 房间卡片数据。 */
@Data
public class ApartmentRoomVO {
    private Long id;
    private Long buildingId;
    private String roomNo;
    private Integer floorNo;
    private Integer capacity;
    private String roomType;
    private Integer status;
    private String statusText;
    private String remark;
    private Long occupiedCount;
    private List<ApartmentBedVO> beds = new ArrayList<>();
}
