package com.kk.stumanager.modules.ai.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.ai.client.AiEmbeddingClient;
import com.kk.stumanager.modules.ai.dto.AiKnowledgeQuery;
import com.kk.stumanager.modules.ai.entity.AiKnowledgeChunk;
import com.kk.stumanager.modules.ai.entity.AiKnowledgeDoc;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.mapper.AiKnowledgeChunkMapper;
import com.kk.stumanager.modules.ai.mapper.AiKnowledgeDocMapper;
import com.kk.stumanager.modules.ai.service.AiKnowledgeService;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import com.kk.stumanager.modules.ai.support.AiDocumentExtractor;
import com.kk.stumanager.modules.ai.support.AiQueryRewriter;
import com.kk.stumanager.modules.ai.support.AiTextChunker;
import com.kk.stumanager.modules.ai.support.AiVectors;
import com.kk.stumanager.modules.ai.vector.AiVectorStore;
import com.kk.stumanager.modules.ai.vo.AiChatSourceVO;
import com.kk.stumanager.modules.ai.vo.AiKnowledgeDocVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 知识库业务实现。
 *
 * 【三级检索降级】这是本模块最关键的稳定性设计：
 *  1. Redis 8 向量（Vector Set）：正常路径，语义检索；
 *  2. MySQL 本地余弦：Redis 未部署/版本低/容器未起时，用入库时落下的 float32 向量算相似度；
 *  3. 关键词 LIKE：连向量模型都没配（无 Key）时的最后兜底，保证功能"能答"而不是直接报错。
 *
 * 三级都失败也不会抛异常给对话链路 —— 对话宁可"没有参考资料"，也不能整轮失败。
 */
@Service
public class AiKnowledgeServiceImpl implements AiKnowledgeService {

    private static final Logger log = LoggerFactory.getLogger(AiKnowledgeServiceImpl.class);

    /** 允许的扩展名：纯文本 + Excel + Word(docx/doc) + PDF（不做图片理解） */
    private static final Set<String> ALLOWED_EXT = Set.of(
            "txt", "md", "markdown", "csv", "json", "log", "xlsx", "xls", "docx", "doc", "pdf");

    /** 单文件字符上限：防止一次上传把线程池与向量接口打满 */
    private static final int MAX_CHARS = 200_000;

    /** 分块上限：500 块 ≈ 50 次向量接口调用，已经接近单文件可接受上限 */
    private static final int MAX_CHUNKS = 500;

    /** 本地余弦检索最多扫描的分块数（超过这个量级应改用 Redis） */
    private static final int LOCAL_SCAN_LIMIT = 3000;

    private final AiKnowledgeDocMapper docMapper;
    private final AiKnowledgeChunkMapper chunkMapper;
    private final AiProviderService providerService;
    private final AiEmbeddingClient embeddingClient;
    private final AiVectorStore vectorStore;
    private final AiDocumentExtractor documentExtractor;
    private final AiQueryRewriter queryRewriter;
    private final TaskExecutor executor;

    /** 向量召回候选数（阈值/去重/邻块扩展都在候选集内进行） */
    private final int recallSize;

    /** 余弦相似度绝对下限 */
    private final double minScore;

    /** 相对阈值：低于最高分 * 该比例的结果丢弃 */
    private final double relativeRatio;

    /** 同一文档最多保留块数 */
    private final int maxPerDoc;

    /** 邻块扩展窗口（前后各几块，0 关闭） */
    private final int neighborWindow;

    public AiKnowledgeServiceImpl(AiKnowledgeDocMapper docMapper,
                                  AiKnowledgeChunkMapper chunkMapper,
                                  AiProviderService providerService,
                                  AiEmbeddingClient embeddingClient,
                                  AiVectorStore vectorStore,
                                  AiDocumentExtractor documentExtractor,
                                  AiQueryRewriter queryRewriter,
                                  @Qualifier("aiTaskExecutor") TaskExecutor executor,
                                  @Value("${app.ai.rag.recall-size:20}") int recallSize,
                                  @Value("${app.ai.rag.min-score:0.40}") double minScore,
                                  @Value("${app.ai.rag.relative-ratio:0.65}") double relativeRatio,
                                  @Value("${app.ai.rag.max-per-doc:2}") int maxPerDoc,
                                  @Value("${app.ai.rag.neighbor-window:1}") int neighborWindow) {
        this.docMapper = docMapper;
        this.chunkMapper = chunkMapper;
        this.providerService = providerService;
        this.embeddingClient = embeddingClient;
        this.vectorStore = vectorStore;
        this.documentExtractor = documentExtractor;
        this.queryRewriter = queryRewriter;
        this.executor = executor;
        this.recallSize = Math.max(5, Math.min(50, recallSize));
        this.minScore = Math.max(0, Math.min(0.9, minScore));
        this.relativeRatio = Math.max(0.3, Math.min(0.95, relativeRatio));
        this.maxPerDoc = Math.max(1, Math.min(5, maxPerDoc));
        this.neighborWindow = Math.max(0, Math.min(3, neighborWindow));
    }

