package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.kk.stumanager.modules.ai.dto.AiProviderSaveDTO;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.mapper.AiProviderMapper;
import com.kk.stumanager.modules.ai.service.impl.AiProviderServiceImpl;
import com.kk.stumanager.modules.ai.support.AiSecretCodec;

import org.junit.jupiter.api.Test;

class AiProviderUpdateTest {
    void checkUpdate(String kind, String replacement, String expected) {
        var mapper = mock(AiProviderMapper.class);
        var current = new AiProvider();
        current.setId(1L);
        current.setProviderCode("test");
        current.setProviderKind(kind);
        current.setApiKey("old-chat-key");
        current.setEmbeddingApiKey("old-embedding-key");
        when(mapper.findById(1L)).thenReturn(current);
        var dto = new AiProviderSaveDTO();
        dto.setProviderCode("test");
        dto.setProviderName("改名");
        dto.setProviderKind(kind);
        dto.setBaseUrl("https://example.invalid");
        dto.setApiType("CHAT_COMPLETIONS");
        dto.setChatModel("test");
        dto.setEmbeddingBaseUrl("https://example.invalid");
        dto.setEmbeddingModel("test");
        dto.setApiKey(replacement);
        dto.setEmbeddingApiKey(replacement);
        new AiProviderServiceImpl(mapper, new AiSecretCodec()).update(1L, dto);
        assertThat("CHAT".equals(kind) ? current.getApiKey() : current.getEmbeddingApiKey())
                .isEqualTo(expected);
        verify(mapper).update(current);
    }

    @Test
    void blankChatKeyPreservesOriginal() {
        for (String v : new String[] {null, "", "   "}) checkUpdate("CHAT", v, "old-chat-key");
    }

    @Test
    void blankEmbeddingKeyPreservesOriginal() {
        for (String v : new String[] {null, "", "   "})
            checkUpdate("EMBEDDING", v, "old-embedding-key");
    }

    @Test
    void explicitKeysStillReplaceOriginal() {
        checkUpdate("CHAT", "new-key", "new-key");
        checkUpdate("EMBEDDING", "new-key", "new-key");
    }
}
