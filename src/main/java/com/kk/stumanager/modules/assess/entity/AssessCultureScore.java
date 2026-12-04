package com.kk.stumanager.modules.assess.entity;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 按学生、学年保存最终 B 维度成绩及最近录入人。 */
@Data
public class AssessCultureScore {
    private Long studentId;
    private String academicYear;
    private BigDecimal score;
    private Long updatedBy;
    private LocalDateTime updateTime;
}
