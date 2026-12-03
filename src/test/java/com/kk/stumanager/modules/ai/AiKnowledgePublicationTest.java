package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.kk.stumanager.modules.ai.entity.*;
import com.kk.stumanager.modules.ai.mapper.*;
import com.kk.stumanager.modules.ai.service.AiKnowledgePublicationService;
import com.kk.stumanager.modules.ai.vo.AiChatSourceVO;

import org.junit.jupiter.api.Test;

import java.util.*;

class AiKnowledgePublicationTest {
    final AiKnowledgeDocMapper docs = mock(AiKnowledgeDocMapper.class);
    final AiKnowledgeChunkMapper chunks = mock(AiKnowledgeChunkMapper.class);
    final AiKnowledgePublicationService service = new AiKnowledgePublicationService(docs, chunks);

    @Test
    void unpublishedSourcesNeverReachChat() {
        var a = new AiChatSourceVO();
        a.setDocId(1L);
        var b = new AiChatSourceVO();
        b.setDocId(2L);
        when(docs.publishedIds(List.of(1L, 2L))).thenReturn(List.of(2L));
        assertThat(service.publicSources(List.of(a, b))).containsExactly(b);
    }

    @Test
    void publicationDoesNotDetectOrRewriteText() {
        var doc = new AiKnowledgeDoc();
        doc.setStatus(2);
        doc.setDocName("制度");
        when(docs.findById(1L)).thenReturn(doc);
        var chunk = new AiKnowledgeChunk();
        chunk.setContent("联系电话13800138000");
        when(chunks.findByDocId(1L)).thenReturn(List.of(chunk));
        when(docs.updatePublication(1L, 1)).thenReturn(1);
        service.publish(1L, true);
        assertThat(chunk.getContent()).isEqualTo("联系电话13800138000");
        verify(docs).updatePublication(1L, 1);
    }

    @Test
    void withdrawDoesNotRequireRescanningSensitiveLegacyContent() {
        var doc = new AiKnowledgeDoc();
        doc.setStatus(2);
        when(docs.findById(1L)).thenReturn(doc);
        when(docs.updatePublication(1L, 0)).thenReturn(1);
        service.publish(1L, false);
        verifyNoInteractions(chunks);
    }
}
