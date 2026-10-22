package com.kk.stumanager.modules.party.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Data;

/**
 * 递交入党申请书入参
 *
 * 学生本人一键递交：服务端自动创建入党流程档案、初始化阶段1流程行，
 * 并把图片登记为步骤「入党申请书」的材料，无需前端了解档案 ID。
 */
@Data
public class PartyApplyCreate {

    /** 入党申请书图片地址（必填；必须是系统上传接口返回的图片地址） */
    /** 业务字段：imageUrl */
    @NotBlank(message = "请上传入党申请书图片")
    @Size(max = 500, message = "图片地址最长 500 个字符")
    private String imageUrl;

    /** 材料标题（可空，默认取步骤名「入党申请书」；最长 100 个字符） */
    /** 业务字段：title */
    @Size(max = 100, message = "材料标题最长 100 个字符")
    private String title;
}
