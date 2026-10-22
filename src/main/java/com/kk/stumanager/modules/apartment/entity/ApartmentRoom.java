package com.kk.stumanager.modules.apartment.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 公寓房间实体。 */
@Data
public class ApartmentRoom {
    /** 房间 ID */
    private Long id;
    /** 所属楼栋 ID */
    private Long buildingId;
    /** 房间号 */
    private String roomNo;
    /** 所在楼层 */
    private Integer floorNo;
    /** 床位容量 */
    private Integer capacity;
    /** 房间类型 */
    private String roomType;
    /** 状态：0正常 1停用。 */
    private Integer status;
    /** 备注 */
    private String remark;
    /** 逻辑删除标记 */
    private Integer deleted;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新时间 */
    private LocalDateTime updateTime;
}
