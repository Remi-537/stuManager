package com.kk.stumanager.common.aspect;

import com.kk.stumanager.modules.ai.dto.AiProviderSaveDTO;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.system.entity.SysOperLog;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.mockito.ArgumentCaptor;
import com.kk.stumanager.modules.system.dto.ChangePassword;
import com.kk.stumanager.modules.system.mapper.SysUserMapper;
import com.kk.stumanager.modules.system.service.SysOperLogService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OperationLogAspectTest {
    private final SysOperLogService logs = mock(SysOperLogService.class);
    private final OperationLogAspect aspect = new OperationLogAspect(
            logs, mock(SysUserMapper.class), new ObjectMapper());

    @Test
    void redactsOldAndNewPasswordsIncludingEscapedCharacters() {
        ChangePassword dto = new ChangePassword();
        dto.setOldPassword("old-SECRET-\"-\\-tail");
        dto.setNewPassword("new-SECRET-\"-\\-tail");
        String json = aspect.toParamsJson(new Object[]{dto});
        assertThat(json).contains("oldPassword", "newPassword", "******")
                .doesNotContain("SECRET", "tail");
    }

    @Test
    void redactsBothModelKeysButPreservesNonSensitiveConfiguration() {
        AiProviderSaveDTO dto = new AiProviderSaveDTO();
        dto.setApiKey("chat-PRIVATE-\"-tail");
        dto.setEmbeddingApiKey("embedding-PRIVATE");
        dto.setProviderName("测试模型");
        String json = aspect.toParamsJson(new Object[]{dto});
        assertThat(json).contains("测试模型", "apiKey", "embeddingApiKey", "******")
                .doesNotContain("PRIVATE", "tail");
    }

    @Test
    void recursivelyRedactsArraysAndAlternateFieldNames() {
        Object nested = Map.of("rows", List.of(Map.of(
                "API_KEY", "key-SECRET", "new_password", "pw-SECRET",
                "id_card", "id-SECRET", "phone", "phone-SECRET",
                "token", "token-SECRET", "name", "safe-name")));
        String json = aspect.toParamsJson(new Object[]{null, nested});
        assertThat(json).contains("safe-name", "******").doesNotContain("SECRET");
        // 脱敏不得改动原始业务对象。
        assertThat(nested.toString()).contains("key-SECRET");
    }

    @Test
    void serializationFailureDoesNotExposeExceptionMessageOrInput() {
        assertThat(aspect.toParamsJson(new Object[]{new BrokenInput()}))
                .isEqualTo("[参数序列化失败，内容已省略]");
    }

    @Test
    void successfulInvocationPersistsOnlyRedactedParameters() throws Throwable {
        assertLoggedParameters(false);
    }

    @Test
    void failedInvocationAlsoPersistsOnlyRedactedParameters() throws Throwable {
        assertLoggedParameters(true);
    }

    private void assertLoggedParameters(boolean fail) throws Throwable {
        ChangePassword dto = new ChangePassword();
        dto.setOldPassword("old-SECRET");
        dto.setNewPassword("new-SECRET");
        ProceedingJoinPoint join = mock(ProceedingJoinPoint.class);
        Signature signature = mock(Signature.class);
        when(signature.getName()).thenReturn("changePassword");
        when(join.getSignature()).thenReturn(signature);
        when(join.getTarget()).thenReturn(this);
        when(join.getArgs()).thenReturn(new Object[]{dto});
        OperationLog operation = mock(OperationLog.class);
        when(operation.module()).thenReturn("认证");
        when(operation.action()).thenReturn("修改密码");
        if (fail) {
            when(join.proceed()).thenThrow(new BusinessException("验证失败"));
            assertThatThrownBy(() -> aspect.around(join, operation))
                    .isInstanceOf(BusinessException.class);
        } else {
            when(join.proceed()).thenReturn("ok");
            assertThat(aspect.around(join, operation)).isEqualTo("ok");
        }
        ArgumentCaptor<SysOperLog> row = ArgumentCaptor.forClass(SysOperLog.class);
        verify(logs).saveLog(row.capture());
        assertThat(row.getValue().getParams()).contains("******").doesNotContain("SECRET");
        assertThat(row.getValue().getResult()).isEqualTo(fail ? 0 : 1);
    }

    public static class BrokenInput {
        public String getValue() {
            throw new IllegalStateException("SECRET-IN-EXCEPTION");
        }
    }
}
