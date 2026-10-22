package com.kk.stumanager.modules.org.dto;

import lombok.Data;

import java.util.List;

/**
 * 入社/任职申请分页查询条件
 *
 * 同一份条件服务三个视角：我的申请（按申请人）、组织管理身份待审（按所管组织）、院级待审（按本院）。
 */
@Data
public class OrgMemberApplyQuery {

    /** 申请类型筛选（可空，1入社 2任职） */
    /** 业务字段：applyType */
    private Integer applyType;

    /** 状态筛选（可空，0待审批 1通过 2驳回；不传=全部） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1） */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    /** 业务字段：pageSize */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：按申请人过滤（"我的申请"）
     *
     * @ignore
     */
    /** 业务字段：applicantStudentId */
    private Long applicantStudentId;

    /**
     * 内部字段（前端勿传，Service 填充）：按所管组织过滤（组织管理身份的待审列表；空范围落 [-1]）
     *
     * @ignore
     */
    /** 业务字段：unitIds */
    private List<Long> unitIds;

    /**
     * 内部字段（前端勿传，Service 填充）：数据范围——本院 ID（院级待审列表用，admin 不填=全量）
     *
     * @ignore
     */
    /** 业务字段：collegeId */
    private Long collegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：偏移量 = (pageNum-1)*pageSize
     *
     * @ignore
     */
    /** 业务字段：offset */
    private Long offset;
}
