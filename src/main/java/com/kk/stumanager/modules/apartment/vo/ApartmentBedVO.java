package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 床位及入住人。 */
@Data
public class ApartmentBedVO {
    private Long id;
    private Long roomId;
    private String bedNo;
    private Integer status;
    private ApartmentResidentVO resident;
}
