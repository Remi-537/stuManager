package com.kk.stumanager.modules.activity.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * PU 角色档位（第 60 课）——全局模板 + 活动专属身份两种作用域。
 *
 * 【设计取舍】`activity_id = NULL` 的是管理员维护的全局模板（观众/参赛者/志愿者/组织者…），
 * 活动可直接复用；发布者在活动里改名时，后端派生一份 `activity_id = 本活动` 的专属身份，
 * 不影响其他活动。这样既有全局口径，又允许每个活动自定义身份名称与分值。
 *
 * 对应表：act_pu_role。停用（status=1）的全局档位不能被新报名选中，但历史报名不受影响。
 */
@Data
public class ActPuRole {

    /** 主键 */
    private Long id;

    /** 归属活动：NULL = 全局模板；非空 = 该活动专属身份 */
    private Long activityId;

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
