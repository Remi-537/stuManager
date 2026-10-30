package com.kk.stumanager.modules.employment.dto;

import lombok.Data;

import java.util.List;

/**
 * 就业升学分页查询条件
 */
@Data
public class EmploymentRecordQuery {

    /** 毕业年份（yyyy）；null=全部 */
    /** 业务字段：graduateYear */
    private String graduateYear;

    /** 去向类型：1升学 2入伍 3已就业 4考公 5未就业；null=全部 */
    private Integer agreementType;

    /** 协议阶段：1已申请纸质协议 2网签完成；null=全部 */
    private Integer stage;

    /** 单位性质：1个体工商户 2企业 3机关事业单位 4其他；null=全部 */
    private Integer employerNature;

    /** 作废：0正常 1已作废；null=全部 */
    private Integer invalid;

    /** 状态：0待确认 1已确认 2已驳回；null=全部 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 关键字模糊匹配：学生姓名/学号；null=不限 */
    /** 业务字段：keyword */
    private String keyword;

    /**
     * 内部字段（前端勿传，Service 填充）：学生本人范围
     *
     * @ignore
     */
    /** 业务字段：userId */
    private Long userId;

    /**
     * 内部字段（前端勿传，Service 填充）：本院数据范围
     *
     * @ignore
     */
    /** 业务字段：collegeId */
    private Long collegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：本班数据范围
     *
     * @ignore
     */
    /** 业务字段：classIds */
    private List<Long> classIds;

    /** 页码，默认 1 */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数，默认 10，上限 100 */
    /** 业务字段：pageSize */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    /** 业务字段：offset */
    private Long offset;

    /** 学院筛选；null=全部 */
    /** 业务字段：filterCollegeId */
    private Long filterCollegeId;

    /** 班级筛选；null=全部 */
    /** 业务字段：filterClassId */
    private Long filterClassId;
}
