package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;

import com.kk.stumanager.modules.ai.security.AiPayloadPolicy;

import org.junit.jupiter.api.Test;

import java.util.*;

class AiPayloadPolicyTest {
    final AiPayloadPolicy policy = new AiPayloadPolicy();

    @Test
    void freeTextAndIdentityArePreservedExactly() {
        String text =
                "电话号码13800138000，银行卡6222021234567890123，家庭地址北京市朝阳区幸福路8号。邮箱student@example.edu.cn";
        var data =
                Map.of(
                        "studentNo",
                        "13800138000",
                        "studentName",
                        "张三",
                        "reason",
                        text,
                        "description",
                        text.repeat(40));
        assertThat(policy.validatePayload(data)).isEqualTo(data);
    }

    @Test
    void structuredPrivateFieldsStillCannotEnterToolResults() {
        assertThatThrownBy(
                        () ->
                                policy.validatePayload(
                                        Map.of("records", List.of(Map.of("phone", "13800138000")))))
                .hasMessageContaining("禁止提供");
        assertThatThrownBy(() -> policy.validatePayload(Map.of("studentId", 77)))
                .hasMessageContaining("禁止提供");
    }

    @Test
    void publicSearchDoesNotRewriteKeywords() {
        assertThat(policy.publicSearchQuery("2026奖学金政策")).isEqualTo("2026奖学金政策");
        assertThatThrownBy(() -> policy.publicSearchQuery("张三手机号码")).hasMessageContaining("公开主题");
    }
}
