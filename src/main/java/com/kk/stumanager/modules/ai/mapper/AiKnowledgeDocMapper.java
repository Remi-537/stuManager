package com.kk.stumanager.modules.ai.mapper;

import com.kk.stumanager.modules.ai.entity.AiKnowledgeDoc;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 知识库文档 Mapper。
 */
@Mapper
public interface AiKnowledgeDocMapper {

    List<AiKnowledgeDoc> findByQuery(@Param("keyword") String keyword,
                                     @Param("status") Integer status,
                                     @Param("offset") Long offset,
                                     @Param("pageSize") Integer pageSize);

    long findCountByQuery(@Param("keyword") String keyword, @Param("status") Integer status);

    AiKnowledgeDoc findById(@Param("id") Long id);

    /** 按内容哈希查未删除文档（重复上传检测） */
    AiKnowledgeDoc findByHash(@Param("contentHash") String contentHash);

    int insert(AiKnowledgeDoc doc);

    /** 状态推进（解析中/已入库/失败），同时回填分块数与字符数 */
    int updateStatus(@Param("id") Long id,
                     @Param("status") Integer status,
                     @Param("errorMsg") String errorMsg,
                     @Param("chunkCount") Integer chunkCount,
                     @Param("charCount") Integer charCount);

    int updatePublication(@Param("id") Long id, @Param("published") int published);

    List<Long> publishedIds(@Param("ids") List<Long> ids);

    int softDelete(@Param("id") Long id);
}
