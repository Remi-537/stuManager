package com.kk.stumanager.modules.notice.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 公告通知实体（第 44 课⑥）。
 *
 * 状态只有两个值（0草稿/已撤回、1已发布）却仍建枚举+转移表：
 * "撤回=回到草稿"是业务动作不是布尔翻转，转移表把"发布/撤回/删除"的合法边界写死（第 36 课 CAS 口径）。
 */
@Data
public class Notice {

    /** 主键 ID */
    private Long id;

    /** 标题（≤100 字） */
    private String title;

    /** 正文（≤5000 字，纯文本换行渲染） */
    private String content;

    /** 类型：1公告 2通知 3紧急（NoticeType 枚举码） */
    private Integer noticeType;

    /** 状态：0草稿/已撤回 1已发布（NoticeStatus 枚举码） */
    private Integer status;

    /** 发布人（sys_user.id） */
    private Long publisherId;

    /** 归属学院：教师发布=本院；NULL=admin 发布的"全校可见" */
    private Long collegeId;

    /** 最近一次发布时间（撤回不清空，留痕） */
    private LocalDateTime publishTime;

    /** 逻辑删除：0正常 1已删除（回收站） */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}