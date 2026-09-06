package com.kk.stumanager.module.system.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内消息实体：与 sys_message 表一一对应。
 *
 * 本课知识点（消息的不可变设计）：
 * title/content 只在 insert 时写入，之后永不 update——已读状态用单独的 is_read 列维护。
 * 好处：消息是"通知事实"，事实不可篡改；只有"读没读"这个接收人自己的状态是可变的。
 */
@Data
public class SysMessage {

    /** 主键 */
    private Long id;

    /** 接收人ID（→sys_user.id） */
    private Long userId;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 是否已读：0未读 1已读 */
    private Integer isRead;

    /** 创建时间 */
    private LocalDateTime createTime;
}
