package com.kk.stumanager.modules.ai.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.ai.dto.AiKnowledgeQuery;
import com.kk.stumanager.modules.ai.vo.AiChatSourceVO;
import com.kk.stumanager.modules.ai.vo.AiKnowledgeDocVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 知识库业务接口。
 *
 * 【上传是两段式】接口只负责校验 + 落一行"排队中"，解析与向量化在后台线程推进；
 * 前端据此做"上传进度 → 解析状态"两段动画，而不是一个长请求干等。
 */
public interface AiKnowledgeService {

    Long upload(MultipartFile file, Long uploaderId);

    PageResult<AiKnowledgeDocVO> page(AiKnowledgeQuery query);

    void delete(Long id);

    /** 对话前检索：返回可引用的资料片段（Redis 向量 → 本地余弦 → 关键词 三级降级） */
    List<AiChatSourceVO> retrieve(String question, int topK);

    /** Chat-only retrieval; unpublished documents never enter its candidate set. */
    List<AiChatSourceVO> retrievePublished(String question, int topK);

    /** 管理页「检索测试」：口径与对话检索完全一致 */
    List<AiChatSourceVO> search(String keyword, int topK);
}
