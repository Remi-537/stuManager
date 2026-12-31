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

    @Test
    void publicSearchDistinguishesUnclearTopicsFromPersonalData() {
        assertThat(policy.publicSearchQuery("今天黄金的新闻")).isEqualTo("今天黄金的新闻");
        assertThatThrownBy(() -> policy.publicSearchQuery("黄金现货价格"))
                .hasMessageContaining("未识别到明确的公开主题")
                .hasMessageNotContaining("个人");
        assertThatThrownBy(() -> policy.publicSearchQuery("查找张三的手机号"))
                .hasMessageContaining("个人身份或联系方式");
    }
    @Test void publicDisciplineAndLeavePoliciesAreNotIndividualLookups() {
        assertThat(policy.publicSearchQuery("高校学生处分申诉规定")).isEqualTo("高校学生处分申诉规定");
        assertThat(policy.publicSearchQuery("查询学生请假管理制度")).isEqualTo("查询学生请假管理制度");
        assertThat(policy.publicSearchQuery("学生处分\n申诉政策")).isEqualTo("学生处分 申诉政策");
    }
    @Test void newlinesDoNotBypassIndividualSearchRestriction() {
        for(String value:List.of("高校政策\n张三手机号","高校政策\r\n张三联系方式","高校政策\t张三家庭地址"))
            assertThatThrownBy(()->policy.publicSearchQuery(value)).hasMessageContaining("公开主题");
    }
}
