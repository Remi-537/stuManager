package com.kk.stumanager.common.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 通用 Redis 读缓存（P1-2 性能整改，第 79 课）。
 *
 * 【定位】只服务「读多写少、允许短暂陈旧」的数据：角色/权限聚合、仪表盘汇总。
 * 写路径与鉴权放行判断（登录 nonce、失败计数、Sa-Token 会话）不经过这里。
 *
 * 【三条铁律】
 *   1. 缓存永不阻断业务：读未命中/Redis 宕机/反序列化失败一律返回 null，调用方回源查库；
 *   2. 写即删失效：写入方（角色/菜单/用户变更）负责删键，陈旧窗口最长 = TTL（60 秒）；
 *   3. 开关随 app.redis.enabled：关闭时本组件退化为直通（get 恒 null），单测/无 Redis 本地调试不受影响。
 */
@Component
public class RedisCacheStore {

    private static final Logger log = LoggerFactory.getLogger(RedisCacheStore.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final boolean enabled;

    public RedisCacheStore(StringRedisTemplate redis, ObjectMapper objectMapper,
                           @Value("${app.redis.enabled:true}") boolean enabled) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
    }

    /** 读对象缓存；未命中返回 null（注意：返回 null 不代表业务异常，调用方直接回源即可） */
    public <T> T get(String key, Class<T> type) {
        if (!enabled) {
            return null;
        }
        try {
            String json = redis.opsForValue().get(key);
            return json == null ? null : objectMapper.readValue(json, type);
        } catch (Exception e) {
            log.warn("读缓存失败，回源查库: key={}", key, e);
            return null;
        }
    }

    /** 读字符串列表缓存（角色码/权限码）；未命中返回 null，缓存了空列表则返回空列表 */
    public List<String> getStringList(String key) {
        if (!enabled) {
            return null;
        }
        try {
            String json = redis.opsForValue().get(key);
            return json == null ? null : Arrays.asList(objectMapper.readValue(json, String[].class));
        } catch (Exception e) {
            log.warn("读缓存失败，回源查库: key={}", key, e);
            return null;
        }
    }

    /** 写缓存；失败只记日志（下次读取自动回源，不影响业务正确性） */
    public void put(String key, Object value, Duration ttl) {
        if (!enabled) {
            return;
        }
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(value), ttl);
        } catch (Exception e) {
            log.warn("写缓存失败: key={}", key, e);
        }
    }

    /** 删除单个缓存键；失败只记日志（陈旧窗口最长 = TTL，不阻断写业务） */
    public void evict(String key) {
        if (!enabled) {
            return;
        }
        try {
            redis.delete(key);
        } catch (Exception e) {
            log.warn("删缓存失败: key={}", key, e);
        }
    }

    /** 按通配符批量删除（如 cache:role:*）；角色/菜单授权变更影响所有用户时用 */
    public void evictByPattern(String pattern) {
        if (!enabled) {
            return;
        }
        try (Cursor<String> cursor = redis.scan(
                ScanOptions.scanOptions().match(pattern).count(500).build())) {
            List<String> keys = new ArrayList<>();
            cursor.forEachRemaining(keys::add);
            if (!keys.isEmpty()) {
                redis.delete(keys);
            }
        } catch (Exception e) {
            log.warn("批量删缓存失败: pattern={}", pattern, e);
        }
    }
}
