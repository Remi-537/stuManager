package com.kk.stumanager.modules.ai.tool;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 工具注册表：把工具的定义、执行与展示名收口到一处。
 *
 * 当前只保留通用工具（当前时间 / 联网搜索）；新增工具时在这里登记即可，对话服务不用改。
 */
@Component
public class AiToolRegistry {

    private final AiCommonToolService commonToolService;

    public AiToolRegistry(AiCommonToolService commonToolService) {
        this.commonToolService = commonToolService;
    }

    /** 合并所有工具定义（联网搜索未配置 Key 时不会出现） */
    public List<Map<String, Object>> definitions() {
        return commonToolService.definitions();
    }

    /** 按名称分发；未知工具返回错误结果，不抛异常 */
    public AiToolResult execute(String name, String argumentsJson) {
        return commonToolService.execute(name, argumentsJson);
    }

    /** 工具名 → 界面展示名（前端直接显示，不维护映射表） */
    public static String labelOf(String name) {
        return switch (name) {
            case AiCommonToolService.TOOL_TIME -> "查询当前时间";
            case AiCommonToolService.TOOL_WEB_SEARCH -> "联网搜索";
            default -> name;
        };
    }
}
