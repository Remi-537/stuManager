package com.kk.stumanager.modules.ai.tool;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.ai.security.AiAccessContext;
import com.kk.stumanager.modules.ai.security.AiAccessContextResolver;
import com.kk.stumanager.modules.ai.security.AiPayloadPolicy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import tools.jackson.databind.ObjectMapper;

import java.util.*;

/** All model-requested tools pass through this server-authorized dispatcher. */
@Component
public class AiToolRegistry {
    private static final Logger log = LoggerFactory.getLogger(AiToolRegistry.class);
    // Search terms are constructed on the server: student names/reasons cannot become search
    // keywords.
    public static final Map<String, String> PUBLIC_TOPICS =
            Map.ofEntries(
                    Map.entry("education_policy", "教育部 高等学校 学生管理 政策"),
                    Map.entry("scholarship_policy", "教育部 国家奖学金 评审管理办法"),
                    Map.entry("student_aid", "教育部 国家助学金 学生资助政策"),
                    Map.entry("leave_policy", "高等学校 学生 请假管理 制度"),
                    Map.entry("discipline_policy", "普通高等学校学生管理规定 纪律处分 申诉"),
                    Map.entry("assessment_policy", "高校 综合素质测评 管理办法"),
                    Map.entry("employment_policy", "高校毕业生 就业 创业 政策"),
                    Map.entry("enlistment_policy", "大学生 征兵 入伍 优惠政策"),
                    Map.entry("exam_information", "教育部 考试 招生 通知"),
                    Map.entry("campus_safety", "高校 校园安全 防诈骗 指南"),
                    Map.entry("education_news", "教育部 高等教育 新闻"),
                    Map.entry("study_skills", "大学生 学习方法 时间管理 指南"),
                    Map.entry("programming_learning", "编程 学习 官方文档 教程"),
                    Map.entry("science_news", "科学 技术 研究 新闻"));

    @org.springframework.beans.factory.annotation.Value(
            "${app.ai.assistant.business-tools-enabled:true}")
    private boolean businessToolsEnabled = true;

    private final AiCommonToolService common;
    private final AiBusinessToolService business;
    private final AiAccessContextResolver access;
    private final AiPayloadPolicy payloadPolicy;
    private final ObjectMapper json = new ObjectMapper();

    public AiToolRegistry(
            AiCommonToolService common,
            AiBusinessToolService business,
            AiAccessContextResolver access,
            AiPayloadPolicy payloadPolicy) {
        this.common = common;
        this.business = business;
        this.access = access;
        this.payloadPolicy = payloadPolicy;
    }

