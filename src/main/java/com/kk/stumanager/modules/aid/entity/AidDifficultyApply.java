package com.kk.stumanager.modules.aid.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 困难认定申请实体：与 aid_difficulty_apply 表一一对应。
 * "申请 + 结论同表"：level（认定等级）与 remark（审核意见）申请时为空、评审通过后回填；
 * 评审过程明细在 aid_review（biz_type=difficulty），本表只留结论。
 */
@Data
public class AidDifficultyApply {

    /** 主键 */
    private Long id;

    /** 学生档案ID（→stu_student.id） */
    private Long studentId;

    /** 申请理由（家庭情况说明） */
    private String reason;

    /** 学生上传附件（JSON 数组：[{name,url,size}]，null=无附件） */
    private String attachmentJson;

    /** 认定结果等级（字典 difficulty_level；通过后回填） */
    private String level;

    /** 状态机：0待评议 1待学院审核 2已认定 3未通过（AidDifficultyStatus 枚举） */
    private Integer status;

    /** 审核意见 */
    private String remark;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
