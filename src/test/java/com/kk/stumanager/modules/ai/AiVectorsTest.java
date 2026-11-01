package com.kk.stumanager.modules.ai;

import com.kk.stumanager.modules.ai.support.AiVectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * 向量编解码与相似度：字节往返无损、余弦口径正确。
 */
@DisplayName("向量编解码")
class AiVectorsTest {

    @Test
    @DisplayName("float32 字节往返无损")
    void roundTrip() {
        float[] vector = {0.125f, -1.5f, 3.25f, 0f};
        byte[] bytes = AiVectors.toBytes(vector);
        assertThat(bytes).hasSize(16);

        float[] restored = AiVectors.fromBytes(bytes);
        assertThat(restored).hasSize(vector.length);
        for (int i = 0; i < vector.length; i++) {
            assertThat(restored[i]).isCloseTo(vector[i], within(1e-6f));
        }
    }

    @Test
    @DisplayName("余弦：同向为 1，正交为 0，维度不等返回 0")
    void cosine() {
        float[] a = {1f, 2f, 3f};
        float[] b = {2f, 4f, 6f};

        assertThat(AiVectors.cosine(a, a)).isCloseTo(1d, within(1e-9));
        assertThat(AiVectors.cosine(a, b)).isCloseTo(1d, within(1e-9));
        assertThat(AiVectors.cosine(new float[] {1f, 0f}, new float[] {0f, 1f})).isCloseTo(0d, within(1e-9));
        assertThat(AiVectors.cosine(a, new float[] {1f, 2f})).isZero();
        assertThat(AiVectors.cosine(a, null)).isZero();
    }

    @Test
    @DisplayName("Redis 参数：每个分量独立一项（不能拼成空格串）")
    void redisArgs() {
        float[] vector = {1f, 2.5f, -3f};
        String[] args = AiVectors.toRedisArgs(vector);
        assertThat(args).hasSize(3);
        assertThat(args[0]).isEqualTo("1.0");
        assertThat(args[1]).isEqualTo("2.5");
        assertThat(args[2]).isEqualTo("-3.0");
        assertThat(args[0]).doesNotContain(" ");
    }
}
