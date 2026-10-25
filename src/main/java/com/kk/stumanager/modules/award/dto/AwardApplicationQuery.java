package com.kk.stumanager.modules.award.dto;

import lombok.Data;

/** 报名分页查询条件（内部范围字段由 Service 填充）。 */
@Data
public class AwardApplicationQuery {

    private Long itemId;
    private Integer status;
    private String keyword;
    private Integer pageNum;
    private Integer pageSize;

    /** @ignore 数据范围：学院 */
    private Long collegeId;
    /** @ignore 数据范围：班级 */
    private java.util.List<Long> classIds;
    /** @ignore 数据范围：学生本人（sys_user.id） */
    private Long userId;
    /** @ignore 逻辑删除 */
    private Integer deleted;
    /** @ignore 偏移量 */
    private Long offset;
}
