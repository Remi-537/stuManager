package com.kk.stumanager.modules.ai.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模型调用配置（ai_provider 表）。
 *
 * 【一个配置同时管两条链路】
 *  - 对话：base_url + api_key + chat_model；
 *  - 向量：embedding_base_url + embedding_api_key + embedding_model + embedding_dim。
 *  之所以放一张表：管理员在一处填完即可跑通"对话 + 知识库检索"，不用在两页之间来回找对应关系；
 *  两条链路的密钥允许不同（例如对话用 DeepSeek、向量用阿里百炼）。
 *
 * 【密钥不出网】VO 只回传"是否已配置 + 掩码"，原始 apiKey 永不返回前端。
 */
@Data
public class AiProvider {

    /** 主键 */
    private Long id;

    /** 调用标识（业务唯一，软删不占位） */
    private String providerCode;

    /** 用途：CHAT 聊天模型 / EMBEDDING 向量模型 */
    private String providerKind;

    /** 显示名称 */
    private String providerName;

    /** 协议类型：CHAT_COMPLETIONS / RESPONSES / DASHSCOPE */
    private String apiType;

    /** 对话接口基址 */
    private String baseUrl;

    /** 对话 API Key（Jasypt 可用时加密） */
    private String apiKey;

    /** 对话模型名（如 deepseek-v4-flash） */
    private String chatModel;

    /** 视觉识别模型名（如 deepseek-flash；留空则不支持截图识别） */
    private String visionModel;

    /** 向量接口基址 */
    private String embeddingBaseUrl;

    /** 向量 API Key */
    private String embeddingApiKey;

    /** 向量模型名（如 text-embedding-v4） */
    private String embeddingModel;

    /** 向量维度 */
    private Integer embeddingDim;

    /** 默认思考强度：none/low/high/max */
    private String defaultThinking;

    /** 启用：0停用 1启用 */
    private Integer enabled;

    /** 默认调用：0否 1是 */
    private Integer isDefault;

    /** 显示排序 */
    private Integer sort;

    /** 备注 */
    private String remark;

    /** 逻辑删除 */
    private Integer deleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
