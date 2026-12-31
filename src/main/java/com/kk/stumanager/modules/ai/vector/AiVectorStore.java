package com.kk.stumanager.modules.ai.vector;

import com.kk.stumanager.modules.ai.support.AiVectors;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import redis.clients.jedis.CommandArguments;
import redis.clients.jedis.Connection;
import redis.clients.jedis.ConnectionPoolConfig;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.RedisClient;
import redis.clients.jedis.commands.ProtocolCommand;
import redis.clients.jedis.exceptions.JedisDataException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Redis 8 向量存储（Vector Set 命令 VADD / VSIM / VREM）。
 *
 * 【为什么用 Jedis 而不是现有 StringRedisTemplate】
 * 实测 Spring Data Redis 的通用派发（RedisConnection.execute）对整数回复不支持：
 * `VADD` 返回 1 时抛 “ByteArrayOutput does not support set(boolean)”。
 * Jedis 的 `executeCommand(CommandArguments)` 对数组/整数回复都能正确解析，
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
 *
 * 【能力门禁】首次使用先探测 VSIM 是否注册（COMMAND INFO），不依赖 Key 与向量维度：
 * Redis 6.2 及以下未注册该命令，探测失败后进入冷却期（版本不支持 5 分钟 / 网络故障 60 秒），
 * 期间所有向量操作直接降级、不再建立连接，避免删除接口被无意义的 3 秒超时拖慢。
 */
@Component
public class AiVectorStore {

    private static final Logger log = LoggerFactory.getLogger(AiVectorStore.class);

    /** 一条检索命中 */
    public record Hit(String element, double score) {
    }

    /** 保留向量命令的原始参数和返回值。 */
    private static final ProtocolCommand VADD = () -> "VADD".getBytes(StandardCharsets.US_ASCII);
    private static final ProtocolCommand VSIM = () -> "VSIM".getBytes(StandardCharsets.US_ASCII);
    private static final ProtocolCommand VREM = () -> "VREM".getBytes(StandardCharsets.US_ASCII);
    private static final ProtocolCommand COMMAND = () -> "COMMAND".getBytes(StandardCharsets.US_ASCII);

    private final boolean enabled;

    private final String key;

    /** 连接池：构造时不建立连接，首次使用才连；Redis 没起不会拖垮应用启动 */
    private final RedisClient client;

    /**
     * 能力状态：Redis 6.2 及以下没有 VADD/VSIM/VREM，逐次尝试只会刷错误日志、拖慢删除接口。
     * 探测失败后进入冷却期，期间所有向量操作直接降级，不再建立连接。
     */
    private enum Capability { UNKNOWN, READY, UNAVAILABLE }

    /** 版本不支持（unknown command）冷却 5 分钟；网络/重启类故障冷却 60 秒 */
    private static final long UNSUPPORTED_COOLDOWN_MS = 5 * 60_000L;
    private static final long UNAVAILABLE_COOLDOWN_MS = 60_000L;

    /** 同类失败日志限流：首次打完整堆栈，之后每 5 分钟最多一条 */
    private static final long WARN_INTERVAL_MS = 5 * 60_000L;

    private volatile Capability capability = Capability.UNKNOWN;

    private volatile long nextCheckAt;

    private volatile long lastWarnAt;

    public AiVectorStore(@Value("${spring.data.redis.host:localhost}") String host,
                         @Value("${spring.data.redis.port:6379}") int port,
                         @Value("${spring.data.redis.password:}") String password,
                         @Value("${spring.data.redis.database:0}") int database,
                         @Value("${app.ai.vector.timeout-ms:3000}") int timeoutMs,
                         @Value("${app.ai.vector.enabled:true}") boolean enabled,
                         @Value("${app.ai.vector.key:ai:kb:vectors}") String key) {
        this.enabled = enabled;
        this.key = key;
        this.client = buildClient(host, port, password, database, timeoutMs);
    }

