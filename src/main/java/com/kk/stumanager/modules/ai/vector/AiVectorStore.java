package com.kk.stumanager.modules.ai.vector;

import com.kk.stumanager.modules.ai.support.AiVectors;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;
import redis.clients.jedis.commands.ProtocolCommand;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Redis 8 向量存储（Vector Set 命令 VADD / VSIM / VREM）。
 *
 * 【为什么用 Jedis 而不是现有 StringRedisTemplate】
 * 实测 Spring Data Redis 的通用派发（RedisConnection.execute）对整数回复不支持：
 * `VADD` 返回 1 时抛 “ByteArrayOutput does not support set(boolean)”。
 * Jedis 的 `sendCommand(ProtocolCommand, String...)` 对数组/整数回复都能正确解析，
 * 且参数顺序与 redis-cli 完全一致。业务缓存仍走 Lettuce，互不影响。
 *
 * 【参数顺序已在真实 Redis 8.4 实测确认】
 *  - `VADD key VALUES dim v1 v2 ... vd element`：向量必须**逐个参数**传入；
 *  - `VSIM key VALUES dim v1 ... vd WITHSCORES COUNT n`：返回扁平列表
 *    `[element1, score1, element2, score2, ...]`。
 *
 * 【降级铁律】Redis 不可用（未部署 / 版本低于 8 / 容器未起）时：
 *  - push 返回 false、search 返回 null，绝不抛异常打断上传或对话；
 *  - 调用方（AiKnowledgeServiceImpl）自动切到 MySQL 本地余弦 / 关键词检索。
 */
@Component
public class AiVectorStore {

    private static final Logger log = LoggerFactory.getLogger(AiVectorStore.class);

    /** 一条检索命中 */
    public record Hit(String element, double score) {
    }

    /** 自定义命令：VADD / VSIM / VREM 都是 Redis 8 模块命令，Jedis 没有内置常量 */
    private static final ProtocolCommand VADD = () -> "VADD".getBytes(StandardCharsets.US_ASCII);
    private static final ProtocolCommand VSIM = () -> "VSIM".getBytes(StandardCharsets.US_ASCII);
    private static final ProtocolCommand VREM = () -> "VREM".getBytes(StandardCharsets.US_ASCII);

    private final boolean enabled;

    private final String key;

    /** 连接池：构造时不建立连接，首次使用才连；Redis 没起不会拖垮应用启动 */
    private final JedisPool pool;

    /** 首次失败后不再每次刷日志（Redis 没部署时日志会被打爆） */
    private volatile boolean warned;

    public AiVectorStore(@Value("${spring.data.redis.host:localhost}") String host,
                         @Value("${spring.data.redis.port:6379}") int port,
                         @Value("${spring.data.redis.password:}") String password,
                         @Value("${spring.data.redis.database:0}") int database,
                         @Value("${app.ai.vector.timeout-ms:3000}") int timeoutMs,
                         @Value("${app.ai.vector.enabled:true}") boolean enabled,
                         @Value("${app.ai.vector.key:ai:kb:vectors}") String key) {
        this.enabled = enabled;
        this.key = key;
        this.pool = buildPool(host, port, password, database, timeoutMs);
    }

    private static JedisPool buildPool(String host, int port, String password, int database, int timeoutMs) {
        DefaultJedisClientConfig.Builder builder = DefaultJedisClientConfig.builder()
                .database(database)
                .connectionTimeoutMillis(timeoutMs)
                .socketTimeoutMillis(timeoutMs);
        if (password != null && !password.isBlank()) {
            builder.password(password);
        }
        return new JedisPool(new JedisPoolConfig(), new HostAndPort(host, port), builder.build());
    }

    /** 写入/覆盖一个向量；失败返回 false（调用方降级，不阻断上传） */
    public boolean push(String element, float[] vector) {
        if (!usable(element, vector)) {
            return false;
        }
        List<String> args = new ArrayList<>(vector.length + 4);
        args.add(key);
        args.add("VALUES");
        args.add(Integer.toString(vector.length));
        for (String value : AiVectors.toRedisArgs(vector)) {
            args.add(value);
        }
        args.add(element);
        try (Jedis jedis = pool.getResource()) {
            Object result = jedis.sendCommand(VADD, args.toArray(new String[0]));
            return result != null;
        } catch (Exception e) {
            warnOnce("写入向量失败（将降级为本地余弦检索）", e);
            return false;
        }
    }

