package com.kk.stumanager.common.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 脱敏工具单元测试（纯内存，不依赖 Spring / 数据库）。
 *
 * 【知识点】工具类的测试要盯住「边界」而不是「正常情况」：
 * null、空串、空白、超短脏数据、已经脱敏过的值——这些才是线上真正会出问题的地方。
 *
 * 【第 56 课同步】手机号脱敏已下线（业务决定：手机号按原值返回，见 db759d8/5a1b676），
 * 本测试类相应移除 maskPhone 用例 —— 工具类没有的能力不该继续被断言，
 * 否则 src/test 编译失败会连带整个回归套件跑不起来（本次实测踩到）。
 */
@DisplayName("MaskUtils 敏感信息脱敏")
class MaskUtilsTest {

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
    @DisplayName("身份证脱敏幂等：脱敏两次结果不变")
    void maskIdCard_shouldBeIdempotent() {
        String once = MaskUtils.maskIdCard("110101199001011234");
        assertThat(MaskUtils.maskIdCard(once)).isEqualTo(once);
    }
}
