package com.kk.stumanager.modules.ai.vo;

import lombok.Data;

/**
 * 对话面板用的模型下拉项（登录用户可见，不涉及密钥）。
 */
@Data
public class AiProviderOptionVO {

    private Long id;

    private String providerName;

    private String chatModel;

    private String apiType;

    /** 该模型的默认思考等级，前端用来初始化选择器 */
    private String defaultThinking;

    /** 是否全局默认：0否 1是（前端打开面板时优先选中） */
    private Integer isDefault;
}
