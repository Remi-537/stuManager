package com.kk.stumanager.modules.ai.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识库文档出参（状态用中文标签回传，避免前端各写一套映射）。
 */
@Data
public class AiKnowledgeDocVO {

    private Long id;

    /** 0未发布；1已审核为所有登录用户可用的公共问答资料。 */
    private Integer chatPublished;

    private String docName;

    private String fileName;

    private String fileExt;

    private Long fileSize;

    private Integer chunkCount;

    private Integer charCount;

    /** 0待处理 1解析中 2已入库 3失败 */
    private Integer status;

    /** 状态中文标签 */
    private String statusLabel;

    private String errorMsg;

    private LocalDateTime createTime;

    /** 状态标签 → 文案的唯一来源 */
    public static String labelOf(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case 0 -> "排队中";
            case 1 -> "解析中";
            case 2 -> "已入库";
            case 3 -> "失败";
            default -> "未知";
        };
    }
}
