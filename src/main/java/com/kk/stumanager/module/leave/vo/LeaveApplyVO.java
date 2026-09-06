package com.kk.stumanager.module.leave.vo;

import com.kk.stumanager.module.leave.entity.LeaveApply;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 请假申请出参 VO。
 *
 * leaveTypeText（类型文案）由 XML JOIN sys_dict_data 带出；
 * statusText（状态文案）由 Service 用 LeaveStatus 枚举翻译——"编码入库、文案出库"。
 */
@Data
public class LeaveApplyVO {

    private Long id;

    private Long studentId;

    /** 学生姓名（审批列表 JOIN stu_student 带出） */
    private String studentName;

    /** 班级名称（审批列表 JOIN edu_class 带出） */
    private String className;

    /** 请假类型编码（字典值，如 sick） */
    private String leaveType;

    /** 请假类型文案（JOIN sys_dict_data 带出，如 病假） */
    private String leaveTypeText;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /** 请假天数（0.5 步进） */
    private BigDecimal days;

    private String reason;

    /** 状态机码：0草稿 1待辅导员审批 2待书记审批 3已批准 4已驳回 5已销假 6超期未销假 7已撤销 */
    private Integer status;

    /** 状态文案（Service 用 LeaveStatus 枚举翻译，如 待辅导员审批） */
    private String statusText;

    private LocalDateTime returnTime;

    private String returnRemark;

    private LocalDateTime createTime;

    /** 实体 -> VO 基础字段拷贝（leaveTypeText 由 XML 映射、statusText 由 Service 翻译，都不在实体里） */
    public static LeaveApplyVO from(LeaveApply apply) {
        LeaveApplyVO vo = new LeaveApplyVO();
        BeanUtils.copyProperties(apply, vo);
        return vo;
    }
}
