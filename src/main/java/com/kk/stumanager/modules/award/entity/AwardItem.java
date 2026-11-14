package com.kk.stumanager.modules.award.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 评奖评优奖项（对应 award_item）。 */
@Data
public class AwardItem {

    private Long id;
    private String itemName;
    /** 1奖学金 2荣誉称号 3其他 */
    private Integer itemType;
    private String academicYear;
    private Integer quota;
    private BigDecimal amount;
    private LocalDateTime applyStart;
    private LocalDateTime applyEnd;
    private Long collegeId;
    private Long publisherId;
    /** 0草稿 1申报中 2审核中 3已结束 9已取消 */
    private Integer status;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer deleted;
}
