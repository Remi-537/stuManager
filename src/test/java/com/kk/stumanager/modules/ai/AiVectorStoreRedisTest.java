package com.kk.stumanager.modules.ai;

import com.kk.stumanager.modules.ai.vector.AiVectorStore;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Redis 8 Vector Set 集成验证（需要本机 6379 上跑着 Redis 8）。
 *
 * 【为什么要真连】VADD/VSIM 是 Redis 8 才有的命令，参数顺序（VALUES num 后逐项传分量）
 * 与返回结构（扁平 [元素, 分数] 列表）只能用真实实例确认 —— 这两点已在开发机实测过一次，
 * 这里把它固化成可重复执行的回归用例。
 *
 * 【无 Redis 时自动跳过】用 Assumptions：CI 或纯前端环境没有 Redis 不会把构建打红。
 */
@DisplayName("Redis 8 向量存储集成")
class AiVectorStoreRedisTest {

    private static final String HOST = System.getenv().getOrDefault("AI_TEST_REDIS_HOST", "127.0.0.1");
    private static final int PORT = Integer.parseInt(System.getenv().getOrDefault("AI_TEST_REDIS_PORT", "6379"));

    @Test
    @DisplayName("写入→检索→删除：命中顺序与分数正确；VSIM 能力可探测")
    void pushSearchRemove() {
        String key = "ai:test:vectors:" + UUID.randomUUID();
        AiVectorStore store = new AiVectorStore(HOST, PORT, System.getenv().getOrDefault("AI_TEST_REDIS_PASSWORD", ""), 0, 5000, true, key);
        try {
            if (System.getenv("AI_TEST_REDIS_HOST") != null) {
                assertThat(store.probe()).as("显式配置的 Redis 必须支持向量命令").isTrue();
            } else {
                Assumptions.assumeTrue(store.probe(), "本机未提供 Redis 8 向量能力");
            }

            assertThat(store.push("chunk:1", new float[] {1f, 0f, 0f})).isTrue();
            assertThat(store.push("chunk:2", new float[] {0f, 1f, 0f})).isTrue();
            assertThat(store.push("chunk:3", new float[] {0.6f, 0.8f, 0f})).isTrue();

            List<AiVectorStore.Hit> hits = store.search(new float[] {1f, 0f, 0f}, 2);
            assertThat(hits).hasSize(2);
            assertThat(hits.get(0).element()).isEqualTo("chunk:1");
            assertThat(hits.get(0).score()).isCloseTo(1d, within(1e-6));
            assertThat(hits.get(1).element()).isIn("chunk:3", "chunk:2");

            store.remove(List.of("chunk:1", "chunk:2", "chunk:3"));
            List<AiVectorStore.Hit> afterRemove = store.search(new float[] {1f, 0f, 0f}, 2);
            assertThat(afterRemove).isEmpty();
        } finally {
            store.close();
        }
    }
}
