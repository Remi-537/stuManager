package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 公寓管理首页聚合数据。 */
@Data
public class ApartmentOverviewVO {
    private List<ApartmentBuildingVO> buildings = new ArrayList<>();
    /** 当前选中楼栋 */
    private ApartmentBuildingVO selectedBuilding;
    private List<ApartmentFloorVO> floors = new ArrayList<>();
    /** 楼栋总数 */
    private Long totalBuildingCount;
    /** 房间总数 */
    private Long totalRoomCount;
    /** 床位总数 */
    private Long totalBedCount;
    /** 已入住床位数 */
    private Long totalOccupiedCount;
}
