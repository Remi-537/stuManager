package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 按楼层聚合的房间列表。 */
@Data
public class ApartmentFloorVO {
    private Integer floorNo;
    private Long roomCount;
    private Long bedCount;
    private Long occupiedCount;
    private List<ApartmentRoomVO> rooms = new ArrayList<>();
}
