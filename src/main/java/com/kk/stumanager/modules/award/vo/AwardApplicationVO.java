package com.kk.stumanager.modules.award.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 奖项申请响应模型
 *
 * 用于 GET /award/application/page 分页列表项（含学生自荐与辅导员推荐两类申请）。
 *
 * itemName / studentName / className / collegeName / recommendByName 联表带出；
 * applyType、status 的中文文案由 Service 翻译。
 *
 * 状态机（第 44 课项 9 单级审核）：0待审核 →（审批通过）→ 3复审通过（候选池）
 * → 定名单「5已获奖 / 6未获奖」；审批驳回 → 4复审驳回；
 * 1学院通过、2学院驳回 仅作历史数据存在；驳回是终态，驳回后需重新申请。
 */
@Data
public class AwardApplicationVO {

    /** 申请主键 */
    private Long id;

    /** 奖项ID */
    private Long itemId;

    /** 奖项名称；联表带出，未关联时为 null */
    private String itemName;

    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名；联表带出，未关联时为 null */
    private String studentName;

    /** 班级名称；联表带出，未关联时为 null */
    private String className;

    /** 学院名称；联表带出，未关联时为 null */
    private String collegeName;

    /** 申请方式：1自荐 2辅导员推荐 */
    private Integer applyType;

    /** 申请方式文案：自荐/辅导员推荐；未回填时为 null */
    private String applyTypeText;

    /** 申请理由 / 推荐意见 */
    private String reason;

    /** 证明材料说明（附件清单或路径）；可空 */
    private String materials;

    /** 状态：0待审核 1学院通过(历史) 2学院驳回(历史) 3复审通过(审批通过) 4复审驳回(审批驳回) 5已获奖 6未获奖 */
    private Integer status;

    /** 状态文案：待审核/学院通过/学院驳回/复审通过/复审驳回/已获奖/未获奖；未回填时为 null */
    private String statusText;

    /** 推荐人用户ID；自荐（applyType=1）时为 null */
    private Long recommendBy;

    /** 推荐人姓名；联表带出，未关联时为 null */
    private String recommendByName;

    /** 创建时间（即申请时间），格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;
}
