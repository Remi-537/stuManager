package com.kk.stumanager.module.leave.vo;

import com.kk.stumanager.module.leave.entity.LeaveApply;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 请假申请响应模型
 *
 * <p>对应接口：GET /leave/my/page（本人请假分页）、GET /leave/approve/page（审批列表分页）。
 *
 * <p>leaveTypeText（类型文案）由 XML JOIN sys_dict_data 带出；
 * statusText（状态文案）由 Service 用 LeaveStatus 枚举翻译——"编码入库、文案出库"。
 */
@Data
public class LeaveApplyVO {

    /** 请假申请ID（主键，不可为 null；来源：leave_apply.id） */
    private Long id;

    /** 学生档案ID（不可为 null；来源：leave_apply.student_id → stu_student.id） */
    private Long studentId;

    /** 学生姓名（联表查询填充，未关联时为 null；来源：stu_student.name，仅审批列表查询带出，本人分页查询不返回该列） */
    private String studentName;

    /** 班级名称（联表查询填充，未关联时为 null；来源：edu_class.class_name，仅审批列表查询带出） */
    private String className;

    /** 请假类型编码（不可为 null；字典 leave_type：sick病假/personal事假/official公假；来源：leave_apply.leave_type） */
    private String leaveType;

    /** 请假类型文案（联表查询填充，未匹配到字典时为 null；来源：sys_dict_data.dict_label，如 病假） */
    private String leaveTypeText;

    /** 请假开始时间（格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；不可为 null；来源：leave_apply.start_time） */
    private LocalDateTime startTime;

    /** 请假结束时间（格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；不可为 null；来源：leave_apply.end_time） */
    private LocalDateTime endTime;

    /** 请假天数（0.5 天步进，如 1.5；DECIMAL(4,1)；不可为 null；来源：提交时 Service 用时长(分钟)/1440 向上取整到半天计算） */
    private BigDecimal days;

    /** 请假事由（不可为 null，≤500 字符；来源：leave_apply.reason） */
    private String reason;

    /** 请假状态（不可为 null；0草稿 1待辅导员审批 2待书记审批 3已批准 4已驳回 7已撤销；来源：leave_apply.status，字典取自 LeaveStatus 枚举） */
    private Integer status;

    /** 状态文案（不可为 null；来源：Service 用 LeaveStatus.of(status).getText() 翻译，如 待辅导员审批） */
    private String statusText;

    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；不可为 null；来源：leave_apply.create_time） */
    private LocalDateTime createTime;

    /** 实体 -> VO 基础字段拷贝（leaveTypeText 由 XML 映射、statusText 由 Service 翻译，都不在实体里） */
    public static LeaveApplyVO from(LeaveApply apply) {
        LeaveApplyVO vo = new LeaveApplyVO();
        BeanUtils.copyProperties(apply, vo);
        return vo;
    }
}
