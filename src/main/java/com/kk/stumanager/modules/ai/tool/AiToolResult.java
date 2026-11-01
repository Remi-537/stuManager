package com.kk.stumanager.modules.ai.tool;

/**
 * 工具执行结果。
 *
 * @param label   界面展示名（查询请假记录 / 查询当前时间 / 联网搜索）
 * @param summary 一行摘要（如 "3 条" / "2026-11-01 星期日"）
 * @param json    回喂给模型的 JSON（务必只含允许暴露的字段）
 */
public record AiToolResult(String label, String summary, String json) {
}
