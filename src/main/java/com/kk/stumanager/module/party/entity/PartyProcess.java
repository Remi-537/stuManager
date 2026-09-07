package com.kk.stumanager.module.party.entity;

// ============================================================
// 第 17 课 · 党团模块 实体文件之二
// 说明：类声明已写好；下面 8 个字段由你写——去掉「// 」照敲。
// ============================================================
import lombok.Data;

@Data
public class PartyProcess {

    // ── ① 主键 ────────────────────────────────────────────────
    // private Long id;

    // ── ② 归属 ────────────────────────────────────────────────
    // 学生档案ID
    // private Long studentId;

    // ── ③ 阶段字段（本行属于哪一阶段、什么状态）────────────────
    // 阶段码 1~5（PartyStage 枚举：1入党申请人…5正式党员）
    // private Integer stage;
    // 阶段状态：0进行中 1已完成
    // private Integer stageStatus;

    // ── ④ 时间与留痕（审计链：谁在什么时间做了什么）──────────
    // 进入本阶段日期
    // private java.time.LocalDate enterDate;
    // 完成日期（Service 推进时回填）
    // private java.time.LocalDate completeDate;
    // 操作人ID（→sys_user.id）
    // private Long approverId;
    // 阶段意见
    // private String opinion;

    // ── ⑤ 创建时间（流程行只 insert 不改不删——审计留痕）──────
    // private java.time.LocalDateTime createTime;
}
