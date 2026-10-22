package com.kk.stumanager.modules.media.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 平台字典新增入参（第 48 课）。
 */
@Data
public class MediaPlatformCreate {

    /** 平台名称（必填，≤50 字，未删除记录内唯一，软删后可复用） */
    /** 姓名 */
    @NotBlank(message = "平台名称不能为空")
    @Size(max = 50, message = "平台名称最长 50 个字符")
    private String name;

    /** 排序号（可空默认 0，越小越靠前） */
    /** 业务字段：sortOrder */
    private Integer sortOrder;
}
