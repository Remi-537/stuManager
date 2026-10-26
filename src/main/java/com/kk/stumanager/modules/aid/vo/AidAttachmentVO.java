package com.kk.stumanager.modules.aid.vo;

import lombok.Data;

/**
 * 奖助学金 / 困难认定申请附件返回。
 */
@Data
public class AidAttachmentVO {

    /** 原始文件名 */
    private String name;

    /** 访问地址（图片/PDF 可内联打开，其余需下载） */
    private String url;

    /** 文件大小（字节） */
    private Long size;
}
