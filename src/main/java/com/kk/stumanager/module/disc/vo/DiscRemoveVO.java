package com.kk.stumanager.module.disc.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 解除处分申请响应模型
 *
 * <p>对应接口：GET /disc/remove/page（解除申请列表分页，书记/院长/学生本人可见）。
 *
 * <p>studentName/className/decisionNo 由 XML JOIN（stu_student / edu_class / disc_decision）带出，
 * 联表字段装不进实体所以直接返回 VO；statusText 由 Service 用 DiscRemoveStatus 枚举翻译（编码入库、文案出库）。
 */
@Data
public class DiscRemoveVO {

    /** 解除申请ID（主键，不可为 null；来源：disc_remove.id） */
    private Long id;

    /** 处分决定ID（不可为 null；来源：disc_remove.decision_id → disc_decision.id） */
    private Long decisionId;

    /** 处分决定文号（联表查询填充，未关联时为 null；来源：disc_decision.decision_no） */
    private String decisionNo;

    /** 学生档案ID（不可为 null；来源：disc_remove.student_id → stu_student.id，由 Service 从登录态推导写入） */
    private Long studentId;

    /** 学生姓名（联表查询填充，未关联时为 null；来源：stu_student.name） */
    private String studentName;

    /** 班级名称（联表查询填充，未关联时为 null；来源：edu_class.class_name） */
    private String className;

    /** 表现总结/解除理由（不可为 null，≤1000 字符；来源：disc_remove.reason） */
    private String reason;

    /** 解除处分状态（不可为 null；0待审批 1已批准 2已驳回；来源：disc_remove.status，字典取自 DiscRemoveStatus 枚举） */
    private Integer status;

    /** 解除申请状态文案（不可为 null；来源：Service 用 DiscRemoveStatus.of(status).getText() 翻译，如 待审批） */
    private String statusText;

    /** 审批人ID（可为 null，未审批时为 null；来源：disc_remove.approve_by → sys_user.id，无联表姓名） */
    private Long approveBy;

    /** 审批时间（可为 null，未审批时为 null；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；来源：disc_remove.approve_time） */
    private LocalDateTime approveTime;

    /** 审批意见（可为 null，未审批时为 null，≤500 字符；来源：disc_remove.remark） */
    private String remark;

    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；不可为 null；来源：disc_remove.create_time） */
    private LocalDateTime createTime;
}
