package com.kk.stumanager.modules.student.entity;

import com.kk.stumanager.common.exception.BusinessException;

/** 学生档案政治面貌的统一写入口径；兼容旧预备党员文案。 */
public final class StudentPoliticalStatus {
    public static final String MASSES = "群众";
    public static final String LEAGUE = "共青团员";
    public static final String PROBATIONARY = "中共党员（预备党员）";
    public static final String MEMBER = "中共党员";

    private StudentPoliticalStatus() { }

    public static String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        return switch (value.trim()) {
            case MASSES -> MASSES;
            case LEAGUE -> LEAGUE;
            case "中共预备党员", "预备党员", "中共党员(预备党员)", PROBATIONARY -> PROBATIONARY;
            case "正式党员", MEMBER -> MEMBER;
            default -> throw new BusinessException("政治面貌只能填：群众、共青团员、中共党员（预备党员）、中共党员");
        };
    }
}
