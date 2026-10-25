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
    /** 业务字段：keyword */
    private String keyword;

    /** 活动类别筛选（可空，1文体艺术 2学术创新 3实习创业 4道德修养 5技能培训 6身心发展 7社会工作 8志愿服务 9其它） */
    /** 业务字段：category */
    private Integer category;

    /** 状态筛选（可空，0草稿 1报名中 2报名结束 3进行中 4已结束 5已取消） */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 学年筛选（可空 = 全部学年；如 2026-2027） */
    /** 业务字段：academicYear */
    private String academicYear;

    /** 页码（可空，默认 1，取值 ≥1） */
    /** 业务字段：pageNum */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    /** 业务字段：pageSize */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：只查学生可见的活动（排除草稿与已取消）
     *
     * @ignore
     */
    /** 业务字段：studentVisibleOnly */
    private Boolean studentVisibleOnly;

    /**
     * 内部字段（前端勿传，Service 填充）：按学生档案 ID 过滤（"我的报名"接口）
     *
     * @ignore
     */
    /** 学生档案ID */
    private Long studentId;

    /**
     * 内部字段（前端勿传，Service 填充）：按发布人过滤（club_leader 只能看到自己发布的草稿）。
     *
     * @ignore
     */
    /** 业务字段：publisherId */
    private Long publisherId;

    /**
     * 内部字段（前端勿传，Service 填充）：本院活动池数据范围（第43课院级收口；admin 不填=全量，拿不到学院时落 -1 恒不匹配）
     *
     * @ignore
     */
    /** 业务字段：filterCollegeId */
    private Long filterCollegeId;

    /**
     * 内部字段（前端勿传，Service 填充）：偏移量 = (pageNum-1)*pageSize
     *
     * @ignore
     */
    /** 业务字段：offset */
    private Long offset;
}
