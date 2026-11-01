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
import com.kk.stumanager.modules.ai.support.AiTextChunker;
import com.kk.stumanager.modules.ai.support.AiVectors;
import com.kk.stumanager.modules.ai.vector.AiVectorStore;
import com.kk.stumanager.modules.ai.vo.AiChatSourceVO;
import com.kk.stumanager.modules.ai.vo.AiKnowledgeDocVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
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

    /** 允许的纯文本扩展名（PDF/Word 需先转文本，避免引入解析依赖与版式噪声） */
    private static final Set<String> ALLOWED_EXT = Set.of("txt", "md", "markdown", "csv", "json", "log");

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
    private final TaskExecutor executor;

    public AiKnowledgeServiceImpl(AiKnowledgeDocMapper docMapper,
                                  AiKnowledgeChunkMapper chunkMapper,
                                  AiProviderService providerService,
                                  AiEmbeddingClient embeddingClient,
                                  AiVectorStore vectorStore,
                                  @Qualifier("aiTaskExecutor") TaskExecutor executor) {
        this.docMapper = docMapper;
        this.chunkMapper = chunkMapper;
        this.providerService = providerService;
        this.embeddingClient = embeddingClient;
        this.vectorStore = vectorStore;
        this.executor = executor;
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
            throw new BusinessException("仅支持纯文本知识库文件（" + String.join(" / ", ALLOWED_EXT) + "），PDF、Word 请先转成文本");
        }

        String content;
        try {
            content = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new BusinessException("文件读取失败，请重试");
        }
        if (looksBinary(content)) {
            throw new BusinessException("文件内容不是可读文本，请确认编码为 UTF-8");
        }
        if (content.length() > MAX_CHARS) {
            throw new BusinessException("文档过大（超过 " + MAX_CHARS + " 字），请拆分后分批上传");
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
            List<String> texts = AiTextChunker.split(content);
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
                    for (int i = 0; i < chunks.size(); i++) {
                        AiKnowledgeChunk chunk = chunks.get(i);
                        float[] vector = vectors.get(i);
                        String element = "chunk:" + chunk.getId();
                        chunkMapper.updateEmbedding(chunk.getId(), AiVectors.toBytes(vector), element, 1);
                        vectorStore.push(element, vector);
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
        // Redis 清理是尽力而为：失败也不回滚数据库软删
        vectorStore.remove(elements);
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
            try {
                List<float[]> vectors = embeddingClient.embed(provider, List.of(question.trim()),
                        provider.getEmbeddingDim());
                float[] queryVector = vectors.get(0);
                List<AiVectorStore.Hit> hits = vectorStore.search(queryVector, limit);
                if (hits != null) {
                    return sourcesFromHits(hits, limit);
                }
                return localCosine(queryVector, limit);
            } catch (Exception e) {
                log.warn("向量检索失败，降级关键词检索: {}", e.getMessage());
            }
        }
        return keywordSearch(question, limit);
    }

    @Override
    public List<AiChatSourceVO> search(String keyword, int topK) {
        return retrieve(keyword, topK);
    }

    /** Redis 命中：元素名形如 chunk:{id}，回表拿原文与文档名 */
    private List<AiChatSourceVO> sourcesFromHits(List<AiVectorStore.Hit> hits, int limit) {
        List<Long> ids = new ArrayList<>();
        Map<Long, Double> scores = new HashMap<>();
        for (AiVectorStore.Hit hit : hits) {
            Long chunkId = parseChunkId(hit.element());
            if (chunkId != null) {
                ids.add(chunkId);
                scores.put(chunkId, hit.score());
            }
        }
        if (ids.isEmpty()) {
            return List.of();
        }
        List<AiKnowledgeChunk> chunks = chunkMapper.findByIds(ids);
        // 按命中顺序（相似度降序）重排
        List<AiKnowledgeChunk> ordered = new ArrayList<>(chunks);
        ordered.sort(Comparator.comparingDouble(c -> -scores.getOrDefault(c.getId(), 0d)));
        return toSources(ordered, scores, limit);
    }

    /** 本地余弦：Redis 不可用时的主力路径（扫描上限 3000 块） */
    private List<AiChatSourceVO> localCosine(float[] queryVector, int limit) {
        List<AiKnowledgeChunk> chunks = chunkMapper.findVectors(LOCAL_SCAN_LIMIT);
        if (chunks.isEmpty()) {
            return List.of();
        }
        List<AiKnowledgeChunk> scored = new ArrayList<>(chunks);
        // 按相似度降序：余弦值越大越相关
        scored.sort((a, b) -> Double.compare(
                AiVectors.cosine(queryVector, AiVectors.fromBytes(b.getEmbedding())),
                AiVectors.cosine(queryVector, AiVectors.fromBytes(a.getEmbedding()))));
        List<AiKnowledgeChunk> top = scored.subList(0, Math.min(limit, scored.size()));
        Map<Long, Double> scores = new HashMap<>();
        for (AiKnowledgeChunk chunk : top) {
            scores.put(chunk.getId(), AiVectors.cosine(queryVector, AiVectors.fromBytes(chunk.getEmbedding())));
        }
        return toSources(top, scores, limit);
    }

    /** 关键词兜底：取问句里最长的一段做 LIKE（整句做 LIKE 命中率极低） */
    private List<AiChatSourceVO> keywordSearch(String question, int limit) {
        String keyword = keywordOf(question);
        if (keyword == null) {
            return List.of();
        }
        List<AiKnowledgeChunk> chunks = chunkMapper.searchByKeyword(keyword, limit);
        if (chunks.isEmpty()) {
            return List.of();
        }
        Map<Long, Double> scores = new HashMap<>();
        for (AiKnowledgeChunk chunk : chunks) {
            scores.put(chunk.getId(), 0d);
        }
        return toSources(chunks, scores, limit);
    }

    private List<AiChatSourceVO> toSources(List<AiKnowledgeChunk> chunks, Map<Long, Double> scores, int limit) {
        Map<Long, String> docNames = new HashMap<>();
        List<AiChatSourceVO> sources = new ArrayList<>();
        for (AiKnowledgeChunk chunk : chunks) {
            if (sources.size() >= limit) {
                break;
            }
            String docName = docNames.computeIfAbsent(chunk.getDocId(), this::docName);
            AiChatSourceVO source = new AiChatSourceVO();
            source.setDocId(chunk.getDocId());
            source.setDocName(docName);
            source.setSnippet(snippet(chunk.getContent()));
            source.setScore(round(scores.getOrDefault(chunk.getId(), 0d)));
            sources.add(source);
        }
        return sources;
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

    /** 片段截断：界面只展示 120 字，避免长条文把对话气泡撑爆 */
    private static String snippet(String content) {
        if (content == null) {
            return "";
        }
        String value = content.replaceAll("\\s+", " ").trim();
        return value.length() > 120 ? value.substring(0, 120) + "…" : value;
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

    /** 二进制噪声检测：UTF-8 解码后大量替换字符说明不是文本 */
    private static boolean looksBinary(String content) {
        if (content.isEmpty()) {
            return true;
        }
        int replacement = 0;
        for (int i = 0; i < content.length(); i++) {
            if (content.charAt(i) == '\uFFFD') {
                replacement++;
            }
        }
        return replacement > content.length() / 10;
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
