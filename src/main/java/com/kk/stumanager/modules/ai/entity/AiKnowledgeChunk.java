package com.kk.stumanager.modules.ai.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识库分块（ai_knowledge_chunk 表）。
 *
 * 【向量放哪】
 *  - Redis 8 可用：向量写进 Redis Vector Set，本表只留 vector_id 指路；
 *  - Redis 不可用：向量以 float32 字节存进 embedding 列，检索时在应用内做余弦相似度。
 *  两条路径共用同一份分块原文，因此切换/降级不需要重新上传文件。
 */
@Data
public class AiKnowledgeChunk {

    private Long id;

    /** 所属文档 */
    private Long docId;

    /** 块序号（从 0 开始） */
    private Integer chunkIndex;

    /** 分块原文 */
    private String content;

    /** 本块字符数 */
    private Integer charCount;

    /** Redis Vector Set 元素名（chunk:{id}） */
    private String vectorId;

    /** float32 向量（本地余弦兜底） */
    private byte[] embedding;

    /** 向量化状态：0未向量化 1已向量化 2失败 */
    private Integer embeddingStatus;

    private Integer deleted;

    private LocalDateTime createTime;
}
