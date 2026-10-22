package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 床位及入住人。 */
@Data
public class ApartmentBedVO {
    /** 记录ID */
    private Long id;
    /** 房间ID */
    private Long roomId;
    /** 床号 */
    private String bedNo;
    /** 状态：0正常、1停用 */
    private Integer status;
    /** 当前入住学生信息 */
    private ApartmentResidentVO resident;
}
