package com.kk.stumanager.modules.ai.service;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.ai.mapper.*;
import com.kk.stumanager.modules.ai.vo.AiChatSourceVO;

import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Only human-reviewed public institutional materials enter a chat, for staff and students alike.
 */
@Service
public class AiKnowledgePublicationService {
    private final AiKnowledgeDocMapper documents;
    private final AiKnowledgeChunkMapper chunks;

    public AiKnowledgePublicationService(
            AiKnowledgeDocMapper documents, AiKnowledgeChunkMapper chunks) {
        this.documents = documents;
        this.chunks = chunks;
    }

    public List<AiChatSourceVO> publicSources(List<AiChatSourceVO> sources) {
        if (sources.isEmpty()) return List.of();
        var ids =
                documents.publishedIds(
                        sources.stream().map(AiChatSourceVO::getDocId).distinct().toList());
        return sources.stream().filter(s -> ids.contains(s.getDocId())).limit(3).toList();
    }

    public void publish(Long id, boolean published) {
        var doc = documents.findById(id);
        if (doc == null || !Integer.valueOf(2).equals(doc.getStatus()))
            throw new BusinessException("仅可发布已入库的文档");
        if (published) {
            String content =
                    chunks.findByDocId(id).stream()
                            .map(chunk -> chunk.getContent())
                            .collect(java.util.stream.Collectors.joining(""));
            if (content.isBlank()) throw new BusinessException("文档没有可发布内容");
        }
        if (documents.updatePublication(id, published ? 1 : 0) != 1)
            throw new BusinessException("文档状态已改变，请刷新");
    }
}
