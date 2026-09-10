package com.kk.stumanager.modules.assess.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 测评结果实体：与 assess_result 表一一对应（一个方案一个学生一行）。
 * total_score/class_rank/college_rank 由计算任务生成（BigDecimal 定格）；
 * 同分并列（1,1,3 式）；status 由发布动作推进（方案级批量）。
 */
@Data
public class AssessResult {

    /** 主键 */
    private Long id;

    /** 方案ID（→assess_scheme.id） */
    private Long schemeId;

    /** 学生档案ID（→stu_student.id） */
    private Long studentId;

    /** 总分（加权求和结果，计算时快照） */
    private BigDecimal totalScore;

    /** 班级排名（同分并列） */
    private Integer classRank;

    /** 学院排名（同分并列） */
    private Integer collegeRank;

    /** 状态机：0草稿 1已发布 2已公示（AssessResultStatus 枚举） */
    private Integer status;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
