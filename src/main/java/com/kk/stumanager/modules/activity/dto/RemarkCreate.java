package com.kk.stumanager.modules.activity.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** 通用"备注类"入参：补签、补签退、一键发放、撤销等动作都只需要一句留痕说明。 */
@Data
public class RemarkCreate {

    /** 备注/原因（可空，≤255 字；会写进报名备注或 PU 流水，便于事后复盘） */
    /** 备注 */
    @Size(max = 255, message = "备注最长 255 字")
    private String remark;
}
