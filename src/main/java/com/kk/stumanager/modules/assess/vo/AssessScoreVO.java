package com.kk.stumanager.modules.assess.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 实时综测成绩行（不依赖测评方案/结果快照）。 */
@Data
public class AssessScoreVO {

    private Long studentId;
    private String studentNo;
    private String studentName;
    private Long classId;
    private String className;
    private Long collegeId;
    private String collegeName;
    private String academicYear;
    private BigDecimal totalScore;
    private BigDecimal puTotal;
    private Integer classRank;
    private Integer collegeRank;
    private List<AssessScoreDimensionVO> dimensions;
}
