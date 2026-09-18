package com.kk.stumanager.modules.apartment.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 新增或编辑房间入参。 */
@Data
public class ApartmentRoomSave {
    @NotNull(message = "请选择所属楼栋")
    private Long buildingId;

    @NotBlank(message = "房间号不能为空")
    @Size(max = 20, message = "房间号不能超过 20 个字符")
    private String roomNo;

    @NotNull(message = "楼层不能为空")
    @Min(value = 1, message = "楼层不能小于 1")
    @Max(value = 50, message = "楼层不能超过 50")
    private Integer floorNo;

    @NotNull(message = "床位数不能为空")
    @Min(value = 1, message = "床位数不能小于 1")
    @Max(value = 12, message = "床位数不能超过 12")
    private Integer capacity;

    @NotBlank(message = "房间类型不能为空")
    @Size(max = 30, message = "房间类型不能超过 30 个字符")
    private String roomType;

    @Min(value = 0, message = "房间状态取值非法")
    @Max(value = 1, message = "房间状态取值非法")
    private Integer status;

    @Size(max = 200, message = "备注不能超过 200 个字符")
    private String remark;
}