    private static RedisClient buildClient(String host, int port, String password, int database, int timeoutMs) {
        DefaultJedisClientConfig.Builder builder = DefaultJedisClientConfig.builder()
                .database(database)
                .connectionTimeoutMillis(timeoutMs)
                .socketTimeoutMillis(timeoutMs);
        if (password != null && !password.isBlank()) {
            builder.password(password);
        }
        return RedisClient.builder()
                .hostAndPort(host, port)
                .clientConfig(builder.build())
                .poolConfig(new ConnectionPoolConfig())
                .build();
    }

    /** 写入/覆盖一个向量；失败返回 false（调用方降级，不阻断上传） */
    public boolean push(String element, float[] vector) {
        if (!valid(element, vector) || !ready()) {
            return false;
        }
        List<String> args = vectorArgs(vector);
        args.add(element);
        try {
            Object result = client.executeCommand(new CommandArguments(VADD).addObjects(args));
            markReady();
            return result != null;
        } catch (Exception e) {
            onFailure("写入向量失败（将降级为本地余弦检索）", e);
            return false;
        }
    }

    /**
     * 删除向量元素（文档删除时清理，防止检索到已删内容）。
     *
     * 【语法】VREM 一次只接受一个元素（`VREM key element`），因此按元素逐个发送；
     * 共用一条连接，避免文档分块多时创建大量连接。
     */
    public int remove(List<String> elements) {
        if (elements == null || elements.isEmpty() || !ready()) {
            return 0;
        }
        int removed = 0;
        Exception firstError = null;
        try (Connection connection = client.getPool().getResource()) {
            for (String element : elements) {
                try {
                    connection.executeCommand(new CommandArguments(VREM).add(key).add(element));
                    removed++;
                } catch (Exception e) {
                    // 单个元素失败不能中断整批：剩余块若漏删会长期占用检索候选位
                    if (firstError == null) {
                        firstError = e;
                    }
                    if (isUnsupported(e)) {
                        break;
                    }
                }
            }
        } catch (Exception e) {
            if (firstError == null) {
                firstError = e;
            }
        }
        if (firstError != null) {
            onFailure("删除向量失败（成功 " + removed + "/" + elements.size()
                    + "，剩余元素将在向量重建时清理）", firstError);
        } else {
            markReady();
        }
        return removed;
    }

    /**
     * 相似度检索。
     *
     * @return null = Redis 不可用/命令失败；空列表 = Redis 可用但没有向量
     */
    public List<Hit> search(float[] query, int topK) {
        if (!valid(null, query) || !ready()) {
            return null;
        }
        List<String> args = vectorArgs(query);
        args.add("WITHSCORES");
        args.add("COUNT");
        args.add(Integer.toString(Math.max(1, topK)));
        try {
            Object raw = client.executeCommand(new CommandArguments(VSIM).addObjects(args));
            markReady();
            return parseHits(raw);
        } catch (Exception e) {
            onFailure("向量检索失败（将降级为本地余弦检索）", e);
            return null;
        }
    }

