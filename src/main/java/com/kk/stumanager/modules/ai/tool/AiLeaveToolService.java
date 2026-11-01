package com.kk.stumanager.modules.ai.tool;

import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 请假查询工具（AI 只读，含数据范围与隐私白名单）。
 *
 * 【安全模型】
 *  1. 工具是后端函数，不是"让模型写 SQL"：模型只能提交 姓名/班级/状态/日期/条数 参数；
 *  2. SQL 在 Mapper 层只投影白名单列，手机号/身份证/住址/事由根本不查；
 *  3. 数据范围按角色换算（admin 全量 / 院长书记本院 / 辅导员本班 / 学生本人），
 *     空白范围一律按"查不到"处理，避免"空集合 = 全量"的老坑；
 *  4. 每次调用写审计日志（谁、查了什么、命中几行）。
 */
@Component
public class AiLeaveToolService {

    private static final Logger log = LoggerFactory.getLogger(AiLeaveToolService.class);

    public static final String TOOL_QUERY_LEAVES = "query_leave_records";

    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 20;

    /** 只接受 yyyy-MM-dd，避免把任意字符串拼进 SQL 条件 */
    private static final Pattern DATE_PATTERN = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

    private final AiLeaveQueryMapper leaveQueryMapper;
    private final SysUserService sysUserService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public AiLeaveToolService(AiLeaveQueryMapper leaveQueryMapper, SysUserService sysUserService) {
        this.leaveQueryMapper = leaveQueryMapper;
        this.sysUserService = sysUserService;
    }

    /** 提供给模型的工具清单（OpenAI function calling 结构） */
    public List<Map<String, Object>> definitions() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("studentName", Map.of(
                "type", "string",
                "description", "学生姓名，可模糊匹配；不填表示不限"));
        properties.put("className", Map.of(
                "type", "string",
                "description", "班级名称，可模糊匹配；不填表示不限"));
        properties.put("status", Map.of(
                "type", "integer",
                "description", "请假状态：0草稿 1审批中 3已批准 4已驳回 7已撤销；不填表示全部"));
        properties.put("startDate", Map.of(
                "type", "string",
                "description", "查询起始日期（含），格式 yyyy-MM-dd；问「今天/本周」时结合当前日期换算"));
        properties.put("endDate", Map.of(
                "type", "string",
                "description", "查询截止日期（含），格式 yyyy-MM-dd"));

        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("type", "object");
        parameters.put("properties", properties);
        parameters.put("required", List.of());

        Map<String, Object> function = new LinkedHashMap<>();
        function.put("name", TOOL_QUERY_LEAVES);
        function.put("description", "查询学生请假记录。只返回姓名、学号、班级、学院、请假类型、状态、起止时间、天数；"
                + "手机号、身份证、住址等隐私字段不在结果中，也不得在回答里编造。按当前登录人的数据范围过滤。");
        function.put("parameters", parameters);

        return List.of(Map.of("type", "function", "function", function));
    }

    /**
     * 执行工具。未知工具名返回明确错误，不抛异常打断对话。
     */
    public AiToolResult execute(String name, String argumentsJson, AiToolContext ctx) {
        if (!TOOL_QUERY_LEAVES.equals(name)) {
            return new AiToolResult("未知工具", "不支持的工具", "{\"error\":\"unsupported tool\"}");
        }
        Map<String, Object> args = parseArgs(argumentsJson);
        String studentName = text(args.get("studentName"));
        String className = text(args.get("className"));
        Integer status = status(args.get("status"));
        String startDate = date(args.get("startDate"));
        String endDate = date(args.get("endDate"));
        int limit = limit(args.get("limit"));

        Scope scope = resolveScope(ctx);
        if (scope.denied) {
            return new AiToolResult("查询请假记录", "无数据范围",
                    "{\"total\":0,\"records\":[],\"note\":\"当前账号没有可查询的请假范围\"}");
        }

        List<Map<String, Object>> rows = leaveQueryMapper.findLeaves(
                studentName, className, status, startDate, endDate,
                scope.allScope, scope.collegeId, scope.classIds, scope.studentId, limit);

        List<Map<String, Object>> safeRows = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            safeRows.add(sanitize(row));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", safeRows.size());
        result.put("records", safeRows);
        result.put("note", "结果已按数据范围过滤，且不含手机号/身份证等隐私字段");
        log.info("AI工具调用 userId={} tool={} studentName={} className={} status={} dateRange={}~{} rows={}",
                ctx.userId(), name, studentName, className, status, startDate, endDate, safeRows.size());

        return new AiToolResult("查询请假记录",
                safeRows.isEmpty() ? "未命中" : safeRows.size() + " 条",
                writeJson(result));
    }

    /** 兜底脱敏：即使有人日后往 SQL 里加了列，也不会把敏感字段带出去 */
    private Map<String, Object> sanitize(Map<String, Object> row) {
        Map<String, Object> safe = new LinkedHashMap<>();
        for (String key : List.of("studentName", "studentNo", "className", "collegeName",
                "leaveTypeText", "status", "startTime", "endTime", "days")) {
            if (row.containsKey(key)) {
                safe.put(key, row.get(key));
            }
        }
        return safe;
    }

    // ------------------------------------------------------------------
    // 数据范围：与请假审批列表同一口径（admin 全量 / 院长书记本院 / 辅导员本班 / 学生本人）
    // ------------------------------------------------------------------

    private record Scope(boolean denied, boolean allScope, Long collegeId, List<Long> classIds, Long studentId) {
    }

    private Scope resolveScope(AiToolContext ctx) {
        if (ctx.hasRole("admin")) {
            return new Scope(false, true, null, null, null);
        }
        if (ctx.hasRole("dean") || ctx.hasRole("secretary")) {
            SysUser me = sysUserService.findById(ctx.userId());
            Long collegeId = me == null ? null : me.getCollegeId();
            // 未配置学院 → 空范围（denied），绝不放行为"全部"
            return collegeId == null
                    ? new Scope(true, false, null, null, null)
                    : new Scope(false, false, collegeId, null, null);
        }
        if (ctx.hasRole("counselor")) {
            List<Long> classIds = leaveQueryMapper.findCounselorClassIds(ctx.userId());
            return classIds == null || classIds.isEmpty()
                    ? new Scope(true, false, null, null, null)
                    : new Scope(false, false, null, classIds, null);
        }
        // 学生 / 学生管理员：只能看本人
        Long studentId = leaveQueryMapper.findStudentIdByUserId(ctx.userId());
        return studentId == null
                ? new Scope(true, false, null, null, null)
                : new Scope(false, false, null, null, studentId);
    }

    // ------------------------------------------------------------------
    // 参数解析
    // ------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseArgs(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            log.warn("AI工具参数解析失败: {}", json);
            return Map.of();
        }
    }

    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private static Integer status(Object value) {
        if (value == null) {
            return null;
        }
        try {
            int code = Integer.parseInt(String.valueOf(value).trim());
            return code >= 0 && code <= 9 ? code : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 日期只接受 yyyy-MM-dd，非法值直接当未传（不拼进 SQL） */
    private static String date(Object value) {
        String text = text(value);
        if (text == null || !DATE_PATTERN.matcher(text).matches()) {
            return null;
        }
        return text;
    }

    private static int limit(Object value) {
        if (value == null) {
            return DEFAULT_LIMIT;
        }
        try {
            int parsed = Integer.parseInt(String.valueOf(value).trim());
            return Math.max(1, Math.min(MAX_LIMIT, parsed));
        } catch (NumberFormatException e) {
            return DEFAULT_LIMIT;
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{\"total\":0,\"records\":[]}";
        }
    }
}
