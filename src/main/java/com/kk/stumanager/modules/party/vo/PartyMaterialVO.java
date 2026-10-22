package com.kk.stumanager.modules.party.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 入党发展材料响应模型
 *
 * 出现在发展详情的步骤材料列表中。审核人/上传人姓名由服务端联表翻译；
 * 打回材料带 auditOpinion（学生据此修改）。
 */
@Data
public class PartyMaterialVO {

    /** 材料 ID */
    /** 记录ID */
    private Long id;

    /** 所属步骤 ID */
    /** 业务字段：stepId */
    private Integer stepId;

    /** 步骤名称（登记时快照，字典改名不影响历史材料） */
    /** 业务字段：stepName */
    private String stepName;

    /** 材料标题（未填时等于步骤名快照） */
    /** 业务字段：title */
    private String title;

    /** 图片地址（系统上传接口返回的 url） */
    /** 业务字段：imageUrl */
    private String imageUrl;

    /** 审核状态：0待审核 1已通过 2已打回 */
    /** 业务字段：auditStatus */
    private Integer auditStatus;

    /** 审核状态文案（待审核/已通过/已打回；未回填时为 null） */
    /** 业务字段：auditStatusText */
    private String auditStatusText;

    /** 审核意见/打回原因（可空） */
    /** 业务字段：auditOpinion */
    private String auditOpinion;

    /** 审核人姓名；未审核时为 null */
    /** 业务字段：auditByName */
    private String auditByName;

    /** 上传人姓名（学生本人或代传教师） */
    /** 业务字段：uploaderName */
    private String uploaderName;

    /** 上传时间：格式 yyyy-MM-dd HH:mm:ss（ISO-8601） */
    /** 业务字段：uploadTime */
    private LocalDateTime uploadTime;
}
