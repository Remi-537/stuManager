package com.kk.stumanager.modules.enlist.dto;

import lombok.Data;

/**
 * 征兵材料附件入参：只接收上传接口原样返回的元数据。
 *
 * 地址合法性在 Service 统一校验（本地 /file/view/ 或 http(s)），
 * 避免把 javascript:/data: 之类地址存进库再渲染到页面。
 */
@Data
public class EnlistAttachmentInput {

    /** 原始文件名（展示与下载名） */
    private String name;

    /** 上传接口返回的访问地址 */
    private String url;

    /** 文件大小（字节） */
    private Long size;
}
