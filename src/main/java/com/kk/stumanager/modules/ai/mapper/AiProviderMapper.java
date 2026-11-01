package com.kk.stumanager.modules.ai.mapper;

import com.kk.stumanager.modules.ai.entity.AiProvider;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 模型配置 Mapper（XML 见 mapper/ai/AiProviderMapper.xml）。
 *
 * 【两类配置分开查】provider_kind 区分 CHAT（聊天）与 EMBEDDING（向量），
 * 默认标记也按 kind 各自唯一，避免"改聊天模型把向量模型也换了"。
 */
@Mapper
public interface AiProviderMapper {

    /** 全部未删除配置；kind 为空表示不过滤 */
    List<AiProvider> findAll(@Param("kind") String kind);

    /** 按 id 查未删除配置 */
    AiProvider findById(@Param("id") Long id);

    /** 按调用标识查（软删的也算，用于"复活"判断） */
    AiProvider findByCode(@Param("providerCode") String providerCode);

    /** 指定用途的默认配置：优先 is_default=1，其次排序号最小的启用项 */
    AiProvider findDefault(@Param("kind") String kind);

    int insert(AiProvider provider);

    int update(AiProvider provider);

    /** 逻辑删除 */
    int softDelete(@Param("id") Long id);

    /** 把同用途下除指定 id 之外的默认标记清零（保证每类配置只有一个默认） */
    int clearDefaultExcept(@Param("id") Long id, @Param("kind") String kind);

    /** 复活软删行（编码复用规则：软删记录不占位，可复用同一编码） */
    int revive(AiProvider provider);
}
