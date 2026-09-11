package com.kk.stumanager.modules.notice.entity;

import java.util.Map;
import java.util.Set;

/**
 * 公告状态枚举 + 转移表（第 44 课⑥）。
 *
 * 草稿(0) ──发布──> 已发布(1) ──撤回──> 草稿(0，可再编辑重发)
 * 删除只允许草稿态（已发布的先撤回再删）——发布出去的话不能被"抹掉"，只能撤回。
 */
public enum NoticeStatus {

    DRAFT(0, "草稿"),
    PUBLISHED(1, "已发布");

    private final int code;
    private final String text;

    NoticeStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static NoticeStatus of(int code) {
        for (NoticeStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        throw new IllegalArgumentException("未知的公告状态: " + code);
    }

    /** 编码→文案 空安全翻译（四件套惯例） */
    public static String textOf(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (NoticeStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知";
    }

    /** 转移表：发布/撤回互为逆操作；已发布不能直接删（先撤回） */
    private static final Map<NoticeStatus, Set<NoticeStatus>> ALLOWED = Map.of(
            DRAFT, Set.of(PUBLISHED),
            PUBLISHED, Set.of(DRAFT)
    );

    /** 当前状态能否流转到 target */
    public boolean canTransitTo(NoticeStatus target) {
        Set<NoticeStatus> allowed = ALLOWED.get(this);
        return allowed != null && allowed.contains(target);
    }
}
