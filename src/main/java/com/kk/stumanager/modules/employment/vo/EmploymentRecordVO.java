package com.kk.stumanager.modules.employment.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 就业升学信息响应模型
 */
@Data
public class EmploymentRecordVO {

    /** 主键 */
    /** 记录ID */
    private Long id;

    /** 学生档案ID */
    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名；联表带出 */
    /** 学生姓名 */
    private String studentName;

    /** 学号；联表带出 */
    /** 学号 */
    private String studentNo;

    /** 班级名称；联表带出 */
    /** 班级名称 */
    private String className;

    /** 学院名称；联表带出 */
    /** 学院名称 */
    private String collegeName;

    /** 毕业年份（yyyy） */
    /** 业务字段：graduateYear */
    private String graduateYear;

    /** 去向类型：1就业 2升学 3考公 4创业 5待就业 6其他 */
    /** 业务字段：destinationType */
    private Integer destinationType;

    /** 去向类型文案；未回填时为 null */
    /** 业务字段：destinationTypeText */
    private String destinationTypeText;

    /** 单位名称；可空 */
    /** 业务字段：companyName */
    private String companyName;

    /** 职位；可空 */
    /** 业务字段：position */
    private String position;

    /** 录取院校；可空 */
    /** 业务字段：schoolName */
    private String schoolName;

    /** 录取专业；可空 */
    /** 业务字段：major */
    private String major;

    /** 薪资；可空 */
    /** 业务字段：salary */
    private BigDecimal salary;

    /** 状态：0待确认 1已确认 2已驳回 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案；未回填时为 null */
    /** 状态文案 */
    private String statusText;

    /** 确认人姓名；联表带出 */
    /** 业务字段：confirmByName */
    private String confirmByName;

    /** 确认时间；可空 */
    /** 业务字段：confirmTime */
    private LocalDateTime confirmTime;

    /** 驳回原因；可空 */
    /** 业务字段：rejectReason */
    private String rejectReason;

    /** 备注；可空 */
    /** 备注 */
    private String remark;

    /** 创建时间（填报时间） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;
}
