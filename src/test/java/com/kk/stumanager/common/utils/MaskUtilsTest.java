package com.kk.stumanager.common.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 脱敏工具单元测试（纯内存，不依赖 Spring / 数据库）。
 *
 * <p>【知识点】工具类的测试要盯住「边界」而不是「正常情况」：
 * null、空串、空白、超短脏数据、已经脱敏过的值——这些才是线上真正会出问题的地方。
 */
@DisplayName("MaskUtils 敏感信息脱敏")
class MaskUtilsTest {

    @Test
    @DisplayName("手机号：11 位保留前3后4")
    void maskPhone_shouldKeep3And4() {
        assertThat(MaskUtils.maskPhone("13800001234")).isEqualTo("138****1234");
        assertThat(MaskUtils.maskPhone("13800000000")).isEqualTo("138****0000");
    }

    @Test
    @DisplayName("手机号：null/空白原样返回（不造出 \"null\" 字符串）")
    void maskPhone_shouldReturnBlankAsIs() {
        assertThat(MaskUtils.maskPhone(null)).isNull();
        assertThat(MaskUtils.maskPhone("")).isEmpty();
        assertThat(MaskUtils.maskPhone("   ")).isEqualTo("   ");
    }

    @Test
    @DisplayName("手机号：长度不足 7 位整体打码（前3后4会重叠=泄露原值）")
    void maskPhone_shouldMaskShortValue() {
        assertThat(MaskUtils.maskPhone("123")).isEqualTo("***");
        assertThat(MaskUtils.maskPhone("123456")).isEqualTo("***");
        // 7 位是「前3+后4」不重叠的最小长度，刚好可以按规则脱敏
        assertThat(MaskUtils.maskPhone("1234567")).isEqualTo("123****4567");
    }

    @Test
    @DisplayName("身份证：保留前4后4；不足 8 位原样返回（沿用历史口径）")
    void maskIdCard_shouldKeep4And4() {
        assertThat(MaskUtils.maskIdCard("110101199001011234")).isEqualTo("1101********1234");
        assertThat(MaskUtils.maskIdCard("123")).isEqualTo("123");
        assertThat(MaskUtils.maskIdCard(null)).isNull();
    }

    @Test
    @DisplayName("isMasked：识别脱敏串（写路径用它防脏数据回写）")
    void isMasked_shouldDetectPlaceholder() {
        assertThat(MaskUtils.isMasked("138****1234")).isTrue();
        assertThat(MaskUtils.isMasked("1101********1234")).isTrue();
        assertThat(MaskUtils.isMasked("13800001234")).isFalse();
        assertThat(MaskUtils.isMasked(null)).isFalse();
        assertThat(MaskUtils.isMasked("")).isFalse();
    }

    @Test
    @DisplayName("脱敏幂等：脱敏两次结果不变")
    void maskPhone_shouldBeIdempotent() {
        String once = MaskUtils.maskPhone("13800001234");
        assertThat(MaskUtils.maskPhone(once)).isEqualTo(once);
    }
}
