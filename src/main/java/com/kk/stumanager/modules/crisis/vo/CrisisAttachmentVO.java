package com.kk.stumanager.modules.crisis.vo;

import lombok.Data;

/**
 * 危机事件附件返回。
 */
@Data
public class CrisisAttachmentVO {

    /** 附件 ID */
    private Long id;

    /** 原始文件名 */
    private String name;

    /** 访问地址（图片/PDF 可内联打开，其余需下载） */
    private String url;

    /** 文件大小（字节） */
    private Long size;
}
