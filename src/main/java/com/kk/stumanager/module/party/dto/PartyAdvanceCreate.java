package com.kk.stumanager.module.party.dto;

import jakarta.validation.constraints.Size;

// ============================================================
// 第 17 课 · 流程推进入参（推进入参只这一个业务字段）
// ============================================================
import lombok.Data;

@Data
public class PartyAdvanceCreate {

    // 阶段意见（可空）
    @Size(max = 500, message = "阶段意见最长 500 个字符")
    private String opinion;
}
