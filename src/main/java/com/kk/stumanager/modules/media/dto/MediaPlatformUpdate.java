package com.kk.stumanager.modules.media.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 平台字典编辑入参（第 48 课）。
 */
@Data
public class MediaPlatformUpdate {

    /** 平台名称（必填；改名不影响历史作品的 platform_name 快照） */
    /** 姓名 */
    @NotBlank(message = "平台名称不能为空")
    @Size(max = 50, message = "平台名称最长 50 个字符")
    private String name;

    /** 排序号（可空默认 0） */
    /** 业务字段：sortOrder */
    private Integer sortOrder;

    /** 状态：1启用 0停用（必填） */
    /** 状态编码，按当前业务字典取值 */
    @NotNull(message = "状态不能为空")
    @Min(value = 0, message = "状态只能为 0 或 1")
    @Max(value = 1, message = "状态只能为 0 或 1")
    private Integer status;
}
