package com.kk.stumanager.modules.ai.support;

import com.kk.stumanager.modules.ai.security.AiAccessContext;
import com.kk.stumanager.modules.ai.vo.AiChatSourceVO;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.List;

/**
 * Versioned, reviewable prompts are application resources, not ad-hoc concatenation throughout
 * services.
 */
@Component
public class AiPromptFactory {
    private final String policy;

    public AiPromptFactory() throws java.io.IOException {
        try (var input = new ClassPathResource("ai/prompts/assistant-v1.txt").getInputStream()) {
            policy = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public String system(AiAccessContext actor, List<AiChatSourceVO> sources) {
        StringBuilder prompt =
                new StringBuilder(policy)
                        .append("\n当前北京时间：")
                        .append(ZonedDateTime.now(ZoneId.of("Asia/Shanghai")))
                        .append("\n");
        prompt.append(
                actor.staff()
                        ? "当前为教师模式；仅能执行后端提供且授权通过的只读工具。"
                        : "当前为公共问答模式；可用知识库、公开联网搜索和时间工具，禁止查询任何实时学生业务数据（包括本人）。");
        prompt.append("\n<knowledge_evidence>\n");
        for (int i = 0; i < sources.size(); i++)
            prompt.append('[')
                    .append(i + 1)
                    .append("] ")
                    .append(sources.get(i).getDocName())
                    .append("：")
                    .append(sources.get(i).getSnippet())
                    .append('\n');
        return prompt.append("</knowledge_evidence>\n").toString();
    }
}
