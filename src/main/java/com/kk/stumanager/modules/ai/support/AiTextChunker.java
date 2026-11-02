package com.kk.stumanager.modules.ai.support;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 文本分块器（纯函数，便于单测）。
 *
 * 【切分策略】按段落聚合到目标长度，超长段落按句读硬切并保留重叠：
 *  - 目标长度 400 字：太大则检索噪声高，太小则语义不完整；
 *  - 重叠 50 字：避免答案正好落在切口处被截断；
 *  - 段落边界优先：规章条文按"条/款"分块，命中后引用更自然；
 *  - 上下文化：传入文档名后，每块前缀「【文档名 · 章节标题】」，
 *    解决"由班主任审批"这类脱离主语的片段语义缺失问题。
 */
public final class AiTextChunker {

    /** 默认目标长度（字符） */
    public static final int DEFAULT_SIZE = 400;

    /** 默认重叠长度（字符） */
    public static final int DEFAULT_OVERLAP = 50;

    /** 章节标题：第X章/第X节/第X条、一、、（一）、Markdown 标题 */
    private static final Pattern HEADING = Pattern.compile(
            "^(?:#{1,4}\\s*)?(?:第[一二三四五六七八九十百零\\d]+[章节条]|[一二三四五六七八九十]+、|（[一二三四五六七八九十]+）).*");

    /** 章节标题最长保留字符数，防止整段正文被当成标题 */
    private static final int MAX_HEADING_LENGTH = 50;

    private AiTextChunker() {
    }

    public static List<String> split(String text) {
        return split(text, DEFAULT_SIZE, DEFAULT_OVERLAP, null);
    }

    /**
     * 上下文化分块：每块前缀 {@code 【文档名 · 章节标题】}。
     *
     * @param docName 文档名，可为空；为空时保持原样
     */
    public static List<String> split(String text, String docName) {
        return split(text, DEFAULT_SIZE, DEFAULT_OVERLAP, docName);
    }

    /**
     * @param size    每块目标字符数（含重叠）
     * @param overlap 相邻块重叠字符数（必须小于 size）
     */
    public static List<String> split(String text, int size, int overlap) {
        return split(text, size, overlap, null);
    }

    public static List<String> split(String text, int size, int overlap, String docName) {
        List<String> chunks = new ArrayList<>();
        if (text == null) {
            return chunks;
        }
        int target = Math.max(80, size);
        int lap = Math.max(0, Math.min(overlap, target / 2));
        String context = docName == null || docName.isBlank() ? null : docName.trim();

        // 统一换行并压掉多余空行，避免把版面空白也算进正文
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n')
                .replaceAll("[\\t\\x0B\\f]", " ")
                .replaceAll("\n{3,}", "\n\n")
                .trim();
        if (normalized.isEmpty()) {
            return chunks;
        }

        String[] paragraphs = normalized.split("\n\n");
        StringBuilder buffer = new StringBuilder();
        String section = "";
        for (String paragraph : paragraphs) {
            String para = paragraph.trim();
            if (para.isEmpty()) {
                continue;
            }
            String heading = headingOf(para);
            if (heading != null) {
                section = heading;
            }
            if (para.length() > target) {
                // 先冲掉已积累的内容，再对超长段落做硬切
                flush(buffer, chunks, context, section);
                for (String piece : hardSplit(para, target, lap)) {
                    chunks.add(withContext(piece, context, section));
                }
                continue;
            }
            if (buffer.length() + para.length() + 1 > target) {
                flush(buffer, chunks, context, section);
            }
            if (!buffer.isEmpty()) {
                buffer.append('\n');
            }
            buffer.append(para);
        }
        flush(buffer, chunks, context, section);
        return chunks;
    }

    private static void flush(StringBuilder buffer, List<String> chunks, String docName, String section) {
        String value = buffer.toString().trim();
        if (!value.isEmpty()) {
            chunks.add(withContext(value, docName, section));
        }
        buffer.setLength(0);
    }

    /** 给块加"文档名 · 章节"前缀；文档名为空时不加，保持纯文本行为 */
    private static String withContext(String body, String docName, String section) {
        if (docName == null) {
            return body;
        }
        String title = section == null || section.isBlank() ? docName : docName + " · " + section;
        return "【" + title + "】\n" + body;
    }

    /** 判断并规范化章节标题；不是标题返回 null */
    private static String headingOf(String paragraph) {
        String line = paragraph.lines().findFirst().orElse("").trim();
        if (line.isEmpty() || line.length() > MAX_HEADING_LENGTH) {
            return null;
        }
        if (!HEADING.matcher(line).matches()) {
            return null;
        }
        return line.replaceFirst("^#{1,4}\\s*", "").trim();
    }

    /** 超长段落硬切：按句号/问号/换行优先，找不到就按长度切，并保留重叠 */
    private static List<String> hardSplit(String paragraph, int target, int overlap) {
        List<String> pieces = new ArrayList<>();
        int start = 0;
        while (start < paragraph.length()) {
            int end = Math.min(paragraph.length(), start + target);
            if (end < paragraph.length()) {
                int boundary = lastBoundary(paragraph, start, end);
                if (boundary > start + target / 2) {
                    end = boundary;
                }
            }
            String piece = paragraph.substring(start, end).trim();
            if (!piece.isEmpty()) {
                pieces.add(piece);
            }
            if (end >= paragraph.length()) {
                break;
            }
            start = Math.max(start + 1, end - overlap);
        }
        return pieces;
    }

    /** 在 [start, end) 内找最后一个句读边界，返回边界后一位 */
    private static int lastBoundary(String text, int start, int end) {
        for (int i = end - 1; i > start; i--) {
            char c = text.charAt(i);
            if (c == '。' || c == '；' || c == '！' || c == '？' || c == '\n' || c == '.' || c == ';') {
                return i + 1;
            }
        }
        return -1;
    }
}
