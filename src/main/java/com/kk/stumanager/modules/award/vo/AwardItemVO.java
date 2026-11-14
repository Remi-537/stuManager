package com.kk.stumanager.modules.award.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 奖项响应模型（列表/详情共用）。 */
@Data
public class AwardItemVO {

    private Long id;
    private String itemName;
    /** 1奖学金 2荣誉称号 3其他 */
    private Integer itemType;
    private String itemTypeText;
    private String academicYear;
    private Integer quota;
    private BigDecimal amount;
    private LocalDateTime applyStart;
    private LocalDateTime applyEnd;
    private Long collegeId;
    private String collegeName;
    private Long publisherId;
    private String publisherName;
    private Integer status;
    private String statusText;
    private String remark;
    private LocalDateTime createTime;

    /** 学生视角：本人是否已报名 */
    private Boolean applied;
    /** 学生视角：本人报名状态码 */
    private Integer myApplicationStatus;
    private String myApplicationStatusText;
}
