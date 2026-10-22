package com.kk.stumanager.modules.activity.dto;

import lombok.Data;

/**
 * 报名名单分页查询条件
 *
 * 只能按活动查名单（activityId 必传），不允许"查全站所有报名"。
 */
@Data
public class SignupQuery {

    /** 活动 ID（必填，路径参数之外的查询条件） */
    /** 业务字段：activityId */
    private Long activityId;

    /** 学生姓名/学号模糊匹配（可空，不传不参与过滤） */
    /** 业务字段：keyword */
    private String keyword;

    /** 报名状态筛选（可空，1已报名 2已取消 3已签到） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1） */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    /** 业务字段：pageSize */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：偏移量 = (pageNum-1)*pageSize
     *
     * @ignore
     */
    /** 业务字段：offset */
    private Long offset;
}
