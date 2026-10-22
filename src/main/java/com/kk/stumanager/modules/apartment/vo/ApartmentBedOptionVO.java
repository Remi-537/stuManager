package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 更换寝室时可选的目标床位，occupiedStudentId 非空表示将执行互换。 */
@Data
public class ApartmentBedOptionVO {
    /** 床位ID */
    private Long bedId;
    /** 楼栋ID */
    private Long buildingId;
    /** 楼栋名称 */
    private String buildingName;
    /** 入住性别限制：0不限、1男、2女 */
    private Integer genderLimit;
    /** 房间号 */
    private String roomNo;
    /** 所在楼层 */
    private Integer floorNo;
    /** 床号 */
    private String bedNo;
    /** 当前住户档案ID */
    private Long occupiedStudentId;
    /** 当前住户学号 */
    private String occupiedStudentNo;
    /** 当前住户姓名 */
    private String occupiedStudentName;
    /** 当前住户性别 */
    private Integer occupiedStudentGender;
}
