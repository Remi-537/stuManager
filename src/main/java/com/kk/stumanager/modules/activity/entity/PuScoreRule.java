package com.kk.stumanager.modules.activity.entity;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * PU 分值口径（第 60 课）——全站唯一的校验入口。
 *
 * 【口径】0.5 步进、0~20、0 = 不计分。
 * 与请假"0.5 天步进"是同一套习惯，学生和老师不用重新理解一套规则。
 *
 * 【为什么必须是独立的一处】分值规则同时被"管理员配档位""发布者配活动覆盖分""活动兜底单值"
 * 三条写入路径使用；三处各写一遍，早晚出现"档位能填 0.3、活动覆盖不能"这种不一致。
 */
public final class PuScoreRule {

    /** 分值上限 */
    private static final BigDecimal MAX = new BigDecimal("20");

    /** 分值步进 */
    private static final BigDecimal STEP = new BigDecimal("0.5");

    private PuScoreRule() {
    }

    /**
     * 校验并规范化分值。
     *
     * @param score     分值（非空）
     * @param fieldName 字段名（报错文案用，让用户知道是哪一项填错了）
     * @return 规范到一位小数的分值（1 → 1.0）
     * @throws BusinessException 为空、越界或不是 0.5 的整数倍
     */
    public static BigDecimal normalize(BigDecimal score, String fieldName) {
        if (score == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, fieldName + "不能为空");
        }
        if (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(MAX) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, fieldName + "须在 0~20 之间");
        }
        // remainder 用 compareTo 判零：BigDecimal 的 equals("0.0","0") 是 false，用 equals 会误杀合法值
        if (score.remainder(STEP).compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    fieldName + "须为 0.5 的整数倍（如 0.5 / 1 / 1.5）");
        }
        return score.setScale(1, RoundingMode.HALF_UP);
    }

    /**
     * 可空版本的校验：null 直接放行返回 null。
     *
     * <p>用于"活动该档位可空 = 取档位默认值"这类场景——空值有业务含义，不该被当成错误。
     *
     * @param score     分值（可空）
     * @param fieldName 字段名
     * @return 规范化后的分值；入参为空则返回 null
     */
    public static BigDecimal normalizeNullable(BigDecimal score, String fieldName) {
        return score == null ? null : normalize(score, fieldName);
    }
}
