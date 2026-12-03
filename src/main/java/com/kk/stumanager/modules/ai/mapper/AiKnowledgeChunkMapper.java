package com.kk.stumanager.modules.ai.mapper;

import com.kk.stumanager.modules.ai.entity.AiKnowledgeChunk;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 知识库分块 Mapper。
 */
@Mapper
public interface AiKnowledgeChunkMapper {

    int insert(AiKnowledgeChunk chunk);

    List<AiKnowledgeChunk> findByDocId(@Param("docId") Long docId);

    /**
     * 取带向量的分块（Redis 不可用时的本地余弦检索用）。
     * limit 防止知识库膨胀后一次把整表读进内存。
     */
    List<AiKnowledgeChunk> findVectors(@Param("limit") Integer limit);

    /** Chat candidate set: filter published documents in SQL before the scan limit. */
    List<AiKnowledgeChunk> findPublishedVectors(@Param("limit") Integer limit);

    List<AiKnowledgeChunk> searchPublishedByKeyword(@Param("keyword") String keyword, @Param("limit") Integer limit);

    /** 按 id 批量取（Redis 命中后回表拿原文） */
    List<AiKnowledgeChunk> findByIds(@Param("ids") List<Long> ids);

    /** 邻块扩展：取同文档指定序号区间的块（small-to-big） */
    List<AiKnowledgeChunk> findByDocIdAndIndexRange(@Param("docId") Long docId,
                                                    @Param("startIndex") int startIndex,
                                                    @Param("endIndex") int endIndex);

    /** 关键词兜底检索（未配置向量模型时仍可用） */
    List<AiKnowledgeChunk> searchByKeyword(@Param("keyword") String keyword, @Param("limit") Integer limit);

    /** 文档删除时级联软删分块 */
    int softDeleteByDocId(@Param("docId") Long docId);

    /** 回填向量：embedding 为 float32 字节，vectorId 为 Redis 元素名 */
    int updateEmbedding(@Param("id") Long id,
                        @Param("embedding") byte[] embedding,
                        @Param("vectorId") String vectorId,
                        @Param("embeddingStatus") Integer embeddingStatus);
}
