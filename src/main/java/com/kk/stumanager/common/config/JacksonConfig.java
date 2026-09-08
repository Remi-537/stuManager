package com.kk.stumanager.common.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.module.SimpleModule;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Jackson 时间格式配置（第 29 课整改：危机上报报"无法反序列化 LocalDateTime"）。
 *
 * 【背景】后端默认只认 ISO-8601（`2026-09-09T01:04:00`，T 分隔）。
 * 前端日期控件与手拼默认值很容易产出空格分隔（`2026-09-09 01:04:00`），
 * 一到后端就 400：`Text '2026-09-09 01:04:00' could not be parsed at index 10`。
 *
 * 【取舍】前端已统一用 ISO；但接口是对外契约，多接受一种常见写法能显著降低联调摩擦，
 * 因此这里做**兼容反序列化**：ISO / 空格（含秒）/ 空格（不含秒）三种都收。
 * 序列化仍保持 ISO（前端展示层自行把 T 换成空格）。
 *
 * 【为什么不用 spring.jackson.date-format】该配置只作用于 java.util.Date，
 * 对 java.time.* 无效——必须注册 deserializer 或加 @JsonFormat，这里选前者（一处生效、全项目受益）。
 *
 * 【Spring Boot 4 / Jackson 3 注意】包名是 tools.jackson.*，扩展点是
 * JsonMapperBuilderCustomizer + SimpleModule，与 Boot 3 的 Jackson2ObjectMapperBuilderCustomizer 不同。
 */
@Configuration
public class JacksonConfig {

    @Bean
    public JsonMapperBuilderCustomizer flexibleLocalDateTime() {
        return builder -> {
            SimpleModule module = new SimpleModule("flexible-local-date-time");
            module.addDeserializer(LocalDateTime.class, new FlexibleLocalDateTimeDeserializer());
            builder.addModule(module);
        };
    }

    /** 兼容 ISO 与空格两种 LocalDateTime 文本 */
    static class FlexibleLocalDateTimeDeserializer extends ValueDeserializer<LocalDateTime> {

        private static final List<DateTimeFormatter> FORMATS = List.of(
                DateTimeFormatter.ISO_LOCAL_DATE_TIME,                       // 2026-09-09T01:04:00
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),          // 2026-09-09 01:04:00
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")              // 2026-09-09 01:04
        );

        @Override
        public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt) {
            String text = p.getString();
            if (text == null || text.isBlank()) {
                return null;
            }
            String value = text.trim();
            for (DateTimeFormatter formatter : FORMATS) {
                try {
                    return LocalDateTime.parse(value, formatter);
                } catch (DateTimeParseException ignored) {
                    // 换下一种格式继续尝试
                }
            }
            throw new InvalidFormatException(p,
                    "时间格式应为 yyyy-MM-ddTHH:mm:ss 或 yyyy-MM-dd HH:mm:ss", value, LocalDateTime.class);
        }
    }
}
