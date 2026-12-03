package com.kk.stumanager.modules.ai;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.enums.AiApiType;
import com.kk.stumanager.modules.ai.service.AiChatAttachmentService;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import com.kk.stumanager.modules.ai.support.AiSecretCodec;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockMultipartFile;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AiChatAttachmentServiceTest {
    HttpServer server;
    AiChatAttachmentService service;
    AiProvider provider;
    final List<String> uploads = new CopyOnWriteArrayList<>();
    final BlockingQueue<String> deletes = new LinkedBlockingQueue<>();
    final AtomicInteger sequence = new AtomicInteger();
    final AtomicInteger deleted = new AtomicInteger();
    int status = 200;
    String response;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/files", exchange -> {
            if ("DELETE".equals(exchange.getRequestMethod())) {
                deletes.add(exchange.getRequestURI().getPath());
                deleted.incrementAndGet();
                exchange.sendResponseHeaders(200, -1);
            } else {
                assertThat(exchange.getRequestHeaders().getFirst("Authorization")).isEqualTo("Bearer test-key");
                uploads.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                String body = response == null ? "{\"id\":\"file-api-" + sequence.incrementAndGet() + "\"}" : response;
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
        server.start();
        provider = new AiProvider();
        provider.setId(7L);
        provider.setApiType("CHAT_COMPLETIONS");
        provider.setChatModel("deepseek-flash");
        provider.setApiKey("test-key");
        provider.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        AiProviderService providers = mock(AiProviderService.class);
        when(providers.requireUsable(any())).thenReturn(provider);
        service = new AiChatAttachmentService(providers, new AiSecretCodec());
    }

    @AfterEach
    void stop() throws Exception {
        if (service != null) service.shutdown();
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (deleted.get() < sequence.get() && System.nanoTime() < deadline) Thread.sleep(10);
            assertThat(deleted.get()).isEqualTo(sequence.get());
        } finally {
            if (server != null) server.stop(0);
        }
    }

    AiChatAttachmentService.Uploaded upload(long owner, String name) {
        return service.upload(owner, 7L, new MockMultipartFile("file", name, "application/octet-stream", "测试附件".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void uploadUsesOfficialPurposesAndExpiryBeforeFile() {
        for (String name : List.of("成绩.xlsx", "成绩.xls", "说明.md", "说明.doc", "说明.docx", "报告.pdf", "图片.png")) upload(1L + uploads.size(), name);
        for (int index = 0; index < uploads.size(); index++) {
            String body = uploads.get(index);
            assertThat(body).contains(index >= 3 && index <= 5 ? "rich_layout_recognition" : "user_data");
            assertThat(body.indexOf("name=\"purpose\"")).isLessThan(body.indexOf("name=\"file\""));
            assertThat(body).contains("expires_after[anchor]", "created_at", "expires_after[seconds]", "3600");
        }
    }

    @Test
    void reusesFilesAcrossRoundsUntilRemovedOrConversationReleased() throws Exception {
        var uploaded = upload(1L, "报告.pdf");
        assertThat(uploaded.id()).doesNotStartWith("file-api-");
        var files = service.bind(1L, "session-1", provider, List.of(uploaded.id()));
        assertThat(service.userMessage(AiApiType.CHAT_COMPLETIONS, "分析附件", files).get("content"))
                .isEqualTo(List.of(Map.of("type", "text", "text", "分析附件"),
                        Map.of("type", "file", "file_id", "file-api-1")));
        assertThat(service.bind(1L, "session-1", provider, List.of(uploaded.id()))).isEqualTo(files);
        assertThat(service.bind(1L, "session-1", provider, List.of())).isEqualTo(files);
        assertThat(uploads).hasSize(1);
        assertThat(deletes).isEmpty();
        assertThatThrownBy(() -> service.bind(1L, "session-2", provider, List.of(uploaded.id())))
                .hasMessageContaining("其他会话");
        service.remove(1L, uploaded.id());
        assertThat(deletes.poll(3, TimeUnit.SECONDS)).isEqualTo("/files/file-api-1");
        assertThat(service.bind(1L, "session-1", provider, List.of())).isEmpty();
        assertThatThrownBy(() -> service.bind(1L, "session-1", provider, List.of(uploaded.id()))).hasMessageContaining("已失效");
        var next = upload(1L, "补充.md");
        service.bind(1L, "session-1", provider, List.of(next.id()));
        service.releaseConversation(2L, "session-1");
        assertThat(deletes).isEmpty();
        service.releaseConversation(1L, "session-1");
        assertThat(deletes.poll(3, TimeUnit.SECONDS)).isEqualTo("/files/file-api-2");
    }

    @Test
    void rejectsOtherUserAndChangedModelWithoutDiscardingFiles() {
        var uploaded = upload(1L, "说明.md");
        assertThatThrownBy(() -> service.bind(2L, "session-1", provider, List.of(uploaded.id()))).hasMessageContaining("不属于");
        assertThatThrownBy(() -> service.remove(2L, uploaded.id())).hasMessageContaining("无权");
        provider.setApiKey("changed-key");
        assertThatThrownBy(() -> service.bind(1L, "session-1", provider, List.of(uploaded.id()))).hasMessageContaining("配置已变更");
        provider.setApiKey("test-key");
        var files = service.bind(1L, "session-1", provider, List.of(uploaded.id()));
        assertThat(files).hasSize(1);
        service.releaseConversation(1L, "session-1");
    }

    @Test
    void validatesWholeBatchBeforeBindingAndRejectsDuplicates() {
        var uploaded = upload(1L, "说明.md");
        assertThatThrownBy(() -> service.bind(1L, "session-1", provider, List.of(uploaded.id(), "missing"))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.bind(1L, "session-1", provider, List.of(uploaded.id(), uploaded.id()))).hasMessageContaining("重复");
        var files = service.bind(1L, "session-1", provider, List.of(uploaded.id()));
        assertThat(files).hasSize(1);
        service.releaseConversation(1L, "session-1");
    }

    @Test
    void responsesUsesDifferentContentBlocksForImagesAndDocuments() {
        var document = upload(1L, "文档.pdf");
        var image = upload(1L, "截图.png");
        var files = service.bind(1L, "session-1", provider, List.of(document.id(), image.id()));
        assertThat(service.userMessage(AiApiType.RESPONSES, "分析", files).get("content"))
                .isEqualTo(List.of(Map.of("type", "input_text", "text", "分析"),
                        Map.of("type", "input_file", "file_id", "file-api-1"),
                        Map.of("type", "input_image", "file_id", "file-api-2")));
        service.releaseConversation(1L, "session-1");
    }

    @Test
    void failedUploadIsNotMistakenForSuccessAndDoesNotConsumeQuota() {
        status = 429;
        response = "{\"error\":\"上游服务内部信息\"}";
        for (int index = 0; index < 6; index++)
            assertThatThrownBy(() -> upload(1L, "说明.md")).hasMessageContaining("请求过多").hasMessageNotContaining("内部信息");
        status = 200;
        response = "{\"object\":\"file\"}";
        assertThatThrownBy(() -> upload(1L, "说明.md")).hasMessageContaining("有效文件标识");
        response = "null";
        assertThatThrownBy(() -> upload(1L, "说明.md")).hasMessageContaining("有效文件标识");
        response = "<html>临时错误页面</html>";
        assertThatThrownBy(() -> upload(1L, "说明.md")).hasMessageContaining("响应格式异常");
        response = null;
        assertThat(upload(1L, "说明.md").id()).isNotBlank();
    }

    @SuppressWarnings("unchecked")
    Map<String, AiChatAttachmentService.Attachment> storedFiles() {
        return (Map<String, AiChatAttachmentService.Attachment>) org.springframework.test.util.ReflectionTestUtils.getField(service, "files");
    }

    void expireFile(String id, boolean remote) {
        var item = storedFiles().get(id);
        storedFiles().put(id, new AiChatAttachmentService.Attachment(item.id(), item.owner(), item.providerId(),
                item.baseUrl(), item.apiKey(), item.model(), item.remoteId(), item.name(), item.image(), item.conversationId(),
                remote ? item.expiresAt() : 0, remote ? 0 : item.remoteExpiresAt()));
    }

    @Test
    void expiredUnusedFileIsDeletedButActiveSessionFileSurvivesPendingTtl() throws Exception {
        var unused = upload(1L, "报告.pdf");
        expireFile(unused.id(), false);
        assertThatThrownBy(() -> service.bind(1L, "session-1", provider, List.of(unused.id()))).hasMessageContaining("已失效");
        service.expire();
        assertThat(deletes.poll(3, TimeUnit.SECONDS)).isEqualTo("/files/file-api-1");
        var active = upload(1L, "表格.xlsx");
        service.bind(1L, "session-1", provider, List.of(active.id()));
        expireFile(active.id(), false);
        service.expire();
        assertThat(service.bind(1L, "session-1", provider, List.of())).hasSize(1);
        assertThat(deletes).isEmpty();
    }

    @Test
    void remoteExpiryIsReportedInsteadOfSilentlyDroppingSessionFiles() {
        var uploaded = upload(1L, "报告.pdf");
        service.bind(1L, "session-1", provider, List.of(uploaded.id()));
        expireFile(uploaded.id(), true);
        service.expire();
        assertThatThrownBy(() -> service.bind(1L, "session-1", provider, List.of()))
                .hasMessageContaining("已失效");
        assertThat(storedFiles()).containsKey(uploaded.id());
    }

    @Test
    void sessionFileLimitIncludesExistingFilesAndDoesNotPartiallyBindNewOnes() {
        List<String> ids = new ArrayList<>();
        for (int index = 0; index < 5; index++) ids.add(upload(1L, "说明.md").id());
        service.bind(1L, "session-1", provider, ids);
        var extra = upload(1L, "补充.md");
        assertThatThrownBy(() -> service.bind(1L, "session-1", provider, List.of(extra.id())))
                .hasMessageContaining("最多使用 5 个");
        assertThat(storedFiles().get(extra.id()).conversationId()).isNull();
        assertThat(service.bind(1L, "session-1", provider, List.of())).hasSize(5);
    }

    @Test
    void limitsPendingFilesAndRemovalReleasesQuota() throws Exception {
        var first = upload(1L, "说明.md");
        for (int index = 0; index < 4; index++) upload(1L, "说明.md");
        assertThatThrownBy(() -> upload(1L, "说明.md")).hasMessageContaining("5 个待用附件");
        service.remove(1L, first.id());
        assertThat(deletes.poll(3, TimeUnit.SECONDS)).isEqualTo("/files/file-api-1");
        assertThat(upload(1L, "说明.md").id()).isNotBlank();
    }

    @Test
    void validatesSizeFormatAndProtocolWithoutModelNameWhitelist() {
        assertThatThrownBy(() -> upload(1L, "程序.exe")).hasMessageContaining("支持 Excel");
        assertThatThrownBy(() -> service.upload(1L, 7L, new MockMultipartFile("file", "empty.md", "text/plain", new byte[0])))
                .hasMessageContaining("不能为空");
        assertThatThrownBy(() -> service.upload(1L, 7L, new MockMultipartFile("file", "large.md", "text/plain", new byte[10 * 1024 * 1024 + 1])))
                .hasMessageContaining("10MB");
        assertThat(uploads).isEmpty();
        provider.setChatModel("current-vision-model");
        assertThat(service.bind(1L, "session-1", provider, List.of())).isEmpty();
        assertThat(upload(1L, "说明.md").id()).isNotBlank();
        provider.setApiType("DASHSCOPE");
        assertThatThrownBy(() -> upload(1L, "说明.md")).hasMessageContaining("兼容接口");
    }
}
