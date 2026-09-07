package com.kk.stumanager.module.disc.dto;

import lombok.Data;

@Data
public class DiscRemoveQuery {

    /** 学生姓名模糊 */
    private String keyword;

    /** 状态筛选：0待审批 1已批准 2已驳回（null=全部） */
    private Integer status;

    private Integer pageNum;

    private Integer pageSize;

    // ===== 以下为 Service 内部字段（数据权限范围条件）=====

    /** 学生本人范围（student 角色） */
    private Long userId;

    /** 学院范围（secretary 角色） */
    private Long collegeId;

    private Long offset;
}