    /**
     * 删除向量元素（文档删除时清理，防止检索到已删内容）。
     *
     * 【语法】VREM 一次只接受一个元素（`VREM key element`），因此按元素逐个发送；
     * 共用一条连接，避免文档分块多时创建大量连接。
     */
    public void remove(List<String> elements) {
        if (!enabled || elements == null || elements.isEmpty()) {
            return;
        }
        try (Jedis jedis = pool.getResource()) {
            for (String element : elements) {
                jedis.sendCommand(VREM, key, element);
            }
        } catch (Exception e) {
            warnOnce("删除向量失败（不影响业务，仅可能残留已删文档的向量）", e);
        }
    }

    /**
     * 相似度检索。
     *
     * @return null = Redis 不可用/命令失败；空列表 = Redis 可用但没有向量
     */
    public List<Hit> search(float[] query, int topK) {
        if (!usable(null, query)) {
            return null;
        }
        List<String> args = new ArrayList<>(query.length + 6);
        args.add(key);
        args.add("VALUES");
        args.add(Integer.toString(query.length));
        for (String value : AiVectors.toRedisArgs(query)) {
            args.add(value);
        }
        args.add("WITHSCORES");
        args.add("COUNT");
        args.add(Integer.toString(Math.max(1, topK)));
        try (Jedis jedis = pool.getResource()) {
            Object raw = jedis.sendCommand(VSIM, args.toArray(new String[0]));
            return parseHits(raw);
        } catch (Exception e) {
            warnOnce("向量检索失败（将降级为本地余弦检索）", e);
            return null;
        }
    }

    /**
     * 探测 Redis 8 是否具备 VSIM 能力（管理页健康提示用，不做业务判断）。
     * 在（可能不存在的）集合上执行一次查询：Redis 8 返回空数组，Redis 7 及以下报未知命令；
     * 该调用不写任何键，因此没有副作用。
     */
    public boolean probe() {
        if (!enabled) {
            return false;
        }
        try (Jedis jedis = pool.getResource()) {
            jedis.sendCommand(VSIM, key, "VALUES", "2", "0", "0");
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 解析 VSIM 结果：Redis 8.4 实测为扁平列表 [name1, score1, name2, score2, ...]；
     * 同时兼容嵌套列表（部分客户端/RESP 版本会按 pair 返回），避免“换驱动就崩”。
     */
    private List<Hit> parseHits(Object raw) {
        List<Hit> hits = new ArrayList<>();
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            return hits;
        }
        Object first = list.get(0);
        if (first instanceof List<?>) {
            for (Object item : list) {
                if (item instanceof List<?> pair && pair.size() >= 2) {
                    addHit(hits, pair.get(0), pair.get(1));
                }
            }
            return hits;
        }
        for (int i = 0; i + 1 < list.size(); i += 2) {
            addHit(hits, list.get(i), list.get(i + 1));
        }
        return hits;
    }

    private void addHit(List<Hit> hits, Object name, Object score) {
        String element = name instanceof byte[] bytes
                ? new String(bytes, StandardCharsets.UTF_8)
                : String.valueOf(name);
        double value;
        try {
            value = score instanceof byte[] bytes
                    ? Double.parseDouble(new String(bytes, StandardCharsets.UTF_8))
                    : Double.parseDouble(String.valueOf(score));
        } catch (NumberFormatException ignored) {
            value = 0d;
        }
        hits.add(new Hit(element, value));
    }

    private boolean usable(String element, float[] vector) {
        return enabled && vector != null && vector.length > 0 && (element == null || !element.isBlank());
    }

    private void warnOnce(String message, Exception e) {
        if (!warned) {
            warned = true;
            log.warn("{}：Redis 向量能力不可用（后续同类错误不再重复打印）。原因: {}", message, e.toString());
        } else {
            log.debug("{}", message, e);
        }
    }

    @PreDestroy
    public void close() {
        try {
            pool.close();
        } catch (Exception ignored) {
            // 关闭失败不影响进程退出
        }
    }
}
