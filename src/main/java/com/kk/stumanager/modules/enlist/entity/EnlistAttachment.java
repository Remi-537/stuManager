package com.kk.stumanager.modules.enlist.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 征兵材料附件（enlist_attachment）。
 *
 * 与危机、重点建档附件同构：文件本体由 /file/upload 落盘，
 * 本表只保存回显地址与展示元数据。
 */
@Data
public class EnlistAttachment {

    /** 主键 */
    private Long id;

    /** 征兵记录ID（→enlist_record.id） */
    private Long enlistId;

    /** 原始文件名（仅展示与下载名） */
    private String fileName;

    /** 访问地址（/file/view/... 或 OSS 公网地址） */
    private String fileUrl;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 展示顺序 */
    private Integer sortNo;

    /** 创建时间 */
    private LocalDateTime createTime;
}
