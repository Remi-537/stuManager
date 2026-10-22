package com.kk.stumanager.modules.activity.vo;

import lombok.Data;

/** 扫码预览：先告诉学生"这是哪个活动、我能不能签"，避免误签。 */
@Data
public class CheckinPreviewVO {

    /** 活动 ID */
    /** 业务字段：activityId */
    private Long activityId;
    /** 活动标题 */
    /** 业务字段：title */
    private String title;
    /** 活动地点（可空） */
    /** 业务字段：location */
    private String location;
    /** 开始时间（yyyy-MM-dd HH:mm） */
    /** 业务字段：startTime */
    private String startTime;
    /** 结束时间（yyyy-MM-dd HH:mm） */
    /** 业务字段：endTime */
    private String endTime;
    /** 是否需要签退（需要时签退成功才产生 PU 待发放） */
    /** 业务字段：needCheckout */
    private Boolean needCheckout;
    /** 二维码用途：1签到 2签退（前端据此决定按钮文案是"签到"还是"签退"） */
    /** 业务字段：purpose */
    private Integer purpose;
    /** 我的报名状态：1已报名 2已取消 3已签到 4已签退；null=未报名 */
    /** 业务字段：myStatus */
    private Integer myStatus;
    /** 我的报名状态文案（未报名时为"未报名"） */
    /** 业务字段：myStatusText */
    private String myStatusText;
    /** 我报名时选的身份档位名称（如 参赛者；未报名或未选档位为 null） */
    /** 业务字段：myRoleName */
    private String myRoleName;
    /** 我这次参与对应的 PU 分值文案（已定格取快照，未定格按当前生效分值预估） */
    /** 业务字段：myPuScore */
    private String myPuScore;
}
