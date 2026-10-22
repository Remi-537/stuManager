package com.kk.stumanager.modules.apartment.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 公寓楼栋实体。 */
@Data
public class ApartmentBuilding {
    /** 楼栋 ID */
    private Long id;
    /** 楼栋编号 */
    private String buildingCode;
    /** 楼栋名称 */
    private String buildingName;
    /** 入住性别：0不限 1男 2女。 */
    private Integer genderLimit;
    /** 楼层数 */
    private Integer floorCount;
    /** 管理员姓名 */
    private String managerName;
    /** 管理员联系电话 */
    private String managerPhone;
    /** 状态：0正常 1停用。 */
    private Integer status;
    /** 显示顺序 */
    private Integer sort;
    /** 逻辑删除标记 */
    private Integer deleted;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新时间 */
    private LocalDateTime updateTime;
}
