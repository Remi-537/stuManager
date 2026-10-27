package com.kk.stumanager.modules.crisis.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 危机事件附件（crisis_incident_attachment）。
 *
 * 文件本体由 FileService 落在 uploads/OSS，本表只保存回显地址与展示元数据；
 * 附件随事件保留，作为上报时的原始材料。
 */
@Data
public class CrisisAttachment {

    /** 主键 ID */
    private Long id;

    /** 事件 ID（crisis_incident.id） */
    private Long incidentId;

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
