package com.kk.stumanager.modules.activity.entity;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 活动开放的 PU 角色档位（第 60 课）。
 *
 * 一条记录 = "本活动允许以该身份报名"。学生在报名时必须从中选一个（不选不给报名），
 * 计分时按 signup.pu_role_id 对应的**生效分值**定格快照（活动覆盖值 → 档位默认值 → 活动兜底单值）。
 *
 * 对应表：act_activity_pu_role，唯一键 uk_activity_role(activity_id, pu_role_id)。
 */
@Data
public class ActActivityPuRole {

    /** 主键 */
    private Long id;

    /** 活动 ID（act_activity.id） */
    private Long activityId;

    /** 档位 ID（act_pu_role.id） */
    private Long puRoleId;

    /** 本活动该档位的分值；NULL = 取档位默认值（管理员配置的 default_pu） */
    private BigDecimal puScore;
}
