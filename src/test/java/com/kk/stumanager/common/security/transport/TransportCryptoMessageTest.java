package com.kk.stumanager.common.security.transport;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.exception.GlobalExceptionHandler;
import com.kk.stumanager.common.result.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class TransportCryptoMessageTest {
    private static final String MESSAGE = "后台服务异常，请联系辅导员";
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void cryptoCodesAndPublicExceptionsUseUnifiedMessageWithoutChangingCodes() {
        var handler = new GlobalExceptionHandler();
        for (ErrorCode code : List.of(ErrorCode.TRANSPORT_CRYPTO_REQUIRED,
                ErrorCode.TRANSPORT_CRYPTO_SESSION_EXPIRED, ErrorCode.TRANSPORT_CRYPTO_INVALID,
                ErrorCode.TRANSPORT_CRYPTO_KEY_MISMATCH)) {
            assertThat(code.getMsg()).isEqualTo(MESSAGE);
            var exception = new BusinessException(code, "内部校验原因");
            var result = handler.handleBusiness(exception);
            assertThat(result.getCode()).isEqualTo(code.getCode());
            assertThat(result.getMsg()).isEqualTo(MESSAGE);
            assertThat(exception.getMessage()).isEqualTo("内部校验原因");
        }
        assertThat(handler.handleBusiness(new BusinessException("请先选择学生")).getMsg())
                .isEqualTo("请先选择学生");
    }

    @Test
    void filterDoesNotExposeInternalDecryptFailure() throws Exception {
        for (ErrorCode code : List.of(ErrorCode.TRANSPORT_CRYPTO_INVALID, ErrorCode.ERROR)) {
            var crypto = mock(TransportCryptoService.class);
            when(crypto.hasCryptoHeaders(any())).thenReturn(true);
            when(crypto.decrypt(any(), any())).thenThrow(new BusinessException(code, "内部密文校验原因"));
            var response = new MockHttpServletResponse();
            new TransportCryptoFilter(crypto).doFilter(request(), response, (req, res) -> {
                throw new AssertionError("加密校验失败不应进入业务处理");
            });
            Map<?, ?> result = json.readValue(response.getContentAsByteArray(), Map.class);
            assertThat(result.get("code")).isEqualTo(code.getCode());
            assertThat(result.get("msg")).isEqualTo(MESSAGE);
        }
    }

    @Test
    void responseEncryptionFailureUsesSameMessageAndKeepsServerErrorCode() throws Exception {
        var crypto = mock(TransportCryptoService.class);
        when(crypto.hasCryptoHeaders(any())).thenReturn(true);
        when(crypto.decrypt(any(), any())).thenReturn(new TransportCryptoService.DecryptedRequest("session", new byte[32], "aad", new byte[0]));
        when(crypto.encryptResponse(any(), any(), any())).thenThrow(new BusinessException(ErrorCode.ERROR, "内部响应加密原因"));
        var response = new MockHttpServletResponse();
        new TransportCryptoFilter(crypto).doFilter(request(), response, (req, res) -> {
            res.setContentType("application/json");
            res.getWriter().write("{\"code\":200}");
        });
        Map<?, ?> result = json.readValue(response.getContentAsByteArray(), Map.class);
        assertThat(result.get("code")).isEqualTo(500);
        assertThat(result.get("msg")).isEqualTo(MESSAGE);
    }

    @Test
    void sessionStorageFailureKeepsDetailsInLogsButUsesUnifiedPublicMessage() {
        var redis = mock(StringRedisTemplate.class);
        when(redis.opsForValue()).thenThrow(new RedisConnectionFailureException("测试连接异常"));
        var store = new RedisTransportSessionStore(redis);
        assertThatThrownBy(() -> store.save("session", new byte[32], 60)).hasMessage(MESSAGE);
        assertThatThrownBy(() -> store.find("session", 60)).hasMessage(MESSAGE);
        assertThatThrownBy(() -> store.registerNonce("session", "nonce", 60)).hasMessage(MESSAGE);
    }

    private MockHttpServletRequest request() {
        var request = new MockHttpServletRequest("POST", "/students");
        request.setContentType("application/json");
        return request;
    }
}
