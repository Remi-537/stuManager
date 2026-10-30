package com.kk.stumanager.modules.employment.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 就业升学协议响应模型（第 83 课：纸质协议台账口径）
 */
@Data
public class EmploymentRecordVO {

    /** 主键 */
    private Long id;

    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名；联表带出 */
    private String studentName;

    /** 学号；联表带出 */
    private String studentNo;

    /** 班级名称；联表带出 */
    private String className;

    /** 学院名称；联表带出 */
    private String collegeName;

    /** 毕业年份（yyyy） */
    private String graduateYear;

    /** 去向类型：1升学 2入伍 3已就业 4考公 5未就业 */
    private Integer agreementType;

    /** 去向类型文案 */
    private String agreementTypeText;

    /** 协议阶段：1已申请纸质协议 2网签完成；NULL=不适用 */
    private Integer stage;

    /** 协议阶段文案（NULL 显示“—”） */
    private String stageText;

    /** 单位性质：1个体工商户 2企业 3机关事业单位 4其他 */
    private Integer employerNature;

    /** 单位性质文案（NULL 显示“—”） */
    private String employerNatureText;

    /** 单位名称；可空 */
    private String companyName;

    /** 职位；可空 */
    private String position;

    /** 录取院校；可空 */
    private String schoolName;

    /** 录取专业；可空 */
    private String major;

    /** 薪资；可空 */
    private BigDecimal salary;

    /** 纸质协议申请日期 */
    private LocalDate applyDate;

    /** 盖章上传日期（有值即网签完成） */
    private LocalDate stampDate;

    /** 校内指导老师 */
    private String teacherName;

    /** 作废标记：0正常 1已作废 */
    private Integer invalid;

    /** 状态：0待确认 1已确认 2已驳回 */
    private Integer status;

    /** 状态文案 */
    private String statusText;

    /** 确认人姓名；联表带出 */
    private String confirmByName;

    /** 确认时间；可空 */
    private LocalDateTime confirmTime;

    /** 驳回原因；可空 */
    private String rejectReason;

    /** 备注；可空 */
    private String remark;

    /** 创建时间（填报时间） */
    private LocalDateTime createTime;
}
