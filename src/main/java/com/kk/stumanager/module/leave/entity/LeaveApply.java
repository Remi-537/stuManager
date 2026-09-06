package com.kk.stumanager.module.leave.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 请假申请实体：与 leave_apply 表一一对应。
 *
 * 本课知识点：
 * 1. days 用 BigDecimal 而不是 double：天数按 0.5 步进（如 1.5 天），
 *    二进制浮点 double 表示 0.1 会失真（0.1 + 0.2 != 0.3 是经典面试题），
 *    凡是金额/天数这类"精确小数"一律 BigDecimal；
 * 2. status 列存 int 码，代码里判断状态用 LeaveStatus 枚举，转换靠 LeaveStatus.of(code)。
 */
@Data
public class LeaveApply {

    /** 主键（自增，insert 后回填） */
    private Long id;

    /** 学生档案ID（→stu_student.id） */
    private Long studentId;

    /** 请假类型（字典 leave_type：sick/personal/official） */
    private String leaveType;

    /** 请假开始时间 */
    private LocalDateTime startTime;

    /** 请假结束时间 */
    private LocalDateTime endTime;

    /** 请假天数（0.5 步进的精确小数，提交时计算） */
    private BigDecimal days;

    /** 请假事由 */
    private String reason;

    /** 状态机码：0草稿 1待辅导员审批 2待书记审批 3已批准 4已驳回 5已销假 6超期未销假 7已撤销 */
    private Integer status;

    /** 销假时间（销假时回填） */
    private LocalDateTime returnTime;

    /** 销假备注 */
    private String returnRemark;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
