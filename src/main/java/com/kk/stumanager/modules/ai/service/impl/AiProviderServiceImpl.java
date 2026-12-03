package com.kk.stumanager.modules.ai.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.ai.dto.AiProviderSaveDTO;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.enums.AiApiType;
import com.kk.stumanager.modules.ai.enums.AiThinkingLevel;
import com.kk.stumanager.modules.ai.mapper.AiProviderMapper;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import com.kk.stumanager.modules.ai.support.AiSecretCodec;
import com.kk.stumanager.modules.ai.vo.AiProviderOptionVO;
import com.kk.stumanager.modules.ai.vo.AiProviderVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 模型配置业务实现（聊天模型与向量模型分开管理）。
 *
 * 【两类配置的边界】
 *  - CHAT：base_url + api_key + chat_model + 思考等级，供悬浮对话使用；
 *  - EMBEDDING：embedding_base_url + embedding_api_key + embedding_model + 维度，供知识库向量化/检索使用。
 *  两者的默认标记各自唯一：换聊天模型不会连带把知识库的向量模型换掉。
 *
 * 【三条业务规则】
 *  1. 调用标识全局唯一（活跃行）；软删行可复用同一标识（复活原行，不新建）；
 *  2. 设置某类默认前，先把同类其他行的默认标记清零（同事务）；
 *  3. 密钥只进不出：更新时留空表示沿用原值，任何出参都不含明文。
 */
@Service
public class AiProviderServiceImpl implements AiProviderService {

    /** 聊天模型 */
    public static final String KIND_CHAT = "CHAT";

    /** 向量模型 */
    public static final String KIND_EMBEDDING = "EMBEDDING";

    private final AiProviderMapper providerMapper;
    private final AiSecretCodec secretCodec;

    public AiProviderServiceImpl(AiProviderMapper providerMapper, AiSecretCodec secretCodec) {
        this.providerMapper = providerMapper;
        this.secretCodec = secretCodec;
    }

    @Override
    public List<AiProviderVO> list(String kind) {
        List<AiProvider> providers = providerMapper.findAll(normalizeKindOrNull(kind));
        List<AiProviderVO> result = new ArrayList<>(providers.size());
        for (AiProvider provider : providers) {
            result.add(toVO(provider));
        }
        return result;
    }

    @Override
    public List<AiProviderOptionVO> options() {
        List<AiProvider> providers = providerMapper.findAll(KIND_CHAT);
        List<AiProviderOptionVO> options = new ArrayList<>();
        for (AiProvider provider : providers) {
            if (provider.getEnabled() != null && provider.getEnabled() == 1) {
                AiProviderOptionVO option = new AiProviderOptionVO();
                option.setId(provider.getId());
                option.setProviderName(provider.getProviderName());
                option.setChatModel(provider.getChatModel());
                option.setApiType(provider.getApiType());
                option.setDefaultThinking(provider.getDefaultThinking());
                option.setIsDefault(provider.getIsDefault());
                options.add(option);
            }
        }
        return options;
    }

    @Override
    public AiProvider requireUsable(Long id) {
        AiProvider provider = id == null ? requireDefault() : providerMapper.findById(id);
        if (provider == null) {
            throw new BusinessException("模型配置不存在或已删除");
        }
        if (KIND_EMBEDDING.equals(provider.getProviderKind())) {
            throw new BusinessException("该配置是向量模型，不能用于对话");
        }
        if (provider.getEnabled() == null || provider.getEnabled() != 1) {
            throw new BusinessException("模型已停用，请先在「系统管理 → 模型管理」中启用");
        }
        if (isBlank(provider.getApiKey())) {
            throw new BusinessException("该模型尚未配置 API Key，请在「系统管理 → 模型管理」中补全");
        }
        if (isBlank(provider.getChatModel())) {
            throw new BusinessException("该模型未配置对话模型名");
        }
        return provider;
    }

    @Override
    public AiProvider requireDefault() {
        AiProvider provider = providerMapper.findDefault(KIND_CHAT);
        if (provider == null) {
            throw new BusinessException("尚无可用聊天模型，请先在「系统管理 → 模型管理」中配置");
        }
        return provider;
    }

    /**
     * 向量模型：只从 EMBEDDING 类配置里找，且四项（基址/密钥/模型/维度）必须齐全。
     * 找不到返回 null，由知识库降级到本地余弦/关键词检索。
     */
    @Override
    public AiProvider findEmbeddingProvider() {
        List<AiProvider> providers = providerMapper.findAll(KIND_EMBEDDING);
        for (AiProvider provider : providers) {
            if (provider.getEnabled() == null || provider.getEnabled() != 1) {
                continue;
            }
            if (isBlank(provider.getEmbeddingBaseUrl()) || isBlank(provider.getEmbeddingModel())
                    || isBlank(provider.getEmbeddingApiKey())) {
                continue;
            }
            if (provider.getIsDefault() != null && provider.getIsDefault() == 1) {
                return provider;
            }
        }
        // 没有标默认的，取排序最靠前的可用项
        for (AiProvider provider : providers) {
            if (provider.getEnabled() != null && provider.getEnabled() == 1
                    && !isBlank(provider.getEmbeddingBaseUrl()) && !isBlank(provider.getEmbeddingModel())
                    && !isBlank(provider.getEmbeddingApiKey())) {
                return provider;
            }
        }
        return null;
    }

