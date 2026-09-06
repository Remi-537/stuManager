package com.kk.stumanager.module.leave.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 销假入参（第 12 课：已批准 → 已销假）。
 */
@Data
public class LeaveReturnCreate {

    /** 销假备注（可空） */
    @Size(max = 500, message = "销假备注最长 500 个字符")
    private String returnRemark;
}
