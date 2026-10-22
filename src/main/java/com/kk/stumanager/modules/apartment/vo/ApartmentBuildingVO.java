package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 楼栋及实时入住统计。 */
@Data
public class ApartmentBuildingVO {
    /** 记录ID */
    private Long id;
    /** 楼栋编号 */
    private String buildingCode;
    /** 楼栋名称 */
    private String buildingName;
    /** 入住性别限制：0不限、1男、2女 */
    private Integer genderLimit;
    /** 入住性别限制文案 */
    private String genderLimitText;
    /** 楼层数 */
    private Integer floorCount;
    /** 管理员姓名 */
    private String managerName;
    /** 管理员联系电话 */
    private String managerPhone;
    /** 状态：0正常、1停用 */
    private Integer status;
    /** 状态文案 */
    private String statusText;
    /** 显示顺序 */
    private Integer sort;
    /** 房间数 */
    private Long roomCount;
    /** 床位数 */
    private Long bedCount;
    /** 已入住床位数 */
    private Long occupiedCount;
}
