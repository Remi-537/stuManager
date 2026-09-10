package com.kk.stumanager.module.party.dto;

import jakarta.validation.constraints.Size;

import lombok.Data;

/**
 * 党团流程推进入参
 *
 * <p>知识点（第 17 课）：推进入参只有一个业务字段 opinion（阶段意见），可空。
 * 目标阶段由路径上的档案 id 与 Service 的阶段机决定，不由请求体传。
 */
@Data
public class PartyAdvanceCreate {

    /** 阶段意见（可空；最长 500 个字符） */
    @Size(max = 500, message = "阶段意见最长 500 个字符")
    private String opinion;
}
