package com.kk.stumanager.modules.org.dto;

import lombok.Data;

/**
 * 组织申请分页查询条件
 *
 * 同一份条件服务两个接口：我的申请（按申请人过滤）与待我审批（按本院过滤）。
 */
@Data
public class OrgApplyQuery {

    /** 申请类型筛选（可空，1成立 2解散） */
    private Integer applyType;

    /** 状态筛选（可空，0待审批 1通过 2驳回 3撤回；不传=全部） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：按申请人过滤（"我的申请"接口）
     *
     * @ignore
     */
    private Long applicantStudentId;

    /**
     * 内部字段（前端勿传，Service 填充）：数据范围——本院 ID（审批列表用，admin 不填=全量）
     *
     * @ignore
     */
    private Long collegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：偏移量 = (pageNum-1)*pageSize
     *
     * @ignore
     */
    private Long offset;
}
