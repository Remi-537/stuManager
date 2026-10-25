package com.kk.stumanager.modules.award.dto;

import lombok.Data;

/** 奖项分页查询条件（内部范围字段由 Service 填充）。 */
@Data
public class AwardItemQuery {

    private String keyword;
    private String academicYear;
    private Integer status;
    private Integer pageNum;
    private Integer pageSize;

    /** @ignore 数据范围：学院 */
    private Long collegeId;
    /** @ignore 逻辑删除 */
    private Integer deleted;
    /** @ignore 偏移量 */
    private Long offset;
}
