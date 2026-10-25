package com.kk.stumanager.modules.award.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 报名申请响应模型（教师审核列表 / 学生我的申请共用）。 */
@Data
public class AwardApplicationVO {

    private Long id;
    private Long itemId;
    private String itemName;
    private String academicYear;
    private Integer quota;
    private String studentNo;
    private String studentName;
    private Long studentUserId;
    private Long classId;
    private String className;
    private Long collegeId;
    private String collegeName;
    private String applyReason;
    private BigDecimal puSnapshot;
    private Integer activityCountSnapshot;
    private Integer orgRoleSnapshot;
    private String orgRoleText;
    private Integer assessClassRankSnapshot;
    private Integer assessCollegeRankSnapshot;
    private String difficultySnapshot;
    private Integer disciplineSnapshot;
    private Integer status;
    private String statusText;
    private String reviewRemark;
    private LocalDateTime applyTime;
}
