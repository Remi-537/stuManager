package com.kk.stumanager.modules.activity.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * PU 批量发放入参（第 60 课，主办组织管理员确认发放）。
 *
 * 按**报名记录 ID** 多选（而不是学生 ID）：同一学生可能多次报名同一活动（取消后重报），
 * 只有报名行能唯一锚定"这一场的那一次参与"。
 */
@Data
public class PuIssueRequest {

    /** 要发放的报名记录 ID 列表（必填，非空；接口上限 500 条防超大请求） */
    /** 业务字段：signupIds */
    @NotEmpty(message = "请选择要发放的成员")
    @Size(max = 500, message = "单次最多发放 500 人，请分批操作")
    private List<Long> signupIds;

    /** 发放备注（可空，≤255 字，写入流水留痕） */
    /** 备注 */
    @Size(max = 255, message = "发放备注最长 255 字")
    private String remark;
}
