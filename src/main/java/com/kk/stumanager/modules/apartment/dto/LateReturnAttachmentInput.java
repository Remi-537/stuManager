package com.kk.stumanager.modules.apartment.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** 晚归登记附件入参（由上传接口返回，原样回传）。 */
@Data
public class LateReturnAttachmentInput {
    /** 原始文件名 */
    @Size(max = 200, message = "附件名称不能超过 200 个字符")
    private String name;

    /** 上传接口返回的访问地址 */
    @Size(max = 500, message = "附件地址不能超过 500 个字符")
    private String url;

    /** 文件大小（字节） */
    private Long size;
}
