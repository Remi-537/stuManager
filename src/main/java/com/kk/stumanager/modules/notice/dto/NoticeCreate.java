package com.kk.stumanager.modules.notice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 公告新建/编辑入参（第 44 课⑥）。
 */
@Data
public class NoticeCreate {

    /** 标题（必填，≤100 字） */
    @NotBlank(message = "标题不能为空")
    @Size(max = 100, message = "标题最长 100 个字符")
    private String title;

    /** 正文（必填，≤5000 字） */
    @NotBlank(message = "正文不能为空")
    @Size(max = 5000, message = "正文最长 5000 个字符")
    private String content;

    /** 类型（必填：1公告 2通知 3紧急） */
    @NotNull(message = "类型不能为空")
    private Integer noticeType;

    /** 保存后是否立即发布（true=存完直接发布；false=存草稿） */
    private Boolean publishNow;
}
