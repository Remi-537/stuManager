package com.kk.stumanager.modules.aid.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 资助申请实体：与 aid_application 表一一对应。
 *
 * 【快照设计（当前模块核心）】difficultyLevel 与 amount 是提交那一刻的复制值：
 * 之后项目金额改了、认定被撤销，历史申请依然自洽；评审只依据快照，不回头看源头当前值。
 */
@Data
public class AidApplication {

    /** 主键 */
    private Long id;

    /** 学生档案ID（→stu_student.id） */
    private Long studentId;

    /** 资助项目ID（→aid_fund_item.id） */
    private Long fundItemId;

    /** 困难等级快照（提交时的认定结果） */
    private String difficultyLevel;

    /** 申请金额（元，提交时快照） */
    private BigDecimal amount;

    /** 申请理由 */
    private String reason;

    /** 学生上传附件（JSON 数组：[{name,url,size}]，null=无附件） */
    private String attachmentJson;

    /** 状态机：0待评议 1待学院审核 2待学院复审 3已通过 4未通过 */
    private Integer status;

    /** 结论备注 */
    private String remark;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
