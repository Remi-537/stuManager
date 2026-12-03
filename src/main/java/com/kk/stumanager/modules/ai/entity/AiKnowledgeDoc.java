package com.kk.stumanager.modules.ai.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识库文档（ai_knowledge_doc 表）。
 *
 * 【状态机】0 待处理 → 1 解析中 → 2 已入库 / 3 失败。
 * 上传接口只负责落一行 status=0 并立即返回，解析与向量化在后台线程推进，
 * 这样前端能拿到"上传进度 + 解析状态"两段反馈，而不是干等一个长请求。
 */
@Data
public class AiKnowledgeDoc {

    private Long id;

    /** 0未发布；1已审核为所有登录用户可用的公共问答资料。 */
    private Integer chatPublished;

    /** 文档显示名（默认取文件名去扩展名） */
    private String docName;

    /** 原始文件名 */
    private String fileName;

    /** 扩展名（小写） */
    private String fileExt;

    /** 文件字节数 */
    private Long fileSize;

    /** SHA-256，用于重复上传检测 */
    private String contentHash;

    /** 分块数 */
    private Integer chunkCount;

    /** 正文字符数 */
    private Integer charCount;

    /** 状态：0待处理 1解析中 2已入库 3失败 */
    private Integer status;

    /** 失败原因 */
    private String errorMsg;

    /** 上传人 */
    private Long uploaderId;

    private Integer deleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
