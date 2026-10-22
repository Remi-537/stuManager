package com.kk.stumanager.modules.aid.dto;

import lombok.Data;

import java.util.List;

/**
 * 困难认定分页查询条件
 *
 * 对应接口：GET /aid/difficulty/page（困难认定分页，dean/书记本院、辅导员本班、学生本人可见）。
 */
@Data
public class AidDifficultyApplyQuery {

    /** 学生姓名模糊匹配（可空，null 或空串不参与过滤） */
    /** 业务字段：keyword */
    private String keyword;

    /** 困难认定状态筛选（可空，null=全部；0待评议 1待学院审核 2已认定 3未通过） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1） */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    /** 业务字段：pageSize */
    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件）=====

    /**
     * 内部字段（前端勿传，Service 填充）：学生本人数据范围
     *
     * @ignore
     */
    /** 业务字段：userId */
    private Long userId;

    /**
     * 内部字段（前端勿传，Service 填充）：学院数据范围
     *
     * @ignore
     */
    /** 业务字段：collegeId */
    private Long collegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：班级数据范围
     *
     * @ignore
     */
    /** 业务字段：classIds */
    private List<Long> classIds;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    /** 业务字段：offset */
    private Long offset;

    // ===== 前端筛选条件（与数据范围字段分开命名） =====

    /** 学院筛选（可空，null=不限） */
    /** 业务字段：filterCollegeId */
    private Long filterCollegeId;

    /** 班级筛选（可空，null=不限） */
    /** 业务字段：filterClassId */
    private Long filterClassId;
}
