package com.kk.stumanager.common.security.transport;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.Result;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 报文加密过滤器：解密 JSON 请求体、加密 JSON 响应体。
 *
 * 【位置】Servlet Filter，早于 DispatcherServlet 与 Sa-Token 拦截器：
 * 业务代码拿到的永远是明文 DTO，响应加密对 Controller 完全透明。
 *
 * 【明文白名单】以下请求不能加解密，否则功能直接坏掉：
 *   - /crypto/**            握手本身（客户端还没有会话密钥）
 *   - /auth/logout          旧客户端兼容；无敏感数据
 *   - /file/view/**         img/iframe 直接加载，浏览器不会带自定义头
 *   - /actuator/**、/error  健康检查与容器错误转发
 *   - /ai/chat/stream       SSE 流式响应，不能被整体缓冲
 *   - multipart 上传        请求体不是 JSON（按 Content-Type 自动放行）
 *   - Excel 导出/模板下载    响应是二进制文件（按路径后缀放行）
 *
 * 登录接口不在白名单：密码先经 RSA-OAEP 加密，整个登录报文再走 AES-GCM 会话，
 * 因此报文层看不到用户名与登录凭证；未登录客户端也能先建立 /crypto/** 会话。
 *
 * 【降级策略】enforce=false 时只加密"主动带了 X-Crypto-Session 的请求"，
 * 未带头的旧客户端继续明文；enforce=true 时无会话头的 JSON 请求一律 1003，
 * 可在小程序发布新版本前留出过渡期。
 */
@Slf4j
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 100)
@ConditionalOnProperty(prefix = "security.transport.crypto", name = "enabled", havingValue = "true")
public class TransportCryptoFilter extends OncePerRequestFilter {

    private static final int MAX_BODY_BYTES = 10 * 1024 * 1024;

    private static final List<String> PLAIN_PREFIXES = List.of(
            "/crypto/",
            "/actuator/",
            "/error",
            "/auth/logout",
            "/file/view/",
            "/file/upload",
            "/ai/chat/stream",
            "/ai/knowledge/upload",
            "/export/"
    );

    private static final List<String> PLAIN_SUFFIXES = List.of(
            "/export",
            "/import-template",
            "/template",
            "/download"
    );

    private final TransportCryptoService cryptoService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public TransportCryptoFilter(TransportCryptoService cryptoService) {
        this.cryptoService = cryptoService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = pathWithinApplication(request);
        if (shouldBypass(request, path)) {
            chain.doFilter(request, response);
            return;
        }

        if (!cryptoService.hasCryptoHeaders(request)) {
            if (cryptoService.isEnforce()) {
                writeError(response, ErrorCode.TRANSPORT_CRYPTO_REQUIRED);
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        TransportCryptoService.DecryptedRequest decrypted;
        try {
            decrypted = cryptoService.decrypt(request, readBody(request));
        } catch (BusinessException e) {
            log.warn("加密请求被拒绝: {} {} - {}", request.getMethod(), path, e.getMessage());
            writeError(response, e.getErrorCode(), ErrorCode.TRANSPORT_CRYPTO_INVALID.getMsg());
            return;
        }

        ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(response);
        try {
            chain.doFilter(new DecryptedRequestWrapper(request, decrypted.body()), responseWrapper);
        } finally {
            encryptAndCopy(responseWrapper, decrypted);
        }
    }

    private boolean shouldBypass(HttpServletRequest request, String path) {
        String method = request.getMethod();
        if ("OPTIONS".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)) {
            return true;
        }
        for (String prefix : PLAIN_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        for (String suffix : PLAIN_SUFFIXES) {
            if (path.endsWith(suffix)) {
                return true;
            }
        }
        String accept = request.getHeader("Accept");
        if (accept != null && accept.contains("text/event-stream")) {
            return true;
        }
        // multipart / 表单请求不是 JSON，无法套用报文加密；由 HTTPS 保证传输安全
        String contentType = request.getContentType();
        return contentType != null && !contentType.toLowerCase().contains("json");
    }

    private void encryptAndCopy(ContentCachingResponseWrapper response,
                                TransportCryptoService.DecryptedRequest decrypted) throws IOException {
        try {
            byte[] cached = response.getContentAsByteArray();
            String contentType = response.getContentType();
            int status = response.getStatus();
            boolean isJson = contentType != null && contentType.toLowerCase().contains("json");
            if (cached.length > 0 && isJson && status != HttpServletResponse.SC_NO_CONTENT
                    && status != HttpServletResponse.SC_NOT_MODIFIED) {
                byte[] cipher = cryptoService.encryptResponse(decrypted.key(), decrypted.aad(), cached);
                response.resetBuffer();
                response.setContentType("application/json;charset=UTF-8");
                response.setHeader(TransportCryptoService.HEADER_ENCRYPTED, "1");
                response.getOutputStream().write(cipher);
            }
        } catch (BusinessException e) {
            log.error("响应报文加密失败", e);
            response.resetBuffer();
            response.setStatus(HttpServletResponse.SC_OK);
            response.setContentType("application/json;charset=UTF-8");
            response.getOutputStream().write(errorJson(ErrorCode.ERROR, ErrorCode.TRANSPORT_CRYPTO_INVALID.getMsg()));
        } finally {
            response.copyBodyToResponse();
        }
    }

    private byte[] readBody(HttpServletRequest request) throws IOException {
        byte[] body = request.getInputStream().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            throw new BusinessException(ErrorCode.TRANSPORT_CRYPTO_INVALID, "请求体过大");
        }
        return body;
    }

    private void writeError(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        writeError(response, errorCode, errorCode.getMsg());
    }

    private void writeError(HttpServletResponse response, ErrorCode errorCode, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json;charset=UTF-8");
        response.getOutputStream().write(errorJson(errorCode, message));
    }

    private byte[] errorJson(ErrorCode errorCode) {
        return errorJson(errorCode, errorCode.getMsg());
    }

    private byte[] errorJson(ErrorCode errorCode, String message) {
        return objectMapper.writeValueAsBytes(Result.error(errorCode.getCode(), message));
    }

    /** 取 context-path 之后的路径（/api、/api-dev 与业务路由无关）。 */
    private static String pathWithinApplication(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath.isEmpty() || !uri.startsWith(contextPath)) {
            return uri;
        }
        String path = uri.substring(contextPath.length());
        return path.isEmpty() ? "/" : path;
    }

    /** 用解密后的明文替换原始请求体；Content-Length 同步为明文长度。 */
    private static final class DecryptedRequestWrapper extends HttpServletRequestWrapper {

        private final byte[] body;

        private DecryptedRequestWrapper(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream source = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return source.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener readListener) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public int read() {
                    return source.read();
                }

                @Override
                public int read(byte[] buffer, int offset, int length) {
                    return source.read(buffer, offset, length);
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }

        @Override
        public int getContentLength() {
            return body.length;
        }

        @Override
        public long getContentLengthLong() {
            return body.length;
        }
    }
}
