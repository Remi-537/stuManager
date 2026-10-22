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
    /** 记录ID */
    private Long id;

    /** 学生档案ID */
    /** 学生档案ID */
    private Long studentId;

    /** 学生姓名（联表带出，未关联时为 null；仅审批列表返回） */
    /** 学生姓名 */
    private String studentName;

    /** 班级名称（联表带出，未关联时为 null；仅审批列表返回） */
    /** 班级名称 */
    private String className;

    /** 请假类型编码（字典：sick病假/personal事假/official公假） */
    /** 业务字段：leaveType */
    private String leaveType;

    /** 请假类型文案（如 病假；未匹配到字典时为 null） */
    /** 业务字段：leaveTypeText */
    private String leaveTypeText;

    /** 请假开始时间（ISO-8601） */
    /** 业务字段：startTime */
    private LocalDateTime startTime;

    /** 请假结束时间（ISO-8601） */
    /** 业务字段：endTime */
    private LocalDateTime endTime;

    /** 请假天数（0.5 天步进，如 1.5） */
    /** 业务字段：days */
    private BigDecimal days;

    /** 请假事由（≤500 字符） */
    /** 失败原因 */
    private String reason;

    /** 请假状态（0草稿 1审批中 3已批准 4已驳回 7已撤销）—— 第 57 课起"审批中"不再区分级别 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案（如 审批中 / 已批准） */
    /** 状态文案 */
    private String statusText;

    /** 当前审批级别（1..N；终态时表示最后停留的级别） */
    /** 业务字段：currentLevel */
    private Integer currentLevel;

    /** 当前级别文案（如 第1级 · 辅导员；由配置的角色名拼出，配置缺失时为 第N级） */
    /** 业务字段：currentLevelText */
    private String currentLevelText;

    /**
     * 当前登录人**此刻**是否有权审批这一单
     * （状态=审批中 且 本级角色 ∩ 我的角色 ≠ ∅；院长/管理员兜底可批）。
     *
     * 后端算好给前端做按钮显隐；它不是安全边界 —— 真正的闸门在 approve() 里按状态机+角色+数据范围复核。
     */
    /** 业务字段：canApprove */
    private Boolean canApprove;

    /** 创建时间（ISO-8601） */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /** 将申请实体字段复制到视图对象。 */
    public static LeaveApplyVO from(LeaveApply apply) {
        LeaveApplyVO vo = new LeaveApplyVO();
        BeanUtils.copyProperties(apply, vo);
        return vo;
    }
}
