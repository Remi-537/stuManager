package com.kk.stumanager.modules.system.dto;

import lombok.Data;

/**
 * 系统用户分页查询条件
 *
 * GET 查询参数自动绑定（@ModelAttribute），用于用户分页列表接口。
 *
 * 字段均可选：null 或空串 = 不限制。
 */
@Data
public class SysUserQuery {

    /** 关键字（可空=不限制）：登录账号 / 真实姓名 / 业务编号（学号、工号）模糊匹配 */
    private String keyword;

    /** 用户身份筛选：1教师/管理岗 2学生（可空=全部） */
    private Integer userType;

    /** 状态筛选：0正常 1停用（可空=全部） */
    private Integer status;

    /** 删除状态筛选：0正常 1已删除（可空=全部；不传时默认只查未删除） */
    private Integer deleted;

    /** 页码（可空，默认 1，取值 ≥1） */
    private Integer pageNum;

    /** 每页条数（可空，默认 10，取值 1~100） */
    private Integer pageSize;

    /**
     * 内部字段（前端勿传，Service 填充）：分页偏移量
     *
     * @ignore
     */
    private Long offset;
}