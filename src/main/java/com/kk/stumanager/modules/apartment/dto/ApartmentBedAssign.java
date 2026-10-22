package com.kk.stumanager.modules.apartment.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 办理入住入参。 */
@Data
public class ApartmentBedAssign {
    /** 学生档案ID */
    @NotNull(message = "请选择入住学生")
    private Long studentId;
}