    // ------------------------------------------------------------------
    // 上传
    // ------------------------------------------------------------------

    @Override
    public Long upload(MultipartFile file, Long uploaderId) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的文件");
        }
        String fileName = sanitizeName(file.getOriginalFilename());
        String ext = extensionOf(fileName);
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BusinessException("支持 txt / md / csv / json / log / xlsx / xls / docx / doc / pdf；"
                    + "扫描件 PDF 暂不支持（不做图片识别）");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception e) {
            throw new BusinessException("文件读取失败，请重试");
        }
        // 按扩展名抽取文本：Excel 逐行、Word 读 document.xml、PDF 抽文字层
        String content = documentExtractor.extract(ext, bytes);
        if (content.length() > MAX_CHARS) {
            throw new BusinessException("文档内容过长（超过 " + MAX_CHARS + " 字），请拆分后分批上传");
        }

        String hash = sha256(content);
        AiKnowledgeDoc duplicated = docMapper.findByHash(hash);
        if (duplicated != null) {
            throw new BusinessException("相同内容的文件已存在：" + duplicated.getDocName());
        }

        AiKnowledgeDoc doc = new AiKnowledgeDoc();
        doc.setDocName(stripExtension(fileName));
        doc.setFileName(fileName);
        doc.setFileExt(ext);
        doc.setFileSize(file.getSize());
        doc.setContentHash(hash);
        doc.setChunkCount(0);
        doc.setCharCount(content.length());
        doc.setStatus(0); // 排队中
        doc.setUploaderId(uploaderId);
        doc.setCreateTime(LocalDateTime.now());
        docMapper.insert(doc);

        // 落库已完成（单条语句自动提交），再投递后台任务，避免"异步线程看不到未提交行"
        Long docId = doc.getId();
        executor.execute(() -> process(docId, content));
        return docId;
    }

    /**
     * 后台处理：解析 → 分块 → 落库 → 向量化 → 回填。
     * 任何一步失败都把文档置为"失败"并写清原因，前端轮询能看到可读的错误。
     */
    private void process(Long docId, String content) {
        AiKnowledgeDoc doc = docMapper.findById(docId);
        if (doc == null) {
            return;
        }
        try {
            docMapper.updateStatus(docId, 1, null, 0, content.length());
            // 上下文化分块：每块前缀「文档名 · 章节标题」
            List<String> texts = AiTextChunker.split(content, doc.getDocName());
            if (texts.isEmpty()) {
                docMapper.updateStatus(docId, 3, "未解析到有效文本内容", 0, 0);
                return;
            }
            if (texts.size() > MAX_CHUNKS) {
                docMapper.updateStatus(docId, 3, "分块数 " + texts.size() + " 超过上限 " + MAX_CHUNKS + "，请拆分文档", 0, content.length());
                return;
            }

            // ① 先落原文：即使向量化失败，关键词检索也能用
            List<AiKnowledgeChunk> chunks = new ArrayList<>(texts.size());
            for (int i = 0; i < texts.size(); i++) {
                AiKnowledgeChunk chunk = new AiKnowledgeChunk();
                chunk.setDocId(docId);
                chunk.setChunkIndex(i);
                chunk.setContent(texts.get(i));
                chunk.setCharCount(texts.get(i).length());
                chunk.setEmbeddingStatus(0);
                chunk.setCreateTime(LocalDateTime.now());
                chunkMapper.insert(chunk);
                chunks.add(chunk);
            }

            // ② 向量化：失败只降级，不推翻已入库的原文
            String warning = null;
            AiProvider provider = providerService.findEmbeddingProvider();
            if (provider == null) {
                warning = "未配置向量模型，已降级为关键词检索";
            } else {
                try {
                    List<float[]> vectors = embeddingClient.embed(provider, texts, provider.getEmbeddingDim());
                    int pushed = 0;
                    for (int i = 0; i < chunks.size(); i++) {
                        AiKnowledgeChunk chunk = chunks.get(i);
                        float[] vector = vectors.get(i);
                        String element = "chunk:" + chunk.getId();
                        // 本地向量一定入库（Redis 挂了也能走余弦检索），Redis 写入结果单独统计
                        chunkMapper.updateEmbedding(chunk.getId(), AiVectors.toBytes(vector), element, 1);
                        if (vectorStore.push(element, vector)) {
                            pushed++;
                        }
                    }
                    if (pushed < chunks.size()) {
                        warning = (pushed == 0
                                ? "Redis 向量写入失败，已降级为本地余弦检索"
                                : "部分向量写入 Redis 失败，检索可能降级")
                                + "（本地向量已入库，功能可用）";
                    }
                } catch (Exception e) {
                    log.warn("文档[{}] 向量化失败，降级关键词检索", docId, e);
                    warning = "向量化失败：" + e.getMessage() + "；已降级为关键词检索";
                    for (AiKnowledgeChunk chunk : chunks) {
                        chunkMapper.updateEmbedding(chunk.getId(), null, null, 2);
                    }
                }
            }

            docMapper.updateStatus(docId, 2, warning, texts.size(), content.length());
            log.info("知识库文档处理完成: docId={}, chunks={}, warning={}", docId, texts.size(), warning);
        } catch (Exception e) {
            log.error("知识库文档处理失败: docId={}", docId, e);
            docMapper.updateStatus(docId, 3, briefError(e), 0, content.length());
        }
    }

    // ------------------------------------------------------------------
    // 列表 / 删除
    // ------------------------------------------------------------------

    @Override
    public PageResult<AiKnowledgeDocVO> page(AiKnowledgeQuery query) {
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100) {
            query.setPageSize(100);
        }
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());

        long total = docMapper.findCountByQuery(query.getKeyword(), query.getStatus());
        List<AiKnowledgeDoc> docs = docMapper.findByQuery(query.getKeyword(), query.getStatus(),
                query.getOffset(), query.getPageSize());

        List<AiKnowledgeDocVO> records = new ArrayList<>(docs.size());
        for (AiKnowledgeDoc doc : docs) {
            AiKnowledgeDocVO vo = new AiKnowledgeDocVO();
            vo.setId(doc.getId());
            vo.setChatPublished(doc.getChatPublished());
            vo.setDocName(doc.getDocName());
            vo.setFileName(doc.getFileName());
            vo.setFileExt(doc.getFileExt());
            vo.setFileSize(doc.getFileSize());
            vo.setChunkCount(doc.getChunkCount());
            vo.setCharCount(doc.getCharCount());
            vo.setStatus(doc.getStatus());
            vo.setStatusLabel(AiKnowledgeDocVO.labelOf(doc.getStatus()));
            vo.setErrorMsg(doc.getErrorMsg());
            vo.setCreateTime(doc.getCreateTime());
            records.add(vo);
        }
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        AiKnowledgeDoc doc = docMapper.findById(id);
        if (doc == null) {
            throw new BusinessException("知识库文档不存在或已删除");
        }
        List<AiKnowledgeChunk> chunks = chunkMapper.findByDocId(id);
        List<String> elements = new ArrayList<>();
        for (AiKnowledgeChunk chunk : chunks) {
            if (chunk.getVectorId() != null && !chunk.getVectorId().isBlank()) {
                elements.add(chunk.getVectorId());
            }
        }
        chunkMapper.softDeleteByDocId(id);
        docMapper.softDelete(id);
        // Redis 清理是尽力而为：但必须等数据库提交成功后再删，避免提交失败导致"库还在、向量已丢"
        removeVectorsAfterCommit(elements);
    }

    /** 事务提交后再清理向量；非事务调用（单测/直连）则立即执行 */
    private void removeVectorsAfterCommit(List<String> elements) {
        if (elements.isEmpty()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    vectorStore.remove(elements);
                }
            });
        } else {
            vectorStore.remove(elements);
        }
    }

    // ------------------------------------------------------------------
    // 检索（三级降级）
    // ------------------------------------------------------------------

    @Override
    public List<AiChatSourceVO> retrieve(String question, int topK) {
        if (question == null || question.isBlank()) {
            return List.of();
        }
        int limit = Math.max(1, Math.min(topK, 8));
        AiProvider provider = providerService.findEmbeddingProvider();
        if (provider != null) {
            // 查询改写：口语化问题 → 检索式；返回 null 表示未改写，直接用原句
            String rewritten = queryRewriter.rewrite(question);
            String retrievalQuery = rewritten == null ? question.trim() : rewritten;
            try {
                float[] queryVector = embed(provider, retrievalQuery);
                List<AiVectorStore.Hit> hits = vectorStore.search(queryVector, recallSize);
                if (hits != null) {
                    List<AiChatSourceVO> sources = rankHits(hits, limit);
                    if (!sources.isEmpty() || rewritten == null) {
                        return sources;
                    }
                    // 改写后阈值过滤仍为空：退回原句再检索一次，避免改写跑偏导致"查不到"
                    float[] fallbackVector = embed(provider, question.trim());
                    List<AiVectorStore.Hit> fallback = vectorStore.search(fallbackVector, recallSize);
                    return fallback != null ? rankHits(fallback, limit) : localCosine(fallbackVector, limit);
                }
                return localCosine(queryVector, limit);
            } catch (Exception e) {
                log.warn("向量检索失败，降级关键词检索: {}", e.getMessage());
            }
        }
        return keywordSearch(question, limit);
    }

    @Override
    public List<AiChatSourceVO> retrievePublished(String question, int topK) {
        if (question == null || question.isBlank()) return List.of();
        int limit = Math.max(1, Math.min(topK, 8));
        AiProvider provider = providerService.findEmbeddingProvider();
        if (provider != null) {
            String rewritten = queryRewriter.rewrite(question);
            try {
                // The shared Redis set includes draft documents. Use the existing bounded
                // cosine scorer with a SQL-filtered candidate set, not a larger shared recall.
                float[] vector = embed(provider, rewritten == null ? question.trim() : rewritten);
                List<AiChatSourceVO> sources = localCosine(vector, limit, true);
                if (!sources.isEmpty() || rewritten == null) return sources;
                return localCosine(embed(provider, question.trim()), limit, true);
            } catch (Exception e) {
                log.warn("公共资料向量检索失败，降级关键词检索: {}", e.getClass().getSimpleName());
            }
        }
        return keywordSearch(question, limit, true);
    }

    private float[] embed(AiProvider provider, String text) {
        List<float[]> vectors = embeddingClient.embed(provider, List.of(text), provider.getEmbeddingDim());
        return vectors.get(0);
    }

    @Override
    public List<AiChatSourceVO> search(String keyword, int topK) {
        return retrieve(keyword, topK);
    }

    /**
     * Redis 命中的后处理：阈值过滤 → 同文档多样性 → 分数降序。
     * 阈值过滤后可能为空，这是"允许没检索到"的关键：宁可让模型说未找到，也不塞噪声。
     */
    private List<AiChatSourceVO> rankHits(List<AiVectorStore.Hit> hits, int limit) {
        Map<Long, Double> scores = new HashMap<>();
        for (AiVectorStore.Hit hit : hits) {
            Long chunkId = parseChunkId(hit.element());
            if (chunkId != null) {
                scores.merge(chunkId, hit.score(), Math::max);
            }
        }
        if (scores.isEmpty()) {
            return List.of();
        }
        List<AiKnowledgeChunk> chunks = chunkMapper.findByIds(new ArrayList<>(scores.keySet()));
        if (chunks.isEmpty()) {
            return List.of();
        }
        Map<Long, AiKnowledgeChunk> byId = new HashMap<>();
        for (AiKnowledgeChunk chunk : chunks) {
            byId.put(chunk.getId(), chunk);
        }

        double top = 0d;
        for (Map.Entry<Long, Double> entry : scores.entrySet()) {
            if (byId.containsKey(entry.getKey())) {
                top = Math.max(top, entry.getValue());
            }
        }
        List<Map.Entry<Long, Double>> entries = new ArrayList<>(scores.entrySet());
        entries.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        List<AiKnowledgeChunk> ordered = new ArrayList<>();
        for (Map.Entry<Long, Double> entry : entries) {
            AiKnowledgeChunk chunk = byId.get(entry.getKey());
            if (chunk == null) {
                continue;
            }
            double score = entry.getValue();
            if (score < minScore || score < top * relativeRatio) {
                continue;
            }
            ordered.add(chunk);
        }
        return buildSources(ordered, scores, limit);
    }

    /** 本地余弦：Redis 不可用时的主力路径（扫描上限 3000 块），阈值与多样性同样生效 */
    private List<AiChatSourceVO> localCosine(float[] queryVector, int limit) {
        return localCosine(queryVector, limit, false);
    }

    private List<AiChatSourceVO> localCosine(float[] queryVector, int limit, boolean publishedOnly) {
        List<AiKnowledgeChunk> chunks = publishedOnly
                ? chunkMapper.findPublishedVectors(LOCAL_SCAN_LIMIT)
                : chunkMapper.findVectors(LOCAL_SCAN_LIMIT);
        if (chunks.isEmpty()) {
            return List.of();
        }
        Map<Long, Double> scores = new HashMap<>();
        double top = 0d;
        for (AiKnowledgeChunk chunk : chunks) {
            double cosine = AiVectors.cosine(queryVector, AiVectors.fromBytes(chunk.getEmbedding()));
            scores.put(chunk.getId(), cosine);
            top = Math.max(top, cosine);
        }
        List<AiKnowledgeChunk> ordered = new ArrayList<>();
        for (AiKnowledgeChunk chunk : chunks) {
            double score = scores.get(chunk.getId());
            if (score < minScore || score < top * relativeRatio) {
                continue;
            }
            ordered.add(chunk);
        }
        ordered.sort((a, b) -> Double.compare(scores.get(b.getId()), scores.get(a.getId())));
        return buildSources(ordered, scores, limit);
    }

    /** 关键词兜底：取问句里最长的一段做 LIKE（整句做 LIKE 命中率极低） */
    private List<AiChatSourceVO> keywordSearch(String question, int limit) {
        return keywordSearch(question, limit, false);
    }

    private List<AiChatSourceVO> keywordSearch(String question, int limit, boolean publishedOnly) {
        String keyword = keywordOf(question);
        if (keyword == null) {
            return List.of();
        }
        List<AiKnowledgeChunk> chunks = publishedOnly
                ? chunkMapper.searchPublishedByKeyword(keyword, limit * 2)
                : chunkMapper.searchByKeyword(keyword, limit * 2);
        if (chunks.isEmpty()) {
            return List.of();
        }
        Map<Long, Double> scores = new HashMap<>();
        for (AiKnowledgeChunk chunk : chunks) {
            scores.put(chunk.getId(), 0d);
        }
        return buildSources(chunks, scores, limit);
    }

    /**
     * 生成最终参考资料：同文档去重（最多 maxPerDoc 块）、邻块扩展（small-to-big）、分数排序。
     *
     * 【为什么邻块扩展】命中块常缺上下文（如"由班主任审批"不知是谁的事），
     * 把前后各 N 块一起给模型，能显著减少断章取义；合并后的文本也用于引用预览。
     */
    private List<AiChatSourceVO> buildSources(List<AiKnowledgeChunk> ordered,
                                              Map<Long, Double> scores,
                                              int limit) {
        List<AiKnowledgeChunk> selected = new ArrayList<>();
        Map<Long, Integer> perDoc = new HashMap<>();
        Map<Long, Set<Integer>> covered = new HashMap<>();
        for (AiKnowledgeChunk chunk : ordered) {
            if (selected.size() >= limit) {
                break;
            }
            Long docId = chunk.getDocId();
            int used = perDoc.getOrDefault(docId, 0);
            if (used >= maxPerDoc) {
                continue;
            }
            int index = chunk.getChunkIndex() == null ? 0 : chunk.getChunkIndex();
            Set<Integer> cover = covered.computeIfAbsent(docId, key -> new HashSet<>());
            if (cover.contains(index)) {
                continue;
            }
            perDoc.put(docId, used + 1);
            for (int i = Math.max(0, index - neighborWindow); i <= index + neighborWindow; i++) {
                cover.add(i);
            }
            selected.add(chunk);
        }
        if (selected.isEmpty()) {
            return List.of();
        }

        // 邻块：每个文档只查一次包络区间，查询失败则退回单块内容
        Map<Long, List<AiKnowledgeChunk>> docWindows = new HashMap<>();
        if (neighborWindow > 0) {
            Map<Long, int[]> bounds = new HashMap<>();
            for (AiKnowledgeChunk chunk : selected) {
                int index = chunk.getChunkIndex() == null ? 0 : chunk.getChunkIndex();
                int[] range = bounds.computeIfAbsent(chunk.getDocId(), key -> new int[] {index, index});
                range[0] = Math.min(range[0], index);
                range[1] = Math.max(range[1], index);
            }
            for (Map.Entry<Long, int[]> entry : bounds.entrySet()) {
                try {
                    docWindows.put(entry.getKey(), chunkMapper.findByDocIdAndIndexRange(
                            entry.getKey(),
                            Math.max(0, entry.getValue()[0] - neighborWindow),
                            entry.getValue()[1] + neighborWindow));
                } catch (Exception e) {
                    log.warn("邻块查询失败，退回单块内容: {}", e.getMessage());
                }
            }
        }

        Map<Long, String> docNames = new HashMap<>();
        List<AiChatSourceVO> sources = new ArrayList<>(selected.size());
        for (AiKnowledgeChunk chunk : selected) {
            String docName = docNames.computeIfAbsent(chunk.getDocId(), this::docName);
            String merged = mergeWindow(docWindows.get(chunk.getDocId()), chunk);
            AiChatSourceVO source = new AiChatSourceVO();
            source.setDocId(chunk.getDocId());
            source.setDocName(docName);
            source.setSnippet(snippet(merged));
            source.setContent(preview(merged));
            source.setScore(round(scores.getOrDefault(chunk.getId(), 0d)));
            sources.add(source);
        }
        return sources;
    }

    /** 合并命中块前后各 neighborWindow 块（按序号拼接），窗口为空时用单块 */
    private String mergeWindow(List<AiKnowledgeChunk> window, AiKnowledgeChunk hit) {
        String single = hit.getContent() == null ? "" : hit.getContent();
        if (window == null || window.isEmpty()) {
            return single;
        }
        int index = hit.getChunkIndex() == null ? 0 : hit.getChunkIndex();
        StringBuilder builder = new StringBuilder();
        for (AiKnowledgeChunk chunk : window) {
            int current = chunk.getChunkIndex() == null ? 0 : chunk.getChunkIndex();
            if (Math.abs(current - index) > neighborWindow) {
                continue;
            }
            String content = chunk.getContent();
            if (content == null || content.isBlank()) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(content.trim());
        }
        return builder.length() == 0 ? single : builder.toString();
    }

    private String docName(Long docId) {
        AiKnowledgeDoc doc = docMapper.findById(docId);
        return doc == null ? "（文档已删除）" : doc.getDocName();
    }

    /** 解析 Redis 元素名 chunk:{id} → 分块主键 */
    private static Long parseChunkId(String element) {
        if (element == null) {
            return null;
        }
        int index = element.lastIndexOf(':');
        if (index < 0 || index == element.length() - 1) {
            return null;
        }
        try {
            return Long.parseLong(element.substring(index + 1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 列表摘要：压掉空白后截到 200 字（含邻块合并内容） */
    private static String snippet(String content) {
        String value = content == null ? "" : content.replaceAll("\\s+", " ").trim();
        return value.length() > 200 ? value.substring(0, 200) + "…" : value;
    }

    /** 预览正文：保留换行，截到 800 字 */
    private static String preview(String content) {
        if (content == null) {
            return "";
        }
        String value = content.trim();
        return value.length() > 800 ? value.substring(0, 800) + "…" : value;
    }

    private static double round(double value) {
        return Math.round(value * 1000d) / 1000d;
    }

    /** 取问句中最长的一段（去掉标点与空白），超过 20 字截断 */
    private static String keywordOf(String question) {
        String[] parts = question.split("[\\s，。？?！!；;：:、,]+");
        String longest = "";
        for (String part : parts) {
            if (part.length() > longest.length()) {
                longest = part;
            }
        }
        if (longest.length() < 2) {
            return null;
        }
        return longest.length() > 20 ? longest.substring(0, 20) : longest;
    }

    private static String extensionOf(String fileName) {
        int index = fileName.lastIndexOf('.');
        return index < 0 ? "" : fileName.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    private static String stripExtension(String fileName) {
        int index = fileName.lastIndexOf('.');
        return index < 0 ? fileName : fileName.substring(0, index);
    }

    /** 文件名消毒：去掉路径与控制字符，防目录穿越式展示 */
    private static String sanitizeName(String raw) {
        if (raw == null || raw.isBlank()) {
            return "未命名文档.txt";
        }
        String value = raw.replace('\\', '/');
        value = value.substring(value.lastIndexOf('/') + 1)
                .replaceAll("[\\u0000-\\u001F\\u007F:*?\"<>|]", "")
                .trim();
        return value.isEmpty() ? "未命名文档.txt" : value;
    }

    private static String sha256(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                builder.append(String.format("%02x", b));
            }
            return builder.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private static String briefError(Exception e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        return message.length() > 400 ? message.substring(0, 400) : message;
    }
}
