package com.kk.stumanager.modules.activity.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 活动参与身份配置入参（第 60 课，发布者/管理岗）。
 *
 * 覆盖式提交：一次把"本活动有哪些身份 + 各自分值"整体写清，
 * 后端先清空再写入（同一事务），避免"差量合并"写出半新半旧的口径。
 *
 * 身份名称由发布者自定义：新建身份不传 puRoleId；沿用已有身份才传。
 * 如果传了全局模板的 puRoleId 但改了名称，后端会自动派生一份本活动专属身份，
 * 不会改到其他活动（全局模板由管理员统一维护）。
 */
@Data
public class PuRoleAssign {

    /** 参与身份列表（可空/空列表 = 本活动不区分身份，报名时不选） */
    /** 业务字段：roles */
    @Valid
    private List<Item> roles;

    /** 单个参与身份配置 */
    @Data
    public static class Item {

        /**
         * 已有身份 ID（可空）。
         *
         * 空 = 新建本活动专属身份；非空时必须是全局模板或本活动自己的身份。
         */
        /** 业务字段：puRoleId */
        private Long puRoleId;

        /** 身份名称（必填，≤30 字；同一活动内不可重名） */
        /** 业务字段：roleName */
        @NotBlank(message = "请填写参与身份名称")
        @Size(max = 30, message = "参与身份名称最长 30 字")
        private String roleName;

        /**
         * 本活动该身份的分值（可空 = 已有身份取默认值；新建身份按 0 分）。
         *
         * 范围与步进由 Service 校验（0~20，0.5 步进）；0 = 该身份在本活动不计分。
         */
        /** 业务字段：puScore */
        private BigDecimal puScore;
    }
}
