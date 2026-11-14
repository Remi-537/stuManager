package com.kk.stumanager.modules.pu.dto;

import lombok.Data;

/**
 * 教师端 PU 识别审核列表查询条件。
 *
 * collegeId / classIds / offset 是服务端内部字段：数据范围由 Service 按角色回填，
 * 前端即使传了也会被覆盖（与综测查询同一口径）。
 */
@Data
public class PuImportQuery {

    /** 学生姓名/学号关键字 */
    private String keyword;

    private String academicYear;

    /** 状态筛选；空=全部 */
    private Integer status;

    private Integer pageNum;

    private Integer pageSize;

    /** @ignore 数据范围：学院 */
    private Long collegeId;

    /** @ignore 数据范围：班级 */
    private java.util.List<Long> classIds;

    /** @ignore 偏移量 */
    private Long offset;
}