package com.kk.stumanager.modules.aid.dto;

import lombok.Data;

/**
 * 奖助学金 / 困难认定申请附件入参。
 *
 * 只接收上传接口原样返回的元数据；地址合法性在 Service 统一校验
 * （本地 /file/view/... 或 http(s)），防止把 javascript:/data: 写进库再渲染。
 */
@Data
public class AidAttachmentInput {

    /** 原始文件名（展示与下载名） */
    private String name;

    /** 上传接口返回的访问地址 */
    private String url;

    /** 文件大小（字节） */
    private Long size;
}
