package com.kk.stumanager.modules.ai.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模型配置出参：**不含任何原始密钥**，只回传"是否配置 + 掩码"。
 */
@Data
public class AiProviderVO {

    private Long id;

    private String providerCode;

    /** CHAT 聊天模型 / EMBEDDING 向量模型 */
    private String providerKind;

    private String providerKindLabel;

    private String providerName;

    private String apiType;

    private String apiTypeLabel;

    private String baseUrl;

    private String chatModel;

    /** 视觉识别模型名 */
    private String visionModel;

    /** 对话密钥是否已配置 */
    private Boolean apiKeySet;

    /** 对话密钥掩码（如 sk-****9f2a），空串表示未配置 */
    private String apiKeyMask;

    private String embeddingBaseUrl;

    private String embeddingModel;

    private Integer embeddingDim;

    private Boolean embeddingKeySet;

    private String embeddingKeyMask;

    private String defaultThinking;

    private String defaultThinkingLabel;

    private Integer enabled;

    private Integer isDefault;

    private Integer sort;

    private String remark;

    private LocalDateTime createTime;
}
