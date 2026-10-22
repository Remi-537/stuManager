package com.kk.stumanager.modules.activity.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 活动开放的 PU 档位响应模型（第 60 课）。
 *
 * 同时服务于两个场景：
 *   ① 发布者配置页：改"开放哪几档 + 本活动覆盖分值"；
 *   ② 学生报名弹窗：展示"以该身份报名能拿多少分"，学生据此选角色。
 * 因此必须带 `puScore`（**生效分值**，已按"活动覆盖 → 档位默认"回落），而不是只回默认值。
 */
@Data
public class ActivityPuRoleVO {

    /** 档位 ID（act_pu_role.id） */
    /** 业务字段：puRoleId */
    private Long puRoleId;

    /** 角色编码 */
    /** 业务字段：roleCode */
    private String roleCode;

    /** 角色名称（观众/参赛者/志愿者/组织者） */
    /** 业务字段：roleName */
    private String roleName;

    /** 档位默认分值（管理员配置值） */
    /** 业务字段：defaultPu */
    private BigDecimal defaultPu;

    /** 本活动生效分值（活动覆盖值优先，未覆盖取默认值） */
    /** 业务字段：puScore */
    private BigDecimal puScore;

    /** 是否被本活动覆盖过分值（true=发布者单独设过，前端可加"已自定义"标记） */
    /** 业务字段：overridden */
    private Boolean overridden;

    /** 显示排序 */
    /** 显示顺序 */
    private Integer sort;
}
