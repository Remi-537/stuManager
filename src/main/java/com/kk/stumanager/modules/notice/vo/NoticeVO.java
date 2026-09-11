package com.kk.stumanager.modules.notice.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 公告列表/详情返回（第 44 课⑥）。
 */
@Data
public class NoticeVO {

    /** 公告 ID */
    private Long id;

    /** 标题 */
    private String title;

    /** 正文（列表也带回：详情页用；列表页前端截断显示） */
    private String content;

    /** 类型码：1公告 2通知 3紧急 */
    private Integer noticeType;

    /** 类型文案 */
    private String noticeTypeText;

    /** 状态码：0草稿/已撤回 1已发布 */
    private Integer status;

    /** 状态文案 */
    private String statusText;

    /** 发布人姓名（JOIN sys_user） */
    private String publisherName;

    /** 归属学院 ID（NULL=全校可见） */
    private Long collegeId;

    /** 归属学院名称（JOIN；NULL 显示"全校"） */
    private String collegeName;

    /** 发布时间（可空=从未发布） */
    private LocalDateTime publishTime;

    /** 创建时间 */
    private LocalDateTime createTime;
}
