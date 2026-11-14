package com.kk.stumanager.modules.pu.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** PU 识别结果审核入参。 */
@Data
public class PuImportReviewDTO {

    /** 审核意见（通过时可空；驳回时必填，由 Service 校验） */
    @Size(max = 500, message = "审核意见不能超过 500 字")
    private String remark;
}