package com.kk.stumanager.module.assess.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 测评打分记录实体：与 assess_record 表一一对应。
 * 与"评审留痕"不同：窗口期内允许改（upsert 唯一键 scheme+student+indicator+scorer_type），
 * 方案锁定后冻结。指标得分 = 该指标下三类评分的算术平均（缺的角色不计入平均）。
 */
@Data
public class AssessRecord {

    /** 主键 */
    private Long id;

    /** 方案ID（→assess_scheme.id） */
    private Long schemeId;

    /** 学生档案ID（→stu_student.id） */
    private Long studentId;

    /** 叶子指标ID（→assess_indicator.id） */
    private Long indicatorId;

    /** 评分人类型：1自评 2班评 3辅导员评（AssessScorerType 枚举） */
    private Integer scorerType;

    /** 评分人用户ID（→sys_user.id，审计） */
    private Long scorerId;

    /** 分值（0~指标满分） */
    private BigDecimal score;

    /** 评分备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间（upsert 时间戳，DB ON UPDATE 维护） */
    private LocalDateTime updateTime;
}
