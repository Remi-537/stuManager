package com.kk.stumanager.modules.party.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import lombok.Data;

/**
 * 发展材料上传入参
 *
 * 一步多图（每步最多 9 张）；图片文件先走 /file/upload 上传，这里登记返回地址。
 * 学生仅可传本人档案「当前阶段」的步骤；教师（拥有材料审核权限）可代传本院任意阶段材料。
 */
@Data
public class PartyMaterialCreate {

    /** 党团档案 ID（入党流程档案，必填，取值 ≥1） */
    /** 业务字段：profileId */
    @NotNull(message = "档案 ID 不能为空")
    @Min(value = 1, message = "档案 ID 非法")
    private Long profileId;

    /** 步骤 ID（→发展步骤字典，必填，取值 ≥1） */
    /** 业务字段：stepId */
    @NotNull(message = "步骤 ID 不能为空")
    @Min(value = 1, message = "步骤 ID 非法")
    private Integer stepId;

    /** 图片地址（必填；必须是系统上传接口返回的图片地址） */
    /** 业务字段：imageUrl */
    @NotBlank(message = "请上传图片")
    @Size(max = 500, message = "图片地址最长 500 个字符")
    private String imageUrl;

    /** 材料标题（可空，默认取步骤名快照；最长 100 个字符） */
    /** 业务字段：title */
    @Size(max = 100, message = "材料标题最长 100 个字符")
    private String title;
}