    /**
     * 视觉模型：从 CHAT 类配置里找，要求启用 + API Key + visionModel 齐全。
     * 优先默认项，其次排序最靠前的可用项；找不到返回 null。
     */
    @Override
    public AiProvider findVisionProvider() {
        List<AiProvider> providers = providerMapper.findAll(KIND_CHAT);
        AiProvider fallback = null;
        for (AiProvider provider : providers) {
            if (provider.getEnabled() == null || provider.getEnabled() != 1) {
                continue;
            }
            if (isBlank(provider.getApiKey()) || isBlank(provider.getVisionModel()) || isBlank(provider.getBaseUrl())) {
                continue;
            }
            if (provider.getIsDefault() != null && provider.getIsDefault() == 1) {
                return provider;
            }
            if (fallback == null) {
                fallback = provider;
            }
        }
        return fallback;
    }

    @Override
    @Transactional
    public Long create(AiProviderSaveDTO dto) {
        AiProvider existing = providerMapper.findByCode(dto.getProviderCode().trim());
        if (existing != null && (existing.getDeleted() == null || existing.getDeleted() == 0)) {
            throw new BusinessException("调用标识已存在: " + dto.getProviderCode());
        }
        AiProvider provider = fill(new AiProvider(), dto);
        provider.setCreateTime(LocalDateTime.now());

        if (existing != null) {
            // 编码复用：复活软删行，避免唯一键冲突，也保留历史 id 引用
            provider.setId(existing.getId());
            providerMapper.revive(provider);
        } else {
            // 该类配置的第一条自动成为默认，避免"配好了却没人选"
            if (providerMapper.findDefault(provider.getProviderKind()) == null) {
                provider.setIsDefault(1);
            }
            providerMapper.insert(provider);
        }

        if (provider.getIsDefault() != null && provider.getIsDefault() == 1) {
            providerMapper.clearDefaultExcept(provider.getId(), provider.getProviderKind());
        }
        return provider.getId();
    }

    @Override
    @Transactional
    public void update(Long id, AiProviderSaveDTO dto) {
        AiProvider current = providerMapper.findById(id);
        if (current == null) {
            throw new BusinessException("模型配置不存在或已删除");
        }
        String newCode = dto.getProviderCode().trim();
        if (!newCode.equals(current.getProviderCode())) {
            AiProvider sameCode = providerMapper.findByCode(newCode);
            if (sameCode != null && !sameCode.getId().equals(id)
                    && (sameCode.getDeleted() == null || sameCode.getDeleted() == 0)) {
                throw new BusinessException("调用标识已存在: " + newCode);
            }
        }
        // 类型不可变更：聊天与向量字段语义不同，混改会留下无法解释的脏配置
        String requestedKind = normalizeKind(dto.getProviderKind());
        if (requestedKind != null && !requestedKind.equals(current.getProviderKind())) {
            throw new BusinessException("配置类型不可变更，如需切换请新建一条配置");
        }

        String previousApiKey = current.getApiKey();
        String previousEmbeddingApiKey = current.getEmbeddingApiKey();
        AiProvider provider = fill(current, dto);
        provider.setProviderKind(current.getProviderKind());
        // 留空 = 沿用原密钥（前端不回传明文）
        if (isBlank(dto.getApiKey())) {
            provider.setApiKey(previousApiKey);
        }
        if (isBlank(dto.getEmbeddingApiKey())) {
            provider.setEmbeddingApiKey(previousEmbeddingApiKey);
        }
        provider.setUpdateTime(LocalDateTime.now());
        providerMapper.update(provider);

        if (provider.getIsDefault() != null && provider.getIsDefault() == 1) {
            providerMapper.clearDefaultExcept(id, provider.getProviderKind());
        }
    }

    @Override
    public void delete(Long id) {
        AiProvider provider = providerMapper.findById(id);
        if (provider == null) {
            throw new BusinessException("模型配置不存在或已删除");
        }
        providerMapper.softDelete(id);
    }

