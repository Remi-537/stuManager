package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 按楼层聚合的房间列表。 */
@Data
public class ApartmentFloorVO {
    /** 所在楼层 */
    private Integer floorNo;
    /** 房间数 */
    private Long roomCount;
    /** 床位数 */
    private Long bedCount;
    /** 已入住床位数 */
    private Long occupiedCount;
    private List<ApartmentRoomVO> rooms = new ArrayList<>();
}
