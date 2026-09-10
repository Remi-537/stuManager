package com.kk.stumanager.module.disc.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 违纪申诉响应模型
 *
 * <p>对应接口：GET /disc/appeal/page（申诉列表分页，书记/院长/学生本人可见）。
 *
 * <p>studentName/className/decisionNo 由 XML JOIN（stu_student / edu_class / disc_decision）带出，
 * 联表字段装不进实体所以直接返回 VO；statusText 由 Service 用 DiscAppealStatus 枚举翻译（编码入库、文案出库）。
 */
@Data
public class DiscAppealVO {

    /** 申诉ID（主键，不可为 null；来源：disc_appeal.id） */
    private Long id;

    /** 被申诉的处分决定ID（不可为 null；来源：disc_appeal.decision_id → disc_decision.id） */
    private Long decisionId;

    /** 处分决定文号（联表查询填充，未关联时为 null；来源：disc_decision.decision_no） */
    private String decisionNo;

    /** 申诉学生档案ID（不可为 null；来源：disc_appeal.student_id → stu_student.id，由 Service 从登录态推导写入） */
    private Long studentId;

    /** 学生姓名（联表查询填充，未关联时为 null；来源：stu_student.name） */
    private String studentName;

    /** 班级名称（联表查询填充，未关联时为 null；来源：edu_class.class_name） */
    private String className;

    /** 申诉理由（不可为 null，≤1000 字符；来源：disc_appeal.reason） */
    private String reason;

    /** 申诉状态（不可为 null；0待处理 1已处理；来源：disc_appeal.status，字典取自 DiscAppealStatus 枚举） */
    private Integer status;

    /** 申诉状态文案（不可为 null；来源：Service 用 DiscAppealStatus.of(status).getText() 翻译，如 待处理） */
    private String statusText;

    /** 处理人ID（可为 null，未处理时为 null；来源：disc_appeal.handle_by → sys_user.id，无联表姓名） */
    private Long handleBy;

    /** 处理时间（可为 null，未处理时为 null；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；来源：disc_appeal.handle_time） */
    private LocalDateTime handleTime;

    /** 处理意见（可为 null，未处理时为 null，≤500 字符；来源：disc_appeal.remark） */
    private String remark;

    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；不可为 null；来源：disc_appeal.create_time） */
    private LocalDateTime createTime;
}
