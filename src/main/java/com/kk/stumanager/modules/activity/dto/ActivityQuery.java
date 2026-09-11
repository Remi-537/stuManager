package com.kk.stumanager.modules.activity.dto;

import lombok.Data;

/**
 * 活动分页查询条件
 *
 * 同一份条件支持两个接口：活动列表（管理视角/学生视角）与"我的报名"（多一个内部字段 studentId）。
 */
@Data
public class ActivityQuery {

    /** 标题模糊匹配（可空，不传不参与过滤） */
    private String keyword;

    /** 活动类别筛选（可空，1文体 2学术 3志愿 4社团 5其他） */
    private Integer category;

    /** 状态筛选（可空，0草稿 1报名中 2报名结束 3进行中 4已结束 5已取消） */
    private Integer status;

    /** 页码（可空，默认 1，取值 ≥1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：只查学生可见的活动（排除草稿与已取消）
     *
     * @ignore
     */
    private Boolean studentVisibleOnly;

    /**
     * 内部字段（前端勿传，Service 填充）：按学生档案 ID 过滤（"我的报名"接口）
     *
     * @ignore
     */
    private Long studentId;

    /**
     * 内部字段（前端勿传，Service 填充）：本院活动池数据范围（第43课院级收口；admin 不填=全量，拿不到学院时落 -1 恒不匹配）
     *
     * @ignore
     */
    private Long filterCollegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：偏移量 = (pageNum-1)*pageSize
     *
     * @ignore
     */
    private Long offset;
}
