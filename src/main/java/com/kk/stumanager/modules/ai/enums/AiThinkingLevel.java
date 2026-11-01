package com.kk.stumanager.modules.ai.enums;

/**
 * 思考等级（thinking effort）。
 *
 * 【为什么单独建模】三家协议对"思考强度"的写法不同，而业务只关心四档：
 *  - 关闭（none）：不输出思维链，最快、最省 token；
 *  - 低（low）、高（high）、极高（max）：推理深度递增。
 *
 * 【各协议的落地写法】（以官方文档为准，2026-11 核对）
 *  - Chat Completions：`reasoning_effort` 传 low/high/max；关闭思考时另传 `thinking.type=disabled`。
 *  - Responses：`reasoning.effort` 传 none/low/high/max（none 即关闭）。
 *  - DashScope：`enable_thinking` 布尔 + `thinking_budget` 预算（本枚举给出建议值）。
 */
public enum AiThinkingLevel {

    NONE("none", "关闭思考", 0),
    LOW("low", "低强度", 1024),
    HIGH("high", "高强度", 4096),
    MAX("max", "极高强度", 8192);

    /** 对外编码（前端与数据库都用这个字符串） */
    private final String code;

    /** 中文展示名 */
    private final String label;

    /** DashScope 的 thinking_budget 建议值（token）；0 表示关闭 */
    private final int budget;

    AiThinkingLevel(String code, String label, int budget) {
        this.code = code;
        this.label = label;
        this.budget = budget;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public int getBudget() {
        return budget;
    }

    /**
     * 宽松解析，兼容官方文档里的别名：
     * minimal→LOW、medium→HIGH、xhigh→HIGH、ultra→MAX（与 DeepSeek 官方映射表一致）。
     */
    public static AiThinkingLevel of(String raw) {
        if (raw == null || raw.isBlank()) {
            return HIGH; // 官方默认 effort = high
        }
        String value = raw.trim().toLowerCase();
        return switch (value) {
            case "none", "disabled", "off" -> NONE;
            case "low", "minimal" -> LOW;
            case "high", "medium", "xhigh" -> HIGH;
            case "max", "ultra" -> MAX;
            default -> HIGH;
        };
    }
}
