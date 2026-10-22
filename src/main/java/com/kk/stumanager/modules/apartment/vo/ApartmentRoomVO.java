package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 房间卡片数据。 */
@Data
public class ApartmentRoomVO {
    /** 记录ID */
    private Long id;
    /** 楼栋ID */
    private Long buildingId;
    /** 房间号 */
    private String roomNo;
    /** 所在楼层 */
    private Integer floorNo;
    /** 床位容量 */
    private Integer capacity;
    /** 房间类型 */
    private String roomType;
    /** 状态：0正常、1停用 */
    private Integer status;
    /** 状态文案 */
    private String statusText;
    /** 备注 */
    private String remark;
    /** 已入住床位数 */
    private Long occupiedCount;
    private List<ApartmentBedVO> beds = new ArrayList<>();
}
