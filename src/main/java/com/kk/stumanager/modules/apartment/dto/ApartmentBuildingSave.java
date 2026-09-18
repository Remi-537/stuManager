package com.kk.stumanager.modules.apartment.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 新增或编辑楼栋入参。 */
@Data
public class ApartmentBuildingSave {
    @NotBlank(message = "楼栋编码不能为空")
    @Size(max = 20, message = "楼栋编码不能超过 20 个字符")
    private String buildingCode;

    @NotBlank(message = "楼栋名称不能为空")
    @Size(max = 50, message = "楼栋名称不能超过 50 个字符")
    private String buildingName;

    @Min(value = 0, message = "入住性别取值非法")
    @Max(value = 2, message = "入住性别取值非法")
    private Integer genderLimit;

    @Min(value = 1, message = "楼层数不能小于 1")
    @Max(value = 50, message = "楼层数不能超过 50")
    private Integer floorCount;

    @Size(max = 50, message = "楼管姓名不能超过 50 个字符")
    private String managerName;

    @Size(max = 20, message = "楼管电话不能超过 20 个字符")
    private String managerPhone;

    @Min(value = 0, message = "楼栋状态取值非法")
    @Max(value = 1, message = "楼栋状态取值非法")
    private Integer status;

    private Integer sort;
}