    public List<Map<String, Object>> definitions(
            AiAccessContext actor, boolean businessConversation) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (var definition : common.definitions()) {
            String name = String.valueOf(((Map<?, ?>) definition.get("function")).get("name"));
            if (name.equals(AiCommonToolService.TOOL_WEB_SEARCH)) {
                if (!businessConversation) result.add(searchDefinition());
            } else result.add(definition);
        }
        if (businessToolsEnabled) result.addAll(business.definitions(actor));
        return result;
    }

    public Set<String> verifiedInputNumbers(String question, AiAccessContext actor) {
        return businessToolsEnabled
                ? business.verifiedInputNumbers(question, refresh(actor))
                : Set.of();
    }

    public AiAccessContext refresh(AiAccessContext expected) {
        AiAccessContext current = access.resolve(expected.userId());
        if (!current.authorizationVersion().equals(expected.authorizationVersion()))
            throw new BusinessException("权限已变更，请重新发起对话");
        return current;
    }

    public AiToolResult execute(
            String name,
            String argumentsJson,
            AiAccessContext expected,
            boolean businessConversation,
            String requestId) {
        long started = System.nanoTime();
        String outcome = "FAILED";
        try {
            AiAccessContext actor = refresh(expected);
            boolean exposed =
                    definitions(actor, businessConversation).stream()
                            .anyMatch(
                                    d -> name.equals(((Map<?, ?>) d.get("function")).get("name")));
            if (!exposed) throw new BusinessException("该工具当前不可用或未授权");
            if (argumentsJson == null || argumentsJson.length() > 4096)
                throw new BusinessException("工具参数过大或无效");
            Object parsed = json.readValue(argumentsJson, Object.class);
            if (!(parsed instanceof Map<?, ?> raw)) throw new BusinessException("工具参数必须为对象");
            @SuppressWarnings("unchecked")
            Map<String, Object> args = (Map<String, Object>) raw;
            Map<String, Object> displayArguments = new LinkedHashMap<>();
            AiToolResult result;
            if (isBusiness(name)) {
                result = business.execute(name, args, actor);
                args.forEach((key, value) -> {
                    if (value != null) {
                        displayArguments.put(key, switch (key) {
                            case "from", "to", "status", "page", "academicYear", "type", "kind" -> value;
                            default -> "已隐藏";
                        });
                    }
                });
            } else if (AiCommonToolService.TOOL_TIME.equals(name)) {
                if (!args.isEmpty()) throw new BusinessException("时间工具不接受参数");
                result = common.execute(name, "{}");
            } else if (AiCommonToolService.TOOL_WEB_SEARCH.equals(name)) {
                if (businessConversation) throw new BusinessException("当前会话包含业务查询，请新建对话检索公开资料");
                if (!Set.of("topic", "query", "year").containsAll(args.keySet())
                        || (args.containsKey("topic") == args.containsKey("query")))
                    throw new BusinessException("公开搜索参数无效");
                String query;
                if (args.containsKey("topic")) {
                    Object topic = args.get("topic");
                    query = topic instanceof String ? PUBLIC_TOPICS.get(topic) : null;
                    if (query == null) throw new BusinessException("公开搜索主题无效");
                } else {
                    Object requested = args.get("query");
                    if (!(requested instanceof String text))
                        throw new BusinessException("公开搜索关键词无效");
                    query = payloadPolicy.publicSearchQuery(text);
                }
                if (args.containsKey("year")) {
                    Object year = args.get("year");
                    if (!(year instanceof Number) || !year.toString().matches("20[0-9]{2}|2100"))
                        throw new BusinessException("搜索年份无效");
                    query += " " + year;
                }
                // Public terms are fixed templates, never model-generated personal text.
                result = common.execute(name, json.writeValueAsString(Map.of("query", query)));
                displayArguments.put("query", query);
                result =
                        new AiToolResult(
                                result.label(),
                                result.summary(),
                                json.writeValueAsString(
                                        payloadPolicy.validatePayload(
                                                json.readValue(result.json(), Object.class))));
            } else throw new BusinessException("不支持或未授权的工具");
            Map<?, ?> payload = json.readValue(result.json(), Map.class);
            if (payload.containsKey("error")) {
                outcome = "UPSTREAM_FAILED";
                return new AiToolResult(
                        result.label(),
                        result.summary(),
                        json.writeValueAsString(
                                Map.of(
                                        "status",
                                        "QUERY_FAILED",
                                        "message",
                                        String.valueOf(payload.get("error")))));
            }
            outcome = "SUCCESS";
            return new AiToolResult(result.label(), result.summary(), result.json(), displayArguments);
        } catch (BusinessException e) {
            outcome = "DENIED_OR_INVALID";
            return new AiToolResult(
                    labelOf(name),
                    e.getMessage(),
                    json.writeValueAsString(
                            Map.of("status", "DENIED_OR_INVALID", "message", e.getMessage())));
        } catch (Exception e) {
            // No arguments, response bodies, names, descriptions or exception text in the audit
            // log.
            return new AiToolResult(
                    labelOf(name),
                    "查询失败",
                    "{\"status\":\"QUERY_FAILED\",\"message\":\"查询服务暂不可用，不能视为无记录\"}");
        } finally {
            log.info(
                    "AI_TOOL_AUDIT request={} actor={} tool={} outcome={} elapsedMs={}",
                    requestId,
                    expected.userId(),
                    isBusiness(name)
                                    || AiCommonToolService.TOOL_TIME.equals(name)
                                    || AiCommonToolService.TOOL_WEB_SEARCH.equals(name)
                            ? name
                            : "UNKNOWN",
                    outcome,
                    (System.nanoTime() - started) / 1_000_000);
        }
    }

    public static boolean isBusiness(String name) {
        return AiBusinessToolService.LABELS.containsKey(name);
    }

    public static String labelOf(String name) {
        if (AiCommonToolService.TOOL_TIME.equals(name)) return "查询当前时间";
        if (AiCommonToolService.TOOL_WEB_SEARCH.equals(name)) return "联网搜索";
        return AiBusinessToolService.LABELS.getOrDefault(name, "未知工具");
    }

    private Map<String, Object> searchDefinition() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put(
                "topic", Map.of("type", "string", "enum", new TreeSet<>(PUBLIC_TOPICS.keySet())));
        properties.put(
                "query",
                Map.of(
                        "type",
                        "string",
                        "maxLength",
                        180,
                        "description",
                        "公开主题关键词；不含姓名、联系方式、住址或学生业务信息"));
        properties.put("year", Map.of("type", "integer", "minimum", 2000, "maximum", 2100));
        return Map.of(
                "type",
                "function",
                "function",
                Map.of(
                        "name",
                        AiCommonToolService.TOOL_WEB_SEARCH,
                        "description",
                        "检索公开网页资料。query为经过隐私检查的公开关键词，或选择预设topic；二者必须且只能提供一个，可附year。不得搜索学生或个人信息。业务会话禁止搜索。外校制度不能当成本校制度。",
                        "parameters",
                        Map.of(
                                "type",
                                "object",
                                "additionalProperties",
                                false,
                                "properties",
                                properties,
                                "required",
                                List.of())));
    }
}
