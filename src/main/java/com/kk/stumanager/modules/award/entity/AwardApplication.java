package com.kk.stumanager.modules.award.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 评奖报名申请（对应 award_application，含报名瞬间的资格快照）。 */
@Data
public class AwardApplication {

    private Long id;
    private Long itemId;
    private Long studentId;
    private String applyReason;
    private BigDecimal puSnapshot;
    private Integer activityCountSnapshot;
    private Integer orgRoleSnapshot;
    private Integer assessClassRankSnapshot;
    private Integer assessCollegeRankSnapshot;
    private String difficultySnapshot;
    /** 0否 1是 */
    private Integer disciplineSnapshot;
    /** 0待一审 1待二审 2已通过 3一审驳回 4二审驳回 */
    private Integer status;
    private String reviewRemark;
    private LocalDateTime applyTime;
    private LocalDateTime updateTime;
    private Integer deleted;

    /** 派生字段（来自学生档案/班级，不落表）：审核数据范围复核用 */
    private Long classId;
    private Long collegeId;
}
