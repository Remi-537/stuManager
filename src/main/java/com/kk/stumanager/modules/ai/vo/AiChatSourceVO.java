package com.kk.stumanager.modules.ai.vo;

import lombok.Data;

/**
 * 检索命中的参考资料（对话面板展示"依据"，让回答可追溯）。
 */
@Data
public class AiChatSourceVO {

    private Long docId;

    private String docName;

    /** 命中的片段（截断到 120 字，避免把整段原文塞进界面） */
    private String snippet;

    /** 相似度得分（余弦或 Redis 相似度，越高越相关） */
    private Double score;
}
