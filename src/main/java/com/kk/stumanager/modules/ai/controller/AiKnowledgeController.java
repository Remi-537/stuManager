package com.kk.stumanager.modules.ai.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.modules.ai.dto.AiKnowledgeQuery;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.service.AiKnowledgeService;
import com.kk.stumanager.modules.ai.service.AiKnowledgePublicationService;
import org.springframework.web.bind.annotation.PutMapping;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import com.kk.stumanager.modules.ai.vector.AiVectorStore;
import com.kk.stumanager.modules.ai.vo.AiChatSourceVO;
import com.kk.stumanager.modules.ai.vo.AiKnowledgeDocVO;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 知识库管理（系统管理 → 知识库管理）。
 *
 * 【上传接口语义】只做校验 + 落一行"排队中"并返回文档 id；
 * 解析/分块/向量化在后台线程推进，前端通过列表轮询看到状态推进动画。
 */
@RestController
@RequestMapping("/ai/knowledge")
public class AiKnowledgeController {

    private final AiKnowledgeService knowledgeService;
    private final AiKnowledgePublicationService publication;
    private final AiProviderService providerService;
    private final AiVectorStore vectorStore;

    public AiKnowledgeController(AiKnowledgeService knowledgeService,
                                 AiProviderService providerService,
                                 AiVectorStore vectorStore, AiKnowledgePublicationService publication) {
        this.publication = publication;
        this.knowledgeService = knowledgeService;
        this.providerService = providerService;
        this.vectorStore = vectorStore;
    }

    @SaCheckPermission("ai:knowledge:list")
    @GetMapping
    public Result<PageResult<AiKnowledgeDocVO>> page(AiKnowledgeQuery query) {
        return Result.success(knowledgeService.page(query));
    }

    @SaCheckPermission("ai:knowledge:upload")
    @OperationLog(module = "AI知识库", action = "上传知识库文件")
    @PostMapping("/upload")
    public Result<Long> upload(@RequestParam("file") MultipartFile file) {
        return Result.success(knowledgeService.upload(file, StpUtil.getLoginIdAsLong()));
    }

    @SaCheckPermission("ai:knowledge:publish")
    @OperationLog(module = "AI知识库", action = "变更对话发布状态")
    @PutMapping("/{id}/publication")
    public Result<Void> publication(@PathVariable Long id, @RequestParam boolean published) {
        publication.publish(id, published);
        return Result.success();
    }

    @SaCheckPermission("ai:knowledge:delete")
    @OperationLog(module = "AI知识库", action = "删除知识库文档")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        knowledgeService.delete(id);
        return Result.success();
    }

    @SaCheckPermission("ai:knowledge:search")
    @GetMapping("/search")
    public Result<List<AiChatSourceVO>> search(@RequestParam("keyword") String keyword,
                                               @RequestParam(defaultValue = "5") Integer topK) {
        return Result.success(knowledgeService.search(keyword, topK));
    }

    /**
     * 能力健康检查：管理页顶部提示条用。
     * vectorReady=false 时说明 Redis 8 未就绪，检索会自动降级为本地余弦/关键词。
     */
    @SaCheckLogin
    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        AiProvider embeddingProvider = providerService.findEmbeddingProvider();
        boolean embeddingReady = embeddingProvider != null;
        return Result.success(Map.of(
                "embeddingReady", embeddingReady,
                "embeddingModel", embeddingReady ? embeddingProvider.getEmbeddingModel() : "",
                "embeddingDim", embeddingReady ? embeddingProvider.getEmbeddingDim() : 0,
                "vectorReady", vectorStore.probe()
        ));
    }
}
