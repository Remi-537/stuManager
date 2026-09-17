package com.kk.stumanager.modules.party.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 入党发展材料实体：与 party_dev_material 表一一对应（第 49 课）。
 * 一步多图（≤9 张）；图片文件本体走第 44 课 /file/upload，这里只登记返回的 url。
 * step_name 是快照列：字典改名不篡改历史材料。
 */
@Data
public class PartyDevMaterial {

    /** 主键 */
    private Long id;

    /** 党团档案 ID（→party_profile.id，入党流程档案） */
    private Long profileId;

    /** 步骤 ID（→party_dev_step.id） */
    private Integer stepId;

    /** 步骤名快照（登记时从字典拷贝） */
    private String stepName;

    /** 材料标题（可空，默认取步骤名快照） */
    private String title;

    /** 图片地址（上传接口返回的 url，白名单校验后入库） */
    private String imageUrl;

    /** 审核状态：0待审核 1已通过 2已打回（MaterialAuditStatus 枚举） */
    private Integer auditStatus;

    /** 审核人 ID（→sys_user.id，可空） */
    private Long auditBy;

    /** 最近审核时间（可空） */
    private LocalDateTime auditTime;

    /** 审核意见/打回原因（可空；打回必填由 Service 校验） */
    private String auditOpinion;

    /** 上传人 ID（学生本人或教师代传） */
    private Long uploaderId;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间（=上传时间） */
    private LocalDateTime createTime;
}
