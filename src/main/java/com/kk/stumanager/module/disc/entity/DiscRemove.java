/*
 * ==================== 第 14 课 · 照抄区（抄完让 AI 清理本块） ====================
 * 文件：module/disc/entity/DiscRemove.java
 * 照抄方式：把下面每一行（去掉行首 //）敲进本文件；抄完告诉我，我清理注释。
 *
 * 【知识点】申请与审批同表（对比 leave_approve 的分表模式）：
 *   请假是多级审批（辅导员+书记多轮）→ 用子表 leave_approve 逐轮留痕；
 *   解除是一轮审批（书记一次定）→ 申请和结果放同一张表，审批时回填 approve_by/approve_time。
 *   选型依据一句话：审批轮数多 → 子表留痕；审批轮数一 → 同表回填。
 * ----------------------------------------------------------------------------
 * package com.kk.stumanager.module.disc.entity;
 *
 * import lombok.Data;
 *
 * import java.time.LocalDateTime;
 *
 * @Data
 * public class DiscRemove {
 *
 *     /** 主键 *\/
 *     private Long id;
 *
 *     /** 处分决定ID（→disc_decision.id） *\/
 *     private Long decisionId;
 *
 *     /** 学生档案ID（→stu_student.id） *\/
 *     private Long studentId;
 *
 *     /** 表现总结/解除理由 *\/
 *     private String reason;
 *
 *     /** 状态机：0待审批 1已批准 2已驳回 *\/
 *     private Integer status;
 *
 *     /** 审批人ID（→sys_user.id） *\/
 *     private Long approveBy;
 *
 *     /** 审批时间 *\/
 *     private LocalDateTime approveTime;
 *
 *     /** 审批意见 *\/
 *     private String remark;
 *
 *     /** 创建时间 *\/
 *     private LocalDateTime createTime;
 * }
 * ============================================================================
 */
