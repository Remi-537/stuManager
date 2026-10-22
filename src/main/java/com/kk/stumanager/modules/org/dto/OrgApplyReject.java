package com.kk.stumanager.modules.org.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 驳回组织申请入参
 *
 * 驳回必须给出理由——申请人要看得到"为什么被驳回"才能改了再提（重新提交会新建一张申请单）。
 */
@Data
public class OrgApplyReject {

    /** 驳回意见（必填，≤255 字） */
    /** 业务字段：opinion */
    @NotBlank(message = "驳回意见不能为空")
    @Size(max = 255, message = "驳回意见最长 255 字")
    private String opinion;
}
