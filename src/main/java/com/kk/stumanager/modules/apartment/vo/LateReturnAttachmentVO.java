package com.kk.stumanager.modules.apartment.vo;

import lombok.Data;

/** 晚归登记附件。 */
@Data
public class LateReturnAttachmentVO {
    /** 原始文件名 */
    private String name;
    /** 访问地址 */
    private String url;
    /** 文件大小（字节） */
    private Long size;
}
