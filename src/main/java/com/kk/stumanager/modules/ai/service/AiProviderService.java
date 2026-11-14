package com.kk.stumanager.modules.ai.service;

import com.kk.stumanager.modules.ai.dto.AiProviderSaveDTO;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.vo.AiProviderOptionVO;
import com.kk.stumanager.modules.ai.vo.AiProviderVO;

import java.util.List;

/**
 * 模型配置业务接口（跨模块只走接口，不直连 Mapper）。
 */
public interface AiProviderService {

    /**
     * 管理端列表（密钥已掩码）。
     *
     * @param kind CHAT / EMBEDDING；为空返回全部
     */
    List<AiProviderVO> list(String kind);

    /** 对话面板下拉项（仅启用项） */
    List<AiProviderOptionVO> options();

    /** 取可用配置：不存在/停用/未配 Key 都抛出可读业务异常 */
    AiProvider requireUsable(Long id);

    /** 默认配置（无可用配置时抛业务异常） */
    AiProvider requireDefault();

    /** 具备向量能力的配置：优先默认项，其次任一配了向量模型的启用项；都没有返回 null */
    AiProvider findEmbeddingProvider();

    /** 具备视觉识别能力的配置：优先默认项，其次任一配了视觉模型的启用项；都没有返回 null */
    AiProvider findVisionProvider();

    Long create(AiProviderSaveDTO dto);

    void update(Long id, AiProviderSaveDTO dto);

    void delete(Long id);
}
