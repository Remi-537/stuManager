package com.kk.stumanager.modules.leave.vo;

import com.kk.stumanager.modules.leave.entity.LeaveApply;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 请假申请响应模型
 *
 * 对应接口：GET /leave/my/page、GET /leave/approve/page。
 *
 * leaveTypeText（类型文案）、statusText（状态文案）为后端翻译好的文案，"编码入库、文案出库"。
 */
@Data
public class LeaveApplyVO {

    /** 请假申请ID（主键） */
    private Long id;

    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名（联表带出，未关联时为 null；仅审批列表返回） */
    private String studentName;

    /** 班级名称（联表带出，未关联时为 null；仅审批列表返回） */
    private String className;

    /** 请假类型编码（字典：sick病假/personal事假/official公假） */
    private String leaveType;

    /** 请假类型文案（如 病假；未匹配到字典时为 null） */
    private String leaveTypeText;

    /** 请假开始时间（ISO-8601） */
    private LocalDateTime startTime;

    /** 请假结束时间（ISO-8601） */
    private LocalDateTime endTime;

    /** 请假天数（0.5 天步进，如 1.5） */
    private BigDecimal days;

    /** 请假事由（≤500 字符） */
    private String reason;

    /** 请假状态（0草稿 1待辅导员审批 2待书记审批 3已批准 4已驳回 7已撤销） */
    private Integer status;

    /** 状态文案（如 待辅导员审批） */
    private String statusText;

    /** 创建时间（ISO-8601） */
    private LocalDateTime createTime;

    /** 实体 -> VO 基础字段拷贝（文案字段不在实体里，需另行填充）。 */
    public static LeaveApplyVO from(LeaveApply apply) {
        LeaveApplyVO vo = new LeaveApplyVO();
        BeanUtils.copyProperties(apply, vo);
        return vo;
    }
}
