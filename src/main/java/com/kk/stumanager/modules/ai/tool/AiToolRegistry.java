package com.kk.stumanager.modules.ai.tool;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 工具注册表：把各工具服务的定义与执行收口到一处。
 *
 * 新增工具时只需：写一个 ToolService（提供 definitions + execute），在这里登记即可，
 * 对话服务不用改。
 */
@Component
public class AiToolRegistry {

    private final AiLeaveToolService leaveToolService;
    private final AiCommonToolService commonToolService;

    public AiToolRegistry(AiLeaveToolService leaveToolService, AiCommonToolService commonToolService) {
        this.leaveToolService = leaveToolService;
        this.commonToolService = commonToolService;
    }

    /** 合并所有工具定义（联网搜索未配置 Key 时不会出现） */
    public List<Map<String, Object>> definitions() {
        List<Map<String, Object>> tools = new ArrayList<>();
        tools.addAll(leaveToolService.definitions());
        tools.addAll(commonToolService.definitions());
        return tools;
    }

    /** 按名称分发；未知工具返回错误结果，不抛异常 */
    public AiToolResult execute(String name, String argumentsJson, AiToolContext ctx) {
        if (AiLeaveToolService.TOOL_QUERY_LEAVES.equals(name)) {
            return leaveToolService.execute(name, argumentsJson, ctx);
        }
        return commonToolService.execute(name, argumentsJson);
    }

    /** 工具名 → 界面展示名（前端直接显示，不维护映射表） */
    public static String labelOf(String name) {
        return switch (name) {
            case AiLeaveToolService.TOOL_QUERY_LEAVES -> "查询请假记录";
            case AiCommonToolService.TOOL_TIME -> "查询当前时间";
            case AiCommonToolService.TOOL_WEB_SEARCH -> "联网搜索";
            default -> name;
        };
    }
}
