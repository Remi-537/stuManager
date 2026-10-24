package com.kk.stumanager.modules.notice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 公告新建/编辑入参（第 44 课⑥）。
 */
@Data
public class NoticeCreate {

    /** 标题（必填，≤100 字） */
    /** 业务字段：title */
    @NotBlank(message = "标题不能为空")
    @Size(max = 100, message = "标题最长 100 个字符")
    private String title;

    /** 正文（必填，≤5000 字） */
    /** 业务字段：content */
    @NotBlank(message = "正文不能为空")
    @Size(max = 5000, message = "正文最长 5000 个字符")
    private String content;

    /** 类型（必填：1公告 2通知 3紧急） */
    /** 业务字段：noticeType */
    @NotNull(message = "类型不能为空")
    private Integer noticeType;

    /** 保存后是否立即发布（true=存完直接发布；false=存草稿） */
    /** 业务字段：publishNow */
    private Boolean publishNow;

    /** 附件列表（可空；最多 10 个，地址须为上传接口返回值） */
    /** 业务字段：attachments */
    @Size(max = 10, message = "最多上传 10 个附件")
    private List<NoticeAttachmentInput> attachments;
}
