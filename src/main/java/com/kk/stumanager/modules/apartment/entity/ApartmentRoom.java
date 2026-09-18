package com.kk.stumanager.modules.apartment.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 公寓房间实体。 */
@Data
public class ApartmentRoom {
    private Long id;
    private Long buildingId;
    private String roomNo;
    private Integer floorNo;
    private Integer capacity;
    private String roomType;
    /** 状态：0正常 1停用。 */
    private Integer status;
    private String remark;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
