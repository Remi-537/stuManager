package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import com.kk.stumanager.modules.ai.support.AiSecretCodec;
import com.kk.stumanager.modules.ai.tool.AiCommonToolService;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.*;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

class AiSearchResponseTest {
    HttpServer server;
    AiCommonToolService service;
    String response;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/v1/tools/search",
                exchange -> {
                    exchange.getRequestBody().readAllBytes();
                    byte[] body = response.getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(200, body.length);
                    exchange.getResponseBody().write(body);
                    exchange.close();
                });
        server.start();
        var providers = mock(AiProviderService.class);
        var provider = new AiProvider();
        provider.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        provider.setApiKey("test-key");
        when(providers.requireDefault()).thenReturn(provider);
        service = new AiCommonToolService(true, 5, 3000, providers, new AiSecretCodec());
    }

    @AfterEach
    void close() {
        server.stop(0);
    }

    @Test
    void successfulEmptySearchRemainsEmptyNotFailed() {
        response = "{\"results\":[]}";
        var result = service.execute("web_search", "{\"query\":\"高校政策\"}");
        assertThat(result.summary()).isEqualTo("无结果");
        assertThat(result.json()).doesNotContain("error");
    }

    @Test
    void malformedAndIncompatibleResponsesAreFailuresNotNoResults() {
        for (String body :
                new String[] {
                    "not json",
                    "{}",
                    "{\"results\":{}}",
                    "{\"results\":[null]}",
                    "{\"results\":[17]}",
                    "{\"results\":[{\"message\":\"failure\"}]}",
                    "{\"error\":\"service failure\"}"
                }) {
            response = body;
            var result = service.execute("web_search", "{\"query\":\"高校政策\"}");
            assertThat(result.summary()).isEqualTo("搜索失败");
            assertThat(result.json()).contains("error");
        }
    }

    @Test
    void successfulResultsStillParse() {
        response =
                "{\"results\":[{\"title\":\"制度\",\"url\":\"https://example.invalid\",\"summary\":\"公开政策\"}]}";
        assertThat(service.execute("web_search", "{\"query\":\"高校政策\"}").json())
                .contains("公开政策", "https://example.invalid");
    }
}