    /**
     * 探测 Redis 8 是否具备 VSIM 能力（健康页与业务路径共用同一门禁）。
     * 使用 COMMAND INFO 查询命令是否注册：Redis 8 返回命令元数据，Redis 7 及以下返回 nil；
     * 该调用不写任何键，也不受已有集合维度影响。结果会被缓存，冷却期内不会重复探测。
     */
    public boolean probe() {
        return ready();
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

    /** 参数级校验（开关与能力由 ready() 统一判断，避免两处重复检查 enabled） */
    private boolean valid(String element, float[] vector) {
        return vector != null && vector.length > 0 && (element == null || !element.isBlank());
    }

    /** VADD/VSIM 的公共前缀：key VALUES dim v1 ... vd */
    private List<String> vectorArgs(float[] vector) {
        List<String> args = new ArrayList<>(vector.length + 3);
        args.add(key);
        args.add("VALUES");
        args.add(Integer.toString(vector.length));
        for (String value : AiVectors.toRedisArgs(vector)) {
            args.add(value);
        }
        return args;
    }

    private void markReady() {
        capability = Capability.READY;
    }

    /** 业务入口统一门禁：探测成功才允许发向量命令；不可用时按冷却期直接降级 */
    private boolean ready() {
        if (!enabled) {
            return false;
        }
        if (capability == Capability.READY) {
            return true;
        }
        long now = System.currentTimeMillis();
        if (capability == Capability.UNAVAILABLE && now < nextCheckAt) {
            return false;
        }
        return refreshCapability();
    }

    /** 真实探测一次；只有状态从"未知/可用"变成"不可用"时才打一次告警，冷却期内重试不刷日志 */
    private boolean refreshCapability() {
        Capability previous = capability;
        boolean supported;
        try {
            // 用 COMMAND INFO 判断命令是否注册：不依赖具体 Key、向量维度或已有数据，
            // 避免用 2 维探针去查 1024 维集合时报 "Vector dimension mismatch" 误判为不可用。
            supported = commandExists(client.executeCommand(new CommandArguments(COMMAND).add("INFO").add("VSIM")));
        } catch (Exception e) {
            capability = Capability.UNAVAILABLE;
            nextCheckAt = System.currentTimeMillis() + UNAVAILABLE_COOLDOWN_MS;
            if (previous != Capability.UNAVAILABLE) {
                // 能力探测是后台行为：只提示一次降级，不打堆栈，避免健康检查/单测刷屏
                log.info("Redis 向量能力探测失败（将降级为本地余弦检索）: {}", e.toString());
            } else {
                log.debug("Redis 向量能力探测仍失败: {}", e.toString());
            }
            return false;
        }
        if (!supported) {
            capability = Capability.UNAVAILABLE;
            nextCheckAt = System.currentTimeMillis() + UNSUPPORTED_COOLDOWN_MS;
            if (previous != Capability.UNAVAILABLE) {
                log.info("Redis 未注册 Vector Set 命令（VSIM），将降级为本地余弦检索");
            } else {
                log.debug("Redis 仍未注册 Vector Set 命令（VSIM）");
            }
            return false;
        }
        markReady();
        return true;
    }

    /** COMMAND INFO 对未知命令返回 nil 元素；Redis 8 返回命令元数据数组 */
    private static boolean commandExists(Object raw) {
        return raw instanceof List<?> list && !list.isEmpty() && list.get(0) != null;
    }

    private void onFailure(String message, Exception e) {
        // 只有版本不支持 / 连接类故障才全局冷却；单条向量的数据错误（如维度不一致）不应拖累其他文档
        if (isUnsupported(e) || isConnectionProblem(e)) {
            capability = Capability.UNAVAILABLE;
            nextCheckAt = System.currentTimeMillis() + cooldownOf(e);
        }
        logFailure(message, e);
    }

    private boolean isConnectionProblem(Exception e) {
        String name = e.getClass().getSimpleName();
        return name.contains("Connection") || name.contains("Timeout") || name.contains("Exhausted");
    }

    /** 首次失败打完整堆栈，之后按 5 分钟限流，避免 Redis 未部署时刷爆日志 */
    private void logFailure(String message, Exception e) {
        long now = System.currentTimeMillis();
        if (now - lastWarnAt >= WARN_INTERVAL_MS) {
            lastWarnAt = now;
            log.warn(message, e);
        } else {
            log.debug("{}: {}", message, e.toString());
        }
    }

    private boolean isUnsupported(Exception e) {
        return e instanceof JedisDataException
                && e.getMessage() != null
                && e.getMessage().contains("unknown command");
    }

    private long cooldownOf(Exception e) {
        return isUnsupported(e) ? UNSUPPORTED_COOLDOWN_MS : UNAVAILABLE_COOLDOWN_MS;
    }

    @PreDestroy
    public void close() {
        try {
            client.close();
        } catch (Exception ignored) {
            // 关闭失败不影响进程退出
        }
    }
}
