package com.kk.stumanager.modules.system.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内消息实体：与 sys_message 表一一对应。
 *
 * 标题与内容只在新增时写入、之后不可修改；已读状态单独维护。
 */
@Data
public class SysMessage {

    /** 主键 */
    private Long id;

    /** 接收人 ID */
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
