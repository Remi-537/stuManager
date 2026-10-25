package com.kk.stumanager.modules.assess.dto;

import lombok.Data;

/** v2 计算花名册行：方案归属学院全部在读、有班级的学生。 */
@Data
public class AssessRosterRow {

    private Long studentId;
    private String studentNo;
    private String studentName;
    private Long classId;
    private String className;
    private Long collegeId;
    private String collegeName;
}
