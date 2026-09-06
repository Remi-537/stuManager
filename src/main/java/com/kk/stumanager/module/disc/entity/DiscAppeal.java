/*
 * ==================== 第 14 课 · 照抄区（抄完让 AI 清理本块） ====================
 * 文件：module/disc/entity/DiscAppeal.java
 * 照抄方式：把下面每一行（去掉行首 //）敲进本文件；抄完告诉我，我清理注释。
 *
 * 【知识点】流程数据 vs 事实数据（与第 13 课呼应）：
 *   本实体属于"流程数据"——status 会流转、handle_by/handle_time 会被回填；
 *   而 disc_decision 是"事实数据"——不可改。
 *   审计系统里分清这两类数据，就知道哪些表该留痕、哪些表可以改状态。
 * ----------------------------------------------------------------------------
 * package com.kk.stumanager.module.disc.entity;
 *
 * import lombok.Data;
 *
 * import java.time.LocalDateTime;
 *
 * @Data
 * public class DiscAppeal {
 *
 *     /** 主键 *\/
 *     private Long id;
 *
 *     /** 被申诉的处分决定ID（→disc_decision.id） *\/
 *     private Long decisionId;
 *
 *     /** 申诉学生档案ID（→stu_student.id） *\/
 *     private Long studentId;
 *
 *     /** 申诉理由 *\/
 *     private String reason;
 *
 *     /** 状态：0待处理 1已处理 *\/
 *     private Integer status;
 *
 *     /** 处理人ID（→sys_user.id） *\/
 *     private Long handleBy;
 *
 *     /** 处理时间 *\/
 *     private LocalDateTime handleTime;
 *
 *     /** 处理意见 *\/
 *     private String remark;
 *
 *     /** 创建时间 *\/
 *     private LocalDateTime createTime;
 * }
 * ============================================================================
 */
