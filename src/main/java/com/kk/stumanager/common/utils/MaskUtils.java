package com.kk.stumanager.common.utils;

/**
 * 敏感信息输出保护。脱敏只在生成响应时进行，数据库仍存储业务所需原值。
 * 编辑表单回传的星号占位值必须由写入服务通过 {@link #isMasked(String)} 拦截，
 * 否则会覆盖真实信息。手机号目前不在此处脱敏；变更策略时需同步检查接口和编辑流程。
 */
public final class MaskUtils {

    /** 身份证打码模板：保留前 4 位、后 4 位（1101********1234） */
    private static final String ID_CARD_MASK = "********";

    private MaskUtils() {
    }

    /**
     * 身份证号脱敏：保留前 4 位与后 4 位（与 {@code StuStudentServiceImpl} 原实现口径一致）。
     *
     * @param idCard 明文身份证号，可空
     * @return 脱敏后的身份证号；长度不足 8 位时原样返回（历史实现口径，避免改变既有测试预期）
     */
    public static String maskIdCard(String idCard) {
        if (idCard == null || idCard.length() < 8) {
            return idCard;
        }
        return idCard.substring(0, 4) + ID_CARD_MASK + idCard.substring(idCard.length() - 4);
    }

    /**
     * 判断一个值是否已经是脱敏串（含 {@code *}）。
     *
     * 写路径用它兜底：前端把脱敏后的占位值原样提交回来时，必须「保持原值」而不是写库，
     * 否则数据库会被 {@code 138****0001} 这类脏数据污染。
     *
     * @param value 待判断的值，可空
     * @return true = 该值看起来已脱敏，不应作为真实数据写库
     */
    public static boolean isMasked(String value) {
        return value != null && value.indexOf('*') >= 0;
    }
}
