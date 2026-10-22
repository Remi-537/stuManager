package com.kk.stumanager.modules.disc.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 违纪申诉响应模型
 *
 * 对应接口：GET /disc/appeal/page。
 *
 * 学生姓名/班级名/决定文号为联表带出的字段，直接由查询返回；statusText 为后端翻译好的文案。
 */
@Data
public class DiscAppealVO {

    /** 申诉ID（主键） */
    /** 记录ID */
    private Long id;

    /** 被申诉的处分决定ID */
    /** 业务字段：decisionId */
    private Long decisionId;

    /** 处分决定文号（联表带出，未关联时为 null） */
    /** 业务字段：decisionNo */
    private String decisionNo;

    /** 申诉学生档案ID */
    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名（联表带出，未关联时为 null） */
    /** 学生姓名 */
    private String studentName;

    /** 班级名称（联表带出，未关联时为 null） */
    /** 班级名称 */
    private String className;

    /** 申诉理由（≤1000 字符） */
    /** 失败原因 */
    private String reason;

    /** 申诉状态（0待处理 1已处理） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 申诉状态文案（如 待处理） */
    /** 状态文案 */
    private String statusText;

    /** 处理人ID（未处理时为 null） */
    /** 业务字段：handleBy */
    private Long handleBy;

    /** 处理时间（未处理时为 null，ISO-8601） */
    /** 业务字段：handleTime */
    private LocalDateTime handleTime;

    /** 处理意见（未处理时为 null，≤500 字符） */
    /** 备注 */
    private String remark;

    /** 创建时间（ISO-8601） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
