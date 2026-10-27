package com.kk.stumanager.modules.keyed.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 重点档案附件（keyed_case_attachment）。
 *
 * 与危机事件附件同构：文件本体由 /file/upload 落盘（本地 uploads 或 OSS），
 * 本表只保存回显地址与展示元数据。
 */
@Data
public class KeyedAttachment {

    /** 主键 ID */
    private Long id;

    /** 重点档案 ID（keyed_student.id） */
    private Long keyedId;

    /** 原始文件名（仅展示与下载名，不参与磁盘路径） */
    private String fileName;

    /** 访问地址（/file/view/... 或 OSS 公网地址） */
    private String fileUrl;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 展示顺序（按上传顺序） */
    private Integer sortNo;

    /** 创建时间 */
    private LocalDateTime createTime;
}
