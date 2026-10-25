package com.kk.stumanager.common.utils;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;

import java.time.LocalDate;

/**
 * 学年口径工具：9/1 ~ 次年 8/31，文本形如 2026-2027。
 *
 * 活动、PU 流水、综测三处共用同一份判定，避免各自复制粘贴导致跨年归属不一致。
 */
public final class AcademicYearUtils {

    private AcademicYearUtils() {
    }

    /** 当前学年（按服务器当天日期推导）。 */
    public static String current() {
        return of(LocalDate.now());
    }

    /** 按发生日期推导学年：9 月及以后算新学年，1~8 月算上一学年。 */
    public static String of(LocalDate date) {
        int year = date.getYear();
        int start = date.getMonthValue() >= 9 ? year : year - 1;
        return start + "-" + (start + 1);
    }

    /** 校验格式与连续性：必须是 xxxx-xxxx 且后一段 = 前一段 + 1。 */
    public static boolean isValid(String academicYear) {
        if (academicYear == null) {
            return false;
        }
        String value = academicYear.trim();
        if (!value.matches("^\\d{4}-\\d{4}$")) {
            return false;
        }
        int start = Integer.parseInt(value.substring(0, 4));
        int end = Integer.parseInt(value.substring(5, 9));
        return end == start + 1;
    }

    /** 规范化：空白取当前学年；非法直接 400，避免脏学年混入统计。 */
    public static String normalizeOrDefault(String academicYear) {
        if (academicYear == null || academicYear.isBlank()) {
            return current();
        }
        return normalize(academicYear);
    }

    /** 规范化必填学年；非法抛 400。 */
    public static String normalize(String academicYear) {
        if (!isValid(academicYear)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "学年格式应为 2026-2027");
        }
        return academicYear.trim();
    }
}
