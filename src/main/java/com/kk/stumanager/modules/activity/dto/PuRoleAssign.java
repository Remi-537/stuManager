package com.kk.stumanager.modules.activity.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 活动开放档位配置入参（第 60 课，发布者/管理岗）。
 *
 * 覆盖式提交：一次把"本活动开放哪几档 + 各自覆盖分值"整体写清，
 * 后端先清空再插入（同一事务），避免"差量合并"写出半新半旧的口径。
 */
@Data
public class PuRoleAssign {

    /** 开放的档位列表（可空/空列表 = 本活动不开放任何档位，报名时不选角色） */
    /** 业务字段：roles */
    @Valid
    private List<Item> roles;

    /** 单个档位配置 */
    @Data
    public static class Item {

        /** 档位 ID（→act_pu_role.id） */
        /** 业务字段：puRoleId */
        @NotNull(message = "请选择 PU 档位")
        private Long puRoleId;

        /**
         * 本活动该档位的分值（可空 = 取档位默认值）。
         *
         * 范围与步进由 Service 校验（0~20，0.5 步进）；0 = 该档在本活动不计分。
         */
        /** 业务字段：puScore */
        private BigDecimal puScore;
    }
}
