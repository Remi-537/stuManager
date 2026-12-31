package com.kk.stumanager.modules.ai.tool;

import java.util.Map;

/**
 * 工具执行结果。
 *
 * @param label   界面展示名（查询当前时间 / 联网搜索）
 * @param summary 一行摘要（如 "3 条" / "2026-11-01 星期日"）
 * @param json    回喂给模型的 JSON（务必只含允许暴露的字段）
 * @param displayArguments 经过筛选、可在聊天卡片展示的调用参数
 */
public record AiToolResult(String label, String summary, String json, Map<String, Object> displayArguments) {
    public AiToolResult(String label, String summary, String json) {
        this(label, summary, json, Map.of());
    }
}
