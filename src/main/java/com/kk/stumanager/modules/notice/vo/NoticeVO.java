package com.kk.stumanager.modules.notice.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 公告列表/详情返回（第 44 课⑥）。
 */
@Data
public class NoticeVO {

    /** 公告 ID */
    /** 记录ID */
    private Long id;

    /** 标题 */
    /** 业务字段：title */
    private String title;

    /** 正文（列表也带回：详情页用；列表页前端截断显示） */
    /** 业务字段：content */
    private String content;

    /** 类型码：1公告 2通知 3紧急 */
    /** 业务字段：noticeType */
    private Integer noticeType;

    /** 类型文案 */
    /** 业务字段：noticeTypeText */
    private String noticeTypeText;

    /** 状态码：0草稿/已撤回 1已发布 */
    /** 状态编码，按当前业务字典取值 */
    private Integer status;

    /** 状态文案 */
    /** 状态文案 */
    private String statusText;

    /** 发布人姓名（JOIN sys_user） */
    /** 业务字段：publisherName */
    private String publisherName;

    /** 归属学院 ID（NULL=全校可见） */
    /** 业务字段：collegeId */
    private Long collegeId;

    /** 归属学院名称（JOIN；NULL 显示"全校"） */
    /** 学院名称 */
    private String collegeName;

    /** 发布时间（可空=从未发布） */
    /** 业务字段：publishTime */
    private LocalDateTime publishTime;

    /** 创建时间 */
    /** 业务字段：createTime */
    private LocalDateTime createTime;

    /** 附件列表（详情返回；列表不填充，按需查询） */
    /** 业务字段：attachments */
    private List<NoticeAttachmentVO> attachments;
}
