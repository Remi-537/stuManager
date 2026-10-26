package com.kk.stumanager.modules.aid.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 困难认定申请入参。
 * 学生只填理由——level/status 由评审回填，入参不给前端任何可篡改字段。
 * 教师（辅导员/书记/院长）可代单个学生发起认定，此时传 studentId；
 * 学生本人申请不传，由后端从登录态推导。
 */
@Data
public class AidDifficultyApplyCreate {

    /** 申请理由（必填，≤1000 字符） */
    /** 失败原因 */
    @NotBlank(message = "申请理由不能为空")
    @Size(max = 1000, message = "申请理由最长 1000 个字符")
    private String reason;

    /** 学生档案 ID（可空，教师代申请时必传且 ≥1；学生本人申请不传，由登录态推导） */
    /** 学生档案ID */
    @Min(value = 1, message = "学生ID不合法")
    private Long studentId;

    /** 证明材料（可空，最多 10 个；只接收 /file/upload 原样返回的 name/url/size） */
    @Size(max = 10, message = "附件最多 10 个")
    private List<AidAttachmentInput> attachments;
}
