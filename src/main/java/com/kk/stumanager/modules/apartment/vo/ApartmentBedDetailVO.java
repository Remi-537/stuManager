package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** Service 内部使用的床位上下文。 */
@Data
public class ApartmentBedDetailVO {
    /** 床位ID */
    private Long bedId;
    /** 房间ID */
    private Long roomId;
    /** 床号 */
    private String bedNo;
    /** 床位状态：0正常、1停用 */
    private Integer bedStatus;
    /** 学生档案ID */
    private Long studentId;
    /** 房间号 */
    private String roomNo;
    /** 房间状态：0正常、1停用 */
    private Integer roomStatus;
    /** 楼栋ID */
    private Long buildingId;
    /** 楼栋名称 */
    private String buildingName;
    /** 楼栋状态：0正常、1停用 */
    private Integer buildingStatus;
    /** 入住性别限制：0不限、1男、2女 */
    private Integer genderLimit;
}
