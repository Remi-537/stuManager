package com.kk.stumanager.modules.party.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import lombok.Data;

/**
 * 发展材料审核入参
 *
 * pass=true 通过；pass=false 打回（此时 opinion 必填，打回会把所属阶段状态自动退回「进行中」，
 * 学生恢复可修改后重新提交）。
 */
@Data
public class PartyMaterialAuditCreate {

    /** 是否通过（必填）：true 通过 false 打回 */
    @NotNull(message = "请选择审核结果")
    private Boolean pass;

    /** 审核意见（打回时必填；最长 200 个字符） */
    @Size(max = 200, message = "审核意见最长 200 个字符")
    private String opinion;
}