    /** 入参 → 实体（只覆盖当前类型相关的字段；另一类字段由 update 从 current 保留） */
    private AiProvider fill(AiProvider target, AiProviderSaveDTO dto) {
        String kind = normalizeKind(dto.getProviderKind());
        if (kind == null) {
            kind = target.getProviderKind() == null ? KIND_CHAT : target.getProviderKind();
        }

        target.setProviderCode(dto.getProviderCode().trim());
        target.setProviderKind(kind);
        target.setProviderName(dto.getProviderName().trim());
        target.setEnabled(dto.getEnabled() == null ? 1 : dto.getEnabled());
        target.setIsDefault(dto.getIsDefault() == null ? 0 : dto.getIsDefault());
        target.setSort(dto.getSort() == null ? 0 : dto.getSort());
        target.setRemark(dto.getRemark());
        target.setDeleted(0);

        if (KIND_EMBEDDING.equals(kind)) {
            if (isBlank(dto.getEmbeddingBaseUrl())) {
                throw new BusinessException("向量模型必须填写接口基址");
            }
            if (isBlank(dto.getEmbeddingModel())) {
                throw new BusinessException("向量模型必须填写模型名（如 text-embedding-v4）");
            }
            target.setApiType("EMBEDDING");
            // base_url 是 NOT NULL：向量配置同步一份，便于管理页统一展示
            target.setBaseUrl(dto.getEmbeddingBaseUrl().trim());
            target.setEmbeddingBaseUrl(dto.getEmbeddingBaseUrl().trim());
            target.setEmbeddingApiKey(secretCodec.encode(dto.getEmbeddingApiKey()));
            target.setEmbeddingModel(dto.getEmbeddingModel().trim());
            target.setEmbeddingDim(dto.getEmbeddingDim() == null ? 1024 : dto.getEmbeddingDim());
            target.setDefaultThinking(AiThinkingLevel.NONE.getCode());
            return target;
        }

        if (isBlank(dto.getBaseUrl())) {
            throw new BusinessException("聊天模型必须填写接口基址");
        }
        if (isBlank(dto.getChatModel())) {
            throw new BusinessException("聊天模型必须填写模型名（如 deepseek-v4-flash）");
        }
        target.setApiType(AiApiType.of(dto.getApiType()).name());
        target.setBaseUrl(dto.getBaseUrl().trim());
        target.setApiKey(secretCodec.encode(dto.getApiKey()));
        target.setChatModel(dto.getChatModel().trim());
        target.setVisionModel(isBlank(dto.getVisionModel()) ? null : dto.getVisionModel().trim());
        target.setDefaultThinking(AiThinkingLevel.of(dto.getDefaultThinking()).getCode());
        // 聊天配置不再承载向量参数：清空历史混用数据，引导管理员在"向量模型"页单独配置
        target.setEmbeddingBaseUrl(null);
        target.setEmbeddingApiKey(null);
        target.setEmbeddingModel(null);
        if (target.getEmbeddingDim() == null) {
            target.setEmbeddingDim(1024);
        }
        return target;
    }

    private AiProviderVO toVO(AiProvider provider) {
        AiProviderVO vo = new AiProviderVO();
        vo.setId(provider.getId());
        vo.setProviderCode(provider.getProviderCode());
        vo.setProviderKind(provider.getProviderKind());
        vo.setProviderKindLabel(KIND_EMBEDDING.equals(provider.getProviderKind()) ? "向量模型" : "聊天模型");
        vo.setProviderName(provider.getProviderName());
        vo.setApiType(provider.getApiType());
        vo.setApiTypeLabel(KIND_EMBEDDING.equals(provider.getProviderKind())
                ? "OpenAI 兼容 Embedding"
                : AiApiType.of(provider.getApiType()).getLabel());
        vo.setBaseUrl(provider.getBaseUrl());
        vo.setChatModel(provider.getChatModel());
        vo.setVisionModel(provider.getVisionModel());

        String chatMask = secretCodec.mask(provider.getApiKey());
        vo.setApiKeyMask(chatMask);
        vo.setApiKeySet(!isBlank(provider.getApiKey()));

        vo.setEmbeddingBaseUrl(provider.getEmbeddingBaseUrl());
        vo.setEmbeddingModel(provider.getEmbeddingModel());
        vo.setEmbeddingDim(provider.getEmbeddingDim());
        String embeddingMask = secretCodec.mask(provider.getEmbeddingApiKey());
        vo.setEmbeddingKeyMask(embeddingMask);
        vo.setEmbeddingKeySet(!isBlank(provider.getEmbeddingApiKey()));

        vo.setDefaultThinking(provider.getDefaultThinking());
        vo.setDefaultThinkingLabel(AiThinkingLevel.of(provider.getDefaultThinking()).getLabel());
        vo.setEnabled(provider.getEnabled());
        vo.setIsDefault(provider.getIsDefault());
        vo.setSort(provider.getSort());
        vo.setRemark(provider.getRemark());
        vo.setCreateTime(provider.getCreateTime());
        return vo;
    }

    /** 空 → null（列表不过滤）；非法值 → CHAT */
    private static String normalizeKindOrNull(String kind) {
        if (isBlank(kind)) {
            return null;
        }
        return KIND_EMBEDDING.equalsIgnoreCase(kind.trim()) ? KIND_EMBEDDING : KIND_CHAT;
    }

    /** 空 → null（沿用当前类型） */
    private static String normalizeKind(String kind) {
        if (isBlank(kind)) {
            return null;
        }
        return KIND_EMBEDDING.equalsIgnoreCase(kind.trim()) ? KIND_EMBEDDING : KIND_CHAT;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
