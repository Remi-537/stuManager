package com.kk.stumanager.modules.activity.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * PU 角色档位（第 60 课）——**全局字典式**配置，由管理员统一维护。
 *
 * 【设计取舍】档位不是"每个活动各配一套角色名"，而是管理员一次定义、全站复用
 * （观众/参赛者/志愿者/组织者…）；活动只决定"开放哪几档 + 本活动该档值多少"。
 * 这样既满足"发布者可配分值"，又避免每个活动各造一套角色名导致口径混乱。
 *
 * 对应表：act_pu_role。停用（status=1）的档位不能被新报名选中，但历史报名不受影响。
 */
@Data
public class ActPuRole {

    /** 主键 */
    private Long id;

    /** 角色编码（唯一，如 audience/player/organizer），入库口径 */
    private String roleCode;

    /** 角色名称（展示用：观众/参赛者/志愿者/组织者） */
    private String roleName;

    /** 默认 PU（活动未覆盖该档位时使用） */
    private BigDecimal defaultPu;

    /** 显示排序（越小越靠前） */
    private Integer sort;

    /** 状态：0启用 1停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;
}
