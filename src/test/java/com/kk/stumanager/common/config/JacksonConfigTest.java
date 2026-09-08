package com.kk.stumanager.common.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Jackson 时间格式兼容测试（第 29 课整改：危机上报空格格式 400）。
 *
 * 验证：ISO（T 分隔）、空格含秒、空格不含秒三种写法都能反序列化成 LocalDateTime。
 */
@SpringBootTest
@DisplayName("Jackson 时间格式兼容测试")
class JacksonConfigTest {

    @Autowired
    private JsonMapper jsonMapper;

    /** 测试用载体（record：Jackson 3 原生支持） */
    record Holder(LocalDateTime time) {
    }

    @Test
    @DisplayName("LocalDateTime-ISO/空格(含秒)/空格(不含秒) 三种格式均可解析")
    void shouldParseBothIsoAndSpaceFormats() {
        LocalDateTime expected = LocalDateTime.of(2026, 9, 9, 1, 4, 0);

        assertThat(jsonMapper.readValue("{\"time\":\"2026-09-09T01:04:00\"}", Holder.class).time())
                .isEqualTo(expected);
        assertThat(jsonMapper.readValue("{\"time\":\"2026-09-09 01:04:00\"}", Holder.class).time())
                .isEqualTo(expected);
        assertThat(jsonMapper.readValue("{\"time\":\"2026-09-09 01:04\"}", Holder.class).time())
                .isEqualTo(expected);
    }

    @Test
    @DisplayName("LocalDateTime-空值返回 null，非法格式抛异常")
    void shouldHandleNullAndInvalid() {
        assertThat(jsonMapper.readValue("{\"time\":null}", Holder.class).time()).isNull();
        assertThat(jsonMapper.readValue("{\"time\":\"\"}", Holder.class).time()).isNull();
        try {
            jsonMapper.readValue("{\"time\":\"2026/09/09 01:04\"}", Holder.class);
            throw new AssertionError("非法格式应当抛异常");
        } catch (Exception e) {
            assertThat(e.getMessage()).contains("时间格式");
        }
    }
}
