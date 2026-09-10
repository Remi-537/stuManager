package com.kk.stumanager.modules.assess.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 测评打分记录实体
 *
 * 对应表：assess_record。一条记录 = 一个学生 × 一个叶子指标 × 一个评分人类型。
 * 窗口期内允许修改，方案锁定后冻结；指标得分 = 该指标下三类评分的算术平均（缺的角色不计入）。
 */
@Data
public class AssessRecord {

    /** 主键 ID */
    private Long id;

    /** 测评方案 ID */
    private Long schemeId;

    /** 学生档案 ID */
    private Long studentId;

    /** 叶子指标 ID */
    private Long indicatorId;

    /** 评分人类型：1自评 2班评 3辅导员评 */
    private Integer scorerType;

    /** 评分人用户 ID（审计用） */
    private Long scorerId;

    /** 分值（0 ~ 指标满分。单位：分，两位小数） */
    private BigDecimal score;

    /** 评分备注 */
    private String remark;

    /** 创建时间。格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;

    /** 更新时间（每次修改自动刷新）。格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime updateTime;
}
