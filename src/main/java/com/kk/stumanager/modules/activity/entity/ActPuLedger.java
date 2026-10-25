package com.kk.stumanager.modules.activity.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * PU 流水（第 60 课）——PU 的唯一事实源。
 *
 * 【两条关键口径】
 *   ① 签到/签退只产生 **待发放（status=0）**，必须由主办组织管理员确认发放后才 **到账（1）**；
 *   ② 撤销不物理删，插一条**负值冲正**（reverse_of 指向原记录）并把原记录置 2 —— 审计留痕。
 * 唯一键 (source_type, source_id, student_id) 保证同一活动同一学生只计一次。
 */
@Data
public class ActPuLedger {

    private Long id;
    private Long studentId;
    /** 1活动 2组织任职 3其他 */
    private Integer sourceType;
    private Long sourceId;
    private Long puRoleId;
    private BigDecimal puScore;
    /** 0待发放 1已到账 2已撤销 */
    private Integer status;
    private LocalDate occurDate;
    /** 学年，如 2026-2027（入库定格） */
    private String academicYear;
    private Long reverseOf;
    private Long issueBy;
    private LocalDateTime issueTime;
    private String issueRemark;
    private String remark;
    /** 发放时类别快照（1~9；待发放可为 null） */
    private Integer puCategory;
    /** 发放时映射维度快照（IDEAL/CULTURE/SUNNY/TALENT/CAREER；null=未归类） */
    private String assessDimensionCode;
    /** 映射版本快照，如 V2 */
    private String mappingVersion;
    /** 0待快照 1已归类 2未归类 3非活动来源 4已撤销 */
    private Integer mappingStatus;
    private LocalDateTime snapshotTime;
    private LocalDateTime createTime;
}
