package com.kk.stumanager.modules.enlist.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 应征登记实体：与 enlist_record 表一一对应。
 *
 * 【设计说明：学生申请型模块】学生本人登记（一人一年一条），辅导员本班初审，
 * 书记/院长本院终审，终审通过后可标记入伍。驳回是终态——
 * 学生需重新登记产生新记录（旧记录保留作为历史，不覆盖）。
 *
 * 【三列冗余同源】student_id/class_id/college_id 与危机、重点关注同款：
 * 范围过滤只看冗余列，登记时从学生档案带出，保证一致性。
 */
@Data
public class EnlistRecord {

    /** 主键 */
    private Long id;

    /** 学生档案ID（→stu_student.id，登记人本人） */
    private Long studentId;

    /** 班级ID（冗余：辅导员本班范围） */
    private Long classId;

    /** 学院ID（冗余：书记/院长本院范围） */
    private Long collegeId;

    /** 应征年份（yyyy，一人一年一条） */
    private String applyYear;

    /** 军种意向：1陆军 2海军 3空军 4火箭军 5武警 6其他 */
    private Integer branch;

    /** 联系电话（可空） */
    private String contactPhone;

    /** 备注（可空） */
    private String remark;

    /** 状态机：0已登记 1初审通过 2终审通过 3已入伍 9已驳回 */
    private Integer status;

    /** 初审人用户ID */
    private Long confirmBy;

    /** 初审时间 */
    private LocalDateTime confirmTime;

    /** 初审意见（可空） */
    private String confirmOpinion;

    /** 终审人用户ID */
    private Long auditBy;

    /** 终审时间 */
    private LocalDateTime auditTime;

    /** 终审意见（可空） */
    private String auditOpinion;

    /** 驳回人用户ID */
    private Long rejectBy;

    /** 驳回时间 */
    private LocalDateTime rejectTime;

    /** 驳回原因（驳回时必填） */
    private String rejectReason;

    /** 入伍时间（标记入伍时写入） */
    private LocalDateTime enlistTime;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}