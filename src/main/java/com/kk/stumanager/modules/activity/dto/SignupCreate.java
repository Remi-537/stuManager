package com.kk.stumanager.modules.activity.dto;

import lombok.Data;

/**
 * 活动报名入参（第 60 课）。
 *
 * 【为什么要选角色】PU 按身份分档（观众 0.5 / 参赛者 1.0 / 组织者 2.0…），
 * 因此报名时必须声明"我以什么身份参加"。活动开放了档位则**必选一个**；
 * 未开放档位的历史/兜底活动可不传，按活动兜底单值计分。
 */
@Data
public class SignupCreate {

    /** 报名身份档位（→act_pu_role.id；活动开放了档位时必填） */
    /** 业务字段：puRoleId */
    private Long puRoleId;
}
