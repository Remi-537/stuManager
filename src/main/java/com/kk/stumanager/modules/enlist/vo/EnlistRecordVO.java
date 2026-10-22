package com.kk.stumanager.modules.enlist.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 应征登记响应模型
 *
 * 用于 GET /enlist/page（管理列表）与 GET /enlist/my/page（我的应征）。
 *
 * 联表字段 studentName / studentNo / className / collegeName 联表带出；
 * 各环节审核人姓名联表带出；状态/军种文案由 Service 翻译。
 * 数据范围：院长/书记本院、辅导员本班；学生仅本人记录。
 */
@Data
public class EnlistRecordVO {

    /** 登记主键 */
    /** 记录ID */
    private Long id;

    /** 学生档案ID */
    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名；联表带出 */
    /** 学生姓名 */
    private String studentName;

    /** 学号；联表带出（学号主权在 sys_user.user_no） */
    /** 学号 */
    private String studentNo;

    /** 班级名称；联表带出 */
    /** 班级名称 */
    private String className;

    /** 学院名称；联表带出 */
    /** 学院名称 */
    private String collegeName;

    /** 应征年份（yyyy） */
    /** 业务字段：applyYear */
    private String applyYear;

    /** 军种意向：1陆军 2海军 3空军 4火箭军 5武警 6其他 */
    /** 业务字段：branch */
    private Integer branch;

    /** 军种文案：陆军/海军/空军/火箭军/武警/其他；未回填时为 null */
    /** 业务字段：branchText */
    private String branchText;

    /** 联系电话；可空 */
    /** 业务字段：contactPhone */
    private String contactPhone;

    /** 备注；可空 */
    /** 备注 */
    private String remark;

    /** 状态：0已登记 1初审通过 2终审通过 3已入伍 9已驳回 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案：已登记/初审通过/终审通过/已入伍/已驳回；未回填时为 null */
    /** 状态文案 */
    private String statusText;

    /** 初审人姓名；联表带出，未初审时为 null */
    /** 业务字段：confirmByName */
    private String confirmByName;

    /** 初审时间；未初审时为 null，格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：confirmTime */
    private LocalDateTime confirmTime;

    /** 初审意见；可空 */
    /** 业务字段：confirmOpinion */
    private String confirmOpinion;

    /** 终审人姓名；联表带出，未终审时为 null */
    /** 业务字段：auditByName */
    private String auditByName;

    /** 终审时间；未终审时为 null，格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：auditTime */
    private LocalDateTime auditTime;

    /** 终审意见；可空 */
    /** 业务字段：auditOpinion */
    private String auditOpinion;

    /** 驳回原因；未驳回时为 null */
    /** 业务字段：rejectReason */
    private String rejectReason;

    /** 入伍时间；未入伍时为 null，格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：enlistTime */
    private LocalDateTime enlistTime;

    /** 创建时间（登记时间），格式 yyyy-MM-dd HH:mm:ss */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
