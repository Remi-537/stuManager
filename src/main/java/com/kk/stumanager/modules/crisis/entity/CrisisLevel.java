package com.kk.stumanager.modules.crisis.entity;

/**
 * 突发事件等级枚举（第 26 课）：一般(1) &lt; 较大(2) &lt; 重大(3) &lt; 特别重大(4)。
 *
 * 【知识点：把"业务阈值"写进枚举】等级决定两件事：
 *   ① 是否触发即时通知（重大及以上必须通知书记/管理员）；
 *   ② 统计与研判的分级口径。
 * 把阈值封装成 `isMajor()` 方法而不是散落 `level >= 3` 的判断，
 * 将来阈值调整（比如"较大也要通知"）只改一处。
 */
public enum CrisisLevel {

    GENERAL(1, "一般"),
    LARGER(2, "较大"),
    MAJOR(3, "重大"),
    SEVERE(4, "特别重大");

    private final int code;
    private final String text;

    CrisisLevel(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    public static CrisisLevel of(int code) {
        for (CrisisLevel l : values()) {
            if (l.code == code) {
                return l;
            }
        }
        throw new IllegalArgumentException("未知的危机事件等级: " + code);
    }

    /** 重大及以上：需要即时通知书记/管理员 */
    public boolean isMajor() {
        return code >= MAJOR.code;
    }
}
