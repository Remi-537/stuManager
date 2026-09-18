package com.kk.stumanager.modules.apartment.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 公寓楼栋实体。 */
@Data
public class ApartmentBuilding {
    private Long id;
    private String buildingCode;
    private String buildingName;
    /** 入住性别：0不限 1男 2女。 */
    private Integer genderLimit;
    private Integer floorCount;
    private String managerName;
    private String managerPhone;
    /** 状态：0正常 1停用。 */
    private Integer status;
    private Integer sort;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
