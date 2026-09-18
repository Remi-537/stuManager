package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 公寓管理首页聚合数据。 */
@Data
public class ApartmentOverviewVO {
    private List<ApartmentBuildingVO> buildings = new ArrayList<>();
    private ApartmentBuildingVO selectedBuilding;
    private List<ApartmentFloorVO> floors = new ArrayList<>();
    private Long totalBuildingCount;
    private Long totalRoomCount;
    private Long totalBedCount;
    private Long totalOccupiedCount;
}
