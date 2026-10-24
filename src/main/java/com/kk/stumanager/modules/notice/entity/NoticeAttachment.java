package com.kk.stumanager.modules.notice.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 公告附件（sys_notice_attachment）。
 *
 * 文件本体由 FileService 落在 uploads/OSS，本表只保存回显地址与展示元数据；
 * 附件随公告软删保留，彻底删除公告时一并清理。
 */
@Data
public class NoticeAttachment {

    /** 主键 ID */
    private Long id;

    /** 公告 ID（sys_notice.id） */
    private Long noticeId;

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
