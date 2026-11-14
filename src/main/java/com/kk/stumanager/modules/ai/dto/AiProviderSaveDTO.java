package com.kk.stumanager.modules.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 模型配置新增/修改入参。
 *
 * 【校验分层】格式校验用注解（空值、长度、范围），业务规则（编码查重、默认唯一）在 Service。
 * apiKey 允许为空：编辑时前端不回传明文，留空表示"沿用原值"。
 */
@Data
public class AiProviderSaveDTO {

    /** 调用标识：英文小写 + 连字符，全局唯一 */
    @NotBlank(message = "调用标识不能为空")
    @Size(max = 50, message = "调用标识不超过 50 个字符")
    private String providerCode;

    @NotBlank(message = "模型名称不能为空")
    @Size(max = 50, message = "模型名称不超过 50 个字符")
    private String providerName;

    /** 用途：CHAT 聊天模型 / EMBEDDING 向量模型；为空按 CHAT */
    private String providerKind;

    /** CHAT_COMPLETIONS / RESPONSES / DASHSCOPE（向量配置可不填） */
    private String apiType;

    /** 聊天接口基址（向量配置可不填，由 Service 按 kind 分支校验） */
    private String baseUrl;

    /** 留空 = 沿用原密钥（新增时留空表示暂不配置） */
    @Size(max = 500, message = "API Key 过长")
    private String apiKey;

    @Size(max = 100, message = "对话模型名不超过 100 个字符")
    private String chatModel;

    /** 视觉识别模型名（如 deepseek-flash；留空表示不启用截图识别） */
    @Size(max = 100, message = "视觉模型名不超过 100 个字符")
    private String visionModel;

    @Size(max = 200, message = "向量接口基址不超过 200 个字符")
    private String embeddingBaseUrl;

    @Size(max = 500, message = "向量 API Key 过长")
    private String embeddingApiKey;

    @Size(max = 100, message = "向量模型名不超过 100 个字符")
    private String embeddingModel;

    /** 向量维度：必须与向量模型输出一致，否则检索全错 */
    @Min(value = 64, message = "向量维度至少 64")
    @Max(value = 4096, message = "向量维度最大 4096")
    private Integer embeddingDim;

    /** none / low / high / max */
    private String defaultThinking;

    /** 0停用 1启用 */
    @Min(value = 0, message = "启用标记只能为 0 或 1")
    @Max(value = 1, message = "启用标记只能为 0 或 1")
    private Integer enabled;

    /** 0否 1是 */
    @Min(value = 0, message = "默认标记只能为 0 或 1")
    @Max(value = 1, message = "默认标记只能为 0 或 1")
    private Integer isDefault;

    private Integer sort;

    @Size(max = 500, message = "备注不超过 500 个字符")
    private String remark;
}
