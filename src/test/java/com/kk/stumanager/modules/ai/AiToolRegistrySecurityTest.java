package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.kk.stumanager.modules.ai.security.*;
import com.kk.stumanager.modules.ai.tool.*;

import org.junit.jupiter.api.*;

import java.util.*;

class AiToolRegistrySecurityTest {
    final AiCommonToolService common = mock(AiCommonToolService.class);
    final AiBusinessToolService business = mock(AiBusinessToolService.class);
    final AiAccessContextResolver access = mock(AiAccessContextResolver.class);
    final AiToolRegistry registry =
            new AiToolRegistry(common, business, access, new AiPayloadPolicy());
    final AiAccessContext student =
            new AiAccessContext(1L, Set.of("student"), Set.of(), null, List.of(), true);

    @BeforeEach
    void setup() {
        when(access.resolve(1L)).thenReturn(student);
        when(business.definitions(student)).thenReturn(List.of());
        when(common.definitions())
                .thenReturn(List.of(Map.of("function", Map.of("name", "web_search"))));
        when(common.execute(eq("web_search"), anyString()))
                .thenReturn(new AiToolResult("联网搜索", "完成", "{\"items\":[]}"));
    }

    @Test
    void studentCanSearchPublicTopicsWithoutPersonalKeywords() {
        assertThat(
                        registry.execute(
                                        "web_search",
                                        "{\"topic\":\"student_aid\",\"year\":2026}",
                                        student,
                                        false,
                                        "test")
                                .json())
                .doesNotContain("DENIED");
        verify(common).execute(eq("web_search"), contains("学生资助政策"));
    }

    @Test
    void arbitrarySearchTextAndBusinessConversationsAreBlocked() {
        assertThat(
                        registry.execute(
                                        "web_search",
                                        "{\"topic\":\"student_aid\",\"query\":\"张三手机号\"}",
                                        student,
                                        false,
                                        "test")
                                .json())
                .contains("DENIED_OR_INVALID");
        assertThat(
                        registry.execute(
                                        "web_search",
                                        "{\"topic\":\"student_aid\"}",
                                        student,
                                        true,
                                        "test")
                                .json())
                .contains("DENIED_OR_INVALID");
        verify(common, never()).execute(anyString(), anyString());
    }

    @Test
    void studentForgedBusinessToolNeverExecutes() {
        assertThat(
                        registry.execute(
                                        "query_student_basic",
                                        "{\"studentNo\":\"20260001\"}",
                                        student,
                                        false,
                                        "test")
                                .json())
                .contains("DENIED_OR_INVALID");
        verify(business, never()).execute(anyString(), anyMap(), any());
    }

    @Test
    void revocationIsCheckedAgain() {
        var revoked =
                new AiAccessContext(1L, Set.of("student"), Set.of("new"), null, List.of(), true);
        when(access.resolve(1L)).thenReturn(revoked);
        assertThat(
                        registry.execute(
                                        "web_search",
                                        "{\"topic\":\"student_aid\"}",
                                        student,
                                        false,
                                        "test")
                                .json())
                .contains("权限已变更");
        verify(common, never()).execute(anyString(), anyString());
    }

    @Test
    void publicQueriesAreFlexibleButMustHavePublicIntent() {
        assertThat(
                        registry.execute(
                                        "web_search",
                                        "{\"query\":\"2026大学生租房政策\"}",
                                        student,
                                        false,
                                        "test")
                                .json())
                .doesNotContain("DENIED_OR_INVALID");
        assertThat(
                        registry.execute(
                                        "web_search",
                                        "{\"query\":\"张三手机号码\"}",
                                        student,
                                        false,
                                        "test")
                                .json())
                .contains("DENIED_OR_INVALID");
        verify(common).execute(eq("web_search"), contains("2026大学生租房政策"));
    }
}
