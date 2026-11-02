package com.kk.stumanager.modules.ai.vo;

import lombok.Data;

/**
 * 检索命中的参考资料（对话面板展示"依据"，让回答可追溯）。
 */
@Data
public class AiChatSourceVO {

    private Long docId;

    private String docName;

    /** 命中片段（列表展示用，截断到 200 字） */
    private String snippet;

    /** 预览用正文（含邻块合并，截断到 800 字） */
    private String content;

    /** 相似度得分（余弦或 Redis 相似度，越高越相关） */
    private Double score;
}
