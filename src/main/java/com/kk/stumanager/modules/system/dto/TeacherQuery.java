package com.kk.stumanager.modules.system.dto;

import lombok.Data;

/**
 * 教师分页查询条件
 *
 * GET 查询参数自动绑定（@ModelAttribute），用于教师管理列表与导出。
 * 字段均可选：null 或空串 = 不限制。scopeCollegeId/scopeSelfId 为内部数据范围参数，前端传了也无效。
 */
@Data
public class TeacherQuery {

    /** 关键字（可空）：登录账号 / 真实姓名 / 工号 模糊匹配 */
    private String keyword;

    /** 角色筛选（可空）：dean 院长 / secretary 学工书记 / counselor 辅导员 */
    private String roleCode;

    /** 学院筛选（可空）：前端下拉选中的学院 ID（不会被数据范围覆盖，与数据范围取交集） */
    private Long filterCollegeId;

    /** 账号状态筛选（可空）：0正常 1停用 */
    private Integer status;

    /** 页码（可空，默认 1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，上限 100） */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    private Long offset;

    /**
     * 内部字段（前端勿传，Service 按登录人角色填充）：本院范围（sys_user.college_id）
     *
     * @ignore
     */
    private Long scopeCollegeId;

    /**
     * 内部字段（前端勿传，Service 按登录人角色填充）：仅本人范围（sys_user.id）
     *
     * @ignore
     */
    private Long scopeSelfId;
}