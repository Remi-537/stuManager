package com.kk.stumanager.common.utils;

/**
 * 敏感信息脱敏工具类（安全红线：敏感字段不出网）。
 *
 * <p>【知识点】脱敏放在「出参转换」这一步做，而不是在入库时做——
 * 数据库里必须保留明文（辅导员要联系学生、要核对身份证），
 * 只在数据离开服务端、进入浏览器/接口文档时才打码。
 * 所以脱敏代码的典型位置是 Service 组装 VO 的那几行，而不是 Mapper / 实体。
 *
 * <p>【知识点】脱敏后的值一旦被前端回显到「编辑表单」再提交，就会把 {@code 138****0001}
 * 当成真实手机号写回数据库（脏数据）。因此写路径必须用 {@link #isMasked(String)} 识别并跳过，
 * 见 {@code StuStudentServiceImpl#update} 与 {@code SysUserServiceImpl#update}。
 */
public final class MaskUtils {

    /** 手机号打码模板：保留前 3 位、后 4 位（138****0001） */
    private static final String PHONE_MASK = "****";

    /** 身份证打码模板：保留前 4 位、后 4 位（1101********1234） */
    private static final String ID_CARD_MASK = "********";

    /** 工具类：禁止实例化（全是静态方法） */
    private MaskUtils() {
    }

    /**
     * 手机号脱敏：保留前 3 位与后 4 位，中间固定 4 个星号。
     *
     * <ul>
     *   <li>{@code 13800000001} → {@code 138****0001}</li>
     *   <li>null / 空白 → 原样返回（null 就是 null，不要造出 {@code "null"} 字符串）</li>
     *   <li>长度不足 7 位（如脏数据 {@code "123"}）→ 整体打码为 {@code ***}，避免「前3后4」重叠把原值泄露出去</li>
     * </ul>
     *
     * @param phone 明文手机号，可空
     * @return 脱敏后的手机号；已是脱敏值时再调用也不会变化
     */
    public static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return phone;
        }
        String value = phone.trim();
        // 长度不足：前 3 与后 4 会重叠，重叠即等于泄露原值，直接整体打码
        if (value.length() < 7) {
            return "***";
        }
        return value.substring(0, 3) + PHONE_MASK + value.substring(value.length() - 4);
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
     * <p>写路径用它兜底：前端把脱敏后的占位值原样提交回来时，必须「保持原值」而不是写库，
     * 否则数据库会被 {@code 138****0001} 这类脏数据污染。
     *
     * @param value 待判断的值，可空
     * @return true = 该值看起来已脱敏，不应作为真实数据写库
     */
    public static boolean isMasked(String value) {
        return value != null && value.indexOf('*') >= 0;
    }
}
