package com.kk.stumanager.modules.pu.support;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.activity.entity.ActCategory;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 截图识别提示词与结果解析。
 *
 * 【为什么把提示词写死在这里】识别格式与后端校验是同一份契约：
 * 提示词要求 1~9 全量输出、数字原样读取；解析器按同一口径兜底（缺失=0）。
 * 两者放在一起改，避免"提示词改了、解析没改"。
 */
public final class PuVisionPrompt {

    /**
     * 只返回 JSON，不做解释——视觉模型一旦夹带说明文字，JSON 解析就会失败。
     * detail=high 已由客户端设置，保证小字号分数能被读到。
     */
    public static final String RECOGNITION = """
            你是学生综合素质测评系统的截图识别助手。用户会给你一张“PU（第二课堂积分）”页面截图，
            页面通常包含：学年筛选（例如 2026-2027，或“全部”）、学生姓名、学号、PU 总分，
            以及 9 个类别的分值（可能以列表卡片/表格/环形图形式展示）。

            请逐字读取截图中的内容，只输出一个 JSON 对象，不要输出 Markdown 代码块，不要任何解释：
            {
              "academicYear": "截图中的学年文本；若为全部/累计视图输出 全部；无法识别输出 null",
              "studentName": "学生姓名；无法识别输出 null",
              "studentNo": "学号；无法识别输出 null",
              "totalScore": 数字或 null,
              "categories": [
                {"category": 1, "name": "文体艺术", "score": 数字},
                {"category": 2, "name": "学术创新", "score": 数字},
                {"category": 3, "name": "实习创业", "score": 数字},
                {"category": 4, "name": "道德修养", "score": 数字},
                {"category": 5, "name": "技能培训", "score": 数字},
                {"category": 6, "name": "身心发展", "score": 数字},
                {"category": 7, "name": "社会工作", "score": 数字},
                {"category": 8, "name": "志愿服务", "score": 数字},
                {"category": 9, "name": "其它", "score": 数字}
              ]
            }

            规则：
            1. 类别必须是 1~9 九项；截图中没有出现的类别按 0 输出。
            2. 只读取截图中实际出现的数值，不要猜测、不要换算、不要四舍五入。
            3. 看不清的数字输出 0，并在该类别 name 后原样保留截图文字，不要编造。
            4. totalScore 是页面上的 PU 总分（不是各类别之和的估算值）；看不清输出 null。
            5. 学号/姓名只在页面明确出现时输出，不要从其它信息推断。
            """;

    private PuVisionPrompt() {
    }

    /**
     * 解析模型输出（容忍 ```json 代码块与前后说明文字）。
     *
     * @param objectMapper Jackson 3 Mapper
     * @param raw          模型原始输出
     * @return 结构化结果
     */
    @SuppressWarnings("unchecked")
    public static PuVisionResult parse(ObjectMapper objectMapper, String raw) {
        String json = extractJson(raw);
        Map<String, Object> root;
        try {
            root = objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            throw new BusinessException("未能从截图中解析出有效数据，请上传清晰完整的 PU 页面截图");
        }
        PuVisionResult result = new PuVisionResult();
        result.setAcademicYear(textOf(root.get("academicYear")));
        result.setStudentName(textOf(root.get("studentName")));
        result.setStudentNo(textOf(root.get("studentNo")));
        result.setTotalScore(decimalOf(root.get("totalScore")));
        result.setCategories(parseCategories(root.get("categories")));
        return result;
    }

    /** 截取第一个 { 到最后一个 }，兼容模型输出代码块或句首说明。 */
    private static String extractJson(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException("识别结果为空，请稍后重试");
        }
        String value = raw.trim();
        int start = value.indexOf('{');
        int end = value.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new BusinessException("识别结果不是有效的 JSON，请稍后重试");
        }
        return value.substring(start, end + 1);
    }

    /** categories 既可能是数组，也可能是 {"1": 82, ...} 的对象形式，两种都接。 */
    @SuppressWarnings("unchecked")
    private static List<PuVisionResult.Category> parseCategories(Object value) {
        Map<Integer, PuVisionResult.Category> byCategory = new LinkedHashMap<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (!(item instanceof Map<?, ?> row)) {
                    continue;
                }
                Integer category = resolveCategory(row.get("category"), row.get("name"));
                if (category == null) {
                    continue;
                }
                PuVisionResult.Category entry = new PuVisionResult.Category();
                entry.setCategory(category);
                entry.setName(textOf(row.get("name")));
                entry.setScore(decimalOf(row.get("score")));
                byCategory.put(category, entry);
            }
        } else if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> item : map.entrySet()) {
                Integer category = resolveCategory(item.getKey(), null);
                if (category == null) {
                    continue;
                }
                PuVisionResult.Category entry = new PuVisionResult.Category();
                entry.setCategory(category);
                entry.setName(ActCategory.textOf(category));
                entry.setScore(item.getValue() instanceof Map<?, ?> detail
                        ? decimalOf(detail.get("score"))
                        : decimalOf(item.getValue()));
                byCategory.put(category, entry);
            }
        }
        return new java.util.ArrayList<>(byCategory.values());
    }

    /** 类别码优先；没有数字时按中文名反查。 */
    private static Integer resolveCategory(Object code, Object name) {
        Integer parsed = intOf(code);
        if (parsed != null && parsed >= 1 && parsed <= 9) {
            return parsed;
        }
        String text = textOf(name);
        if (text != null) {
            for (ActCategory category : ActCategory.values()) {
                if (category.getText().equals(text)) {
                    return category.getCode();
                }
            }
        }
        return null;
    }

    /** 数字/字符串 → BigDecimal；去逗号、去“分”，无法识别返回 null。 */
    private static BigDecimal decimalOf(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        String text = String.valueOf(value).trim()
                .replace(",", "")
                .replace("分", "")
                .trim();
        if (text.isEmpty() || "null".equalsIgnoreCase(text) || "undefined".equalsIgnoreCase(text)) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer intOf(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        String text = String.valueOf(value).trim();
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String textOf(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty() || "null".equalsIgnoreCase(text) || "undefined".equalsIgnoreCase(text)) {
            return null;
        }
        return text;
    }

    /** 学年文本归一化：提取 2026-2027；"全部/累计"返回 ALL；无法识别返回 null。 */
    public static String normalizeYear(String detected) {
        if (detected == null || detected.isBlank()) {
            return null;
        }
        String text = detected.trim();
        String lower = text.toLowerCase(Locale.ROOT);
        if (text.contains("全部") || text.contains("累计") || lower.contains("all")) {
            return "ALL";
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(\\d{4})\\s*[-—–~至]\\s*(\\d{4})")
                .matcher(text);
        if (matcher.find()) {
            return matcher.group(1) + "-" + matcher.group(2);
        }
        return null;
    }
}