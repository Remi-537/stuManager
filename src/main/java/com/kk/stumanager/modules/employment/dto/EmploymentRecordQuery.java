package com.kk.stumanager.modules.employment.dto;

import lombok.Data;

import java.util.List;

/**
 * 就业升学分页查询条件
 */
@Data
public class EmploymentRecordQuery {

    /** 毕业年份（yyyy）；null=全部 */
    private String graduateYear;

    /** 去向类型：1就业 2升学 3考公 4创业 5待就业 6其他；null=全部 */
    private Integer destinationType;

    /** 状态：0待确认 1已确认 2已驳回；null=全部 */
    private Integer status;

    /** 关键字模糊匹配：学生姓名/学号；null=不限 */
    private String keyword;

    /**
     * 内部字段（前端勿传，Service 填充）：学生本人范围
     *
     * @ignore
     */
    private Long userId;

    /**
     * 内部字段（前端勿传，Service 填充）：本院数据范围
     *
     * @ignore
     */
    private Long collegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：本班数据范围
     *
     * @ignore
     */
    private List<Long> classIds;

    /** 页码，默认 1 */
    private Integer pageNum;

    /** 每页条数，默认 10，上限 100 */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    private Long offset;

    /** 学院筛选；null=全部 */
    private Long filterCollegeId;

    /** 班级筛选；null=全部 */
    private Long filterClassId;
}