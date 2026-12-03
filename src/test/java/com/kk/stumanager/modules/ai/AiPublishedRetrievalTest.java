package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.kk.stumanager.modules.ai.client.AiEmbeddingClient;
import com.kk.stumanager.modules.ai.entity.*;
import com.kk.stumanager.modules.ai.mapper.*;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import com.kk.stumanager.modules.ai.service.impl.AiKnowledgeServiceImpl;
import com.kk.stumanager.modules.ai.support.*;
import com.kk.stumanager.modules.ai.vector.AiVectorStore;

import org.junit.jupiter.api.Test;

import java.util.*;

class AiPublishedRetrievalTest {
    final AiKnowledgeDocMapper docs = mock(AiKnowledgeDocMapper.class);
    final AiKnowledgeChunkMapper chunks = mock(AiKnowledgeChunkMapper.class);
    final AiProviderService providers = mock(AiProviderService.class);
    final AiEmbeddingClient embedding = mock(AiEmbeddingClient.class);
    final AiVectorStore vectors = mock(AiVectorStore.class);
    final AiKnowledgeServiceImpl service =
            new AiKnowledgeServiceImpl(
                    docs,
                    chunks,
                    providers,
                    embedding,
                    vectors,
                    mock(AiDocumentExtractor.class),
                    mock(AiQueryRewriter.class),
                    Runnable::run,
                    20,
                    .4,
                    .65,
                    2,
                    0);

    AiKnowledgeChunk chunk() {
        var c = new AiKnowledgeChunk();
        c.setId(20L);
        c.setDocId(2L);
        c.setChunkIndex(0);
        c.setContent("请假制度");
        c.setEmbedding(AiVectors.toBytes(new float[] {.5f, .8660254f}));
        return c;
    }

    @Test
    void chatScoresOnlyPublishedCandidatesEvenWhenSharedRecallIsDominatedByDrafts() {
        var provider = new AiProvider();
        provider.setEmbeddingDim(2);
        when(providers.findEmbeddingProvider()).thenReturn(provider);
        when(embedding.embed(eq(provider), anyList(), eq(2)))
                .thenReturn(List.of(new float[] {1, 0}));
        when(chunks.findPublishedVectors(anyInt())).thenReturn(List.of(chunk()));
        when(vectors.search(any(), anyInt()))
                .thenReturn(List.of(new AiVectorStore.Hit("chunk:1", 1)));
        var doc = new AiKnowledgeDoc();
        doc.setDocName("已发布制度");
        when(docs.findById(2L)).thenReturn(doc);
        assertThat(service.retrievePublished("请假", 3))
                .extracting(v -> v.getDocId())
                .containsExactly(2L);
        verify(chunks).findPublishedVectors(anyInt());
        verify(chunks, never()).findVectors(anyInt());
        verify(vectors, never()).search(any(), anyInt());
    }

    @Test
    void chatKeywordFallbackUsesPublicationFilterButAdminSearchKeepsAllDocuments() {
        when(chunks.searchPublishedByKeyword(anyString(), anyInt())).thenReturn(List.of(chunk()));
        var doc = new AiKnowledgeDoc();
        doc.setDocName("制度");
        when(docs.findById(2L)).thenReturn(doc);
        assertThat(service.retrievePublished("请假", 3)).hasSize(1);
        when(chunks.searchByKeyword(anyString(), anyInt())).thenReturn(List.of(chunk()));
        assertThat(service.search("请假", 3)).hasSize(1);
        verify(chunks).searchPublishedByKeyword(anyString(), anyInt());
        verify(chunks).searchByKeyword(anyString(), anyInt());
    }
}
