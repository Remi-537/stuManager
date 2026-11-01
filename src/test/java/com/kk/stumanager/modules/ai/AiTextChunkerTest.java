package com.kk.stumanager.modules.ai;

import com.kk.stumanager.modules.ai.support.AiTextChunker;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 文本分块测试：块长受控、段落优先、超长段落硬切且带重叠。
 */
@DisplayName("知识库文本分块")
class AiTextChunkerTest {

    @Test
    @DisplayName("短段落合并为一块；空文本不产生块")
    void shortParagraphs() {
        List<String> chunks = AiTextChunker.split("第一条：申请需本人提交。\n\n第二条：辅导员初审。");
        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0)).contains("第一条").contains("第二条");

        assertThat(AiTextChunker.split("   \n\n  ")).isEmpty();
        assertThat(AiTextChunker.split(null)).isEmpty();
    }

    @Test
    @DisplayName("长文本按目标长度切分，单块不超过目标 + 重叠容忍")
    void longText() {
        String paragraph = "为规范学生资助工作，特制定本细则。".repeat(120); // ≈ 2040 字
        List<String> chunks = AiTextChunker.split(paragraph, 400, 50);

        assertThat(chunks).hasSizeGreaterThanOrEqualTo(4);
        for (String chunk : chunks) {
            assertThat(chunk.length()).isLessThanOrEqualTo(460);
            assertThat(chunk).doesNotStartWith(" ");
        }
    }

    @Test
    @DisplayName("重叠生效：相邻块在切口附近有公共内容")
    void overlapExists() {
        String text = "甲".repeat(600);
        List<String> chunks = AiTextChunker.split(text, 200, 40);
        assertThat(chunks).hasSizeGreaterThan(1);
        // 硬切纯重复字符时，后一块起点应回退 overlap 个字符 → 总覆盖长度 > 原文
        int total = chunks.stream().mapToInt(String::length).sum();
        assertThat(total).isGreaterThan(600);
    }
}
