package com.kk.stumanager.modules.apartment.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 更换寝室或与他人互换床位入参。 */
@Data
public class ApartmentRelocate {
    /** 目标床位ID */
    @NotNull(message = "请选择目标床位")
    private Long targetBedId;
}
