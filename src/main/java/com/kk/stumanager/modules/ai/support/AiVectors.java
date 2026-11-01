package com.kk.stumanager.modules.ai.support;

/**
 * 向量编解码与相似度计算。
 *
 * 【为什么用 float32 字节而不是 JSON 文本】
 * 1024 维 float32 = 4KB；写成 JSON 文本约 12KB 且解析慢。
 * MySQL 用 varbinary 存、Java 侧按小端逐位还原，成本最低。
 */
public final class AiVectors {

    private AiVectors() {
    }

    public static byte[] toBytes(float[] vector) {
        if (vector == null) {
            return null;
        }
        byte[] bytes = new byte[vector.length * 4];
        for (int i = 0; i < vector.length; i++) {
            int bits = Float.floatToIntBits(vector[i]);
            bytes[i * 4] = (byte) (bits >>> 24);
            bytes[i * 4 + 1] = (byte) (bits >>> 16);
            bytes[i * 4 + 2] = (byte) (bits >>> 8);
            bytes[i * 4 + 3] = (byte) bits;
        }
        return bytes;
    }

    public static float[] fromBytes(byte[] bytes) {
        if (bytes == null || bytes.length % 4 != 0) {
            return null;
        }
        float[] vector = new float[bytes.length / 4];
        for (int i = 0; i < vector.length; i++) {
            int bits = ((bytes[i * 4] & 0xff) << 24)
                    | ((bytes[i * 4 + 1] & 0xff) << 16)
                    | ((bytes[i * 4 + 2] & 0xff) << 8)
                    | (bytes[i * 4 + 3] & 0xff);
            vector[i] = Float.intBitsToFloat(bits);
        }
        return vector;
    }

    /**
     * 余弦相似度；任一向量为空或维度不等时返回 0（宁可判不相关，也不抛异常打断检索）。
     */
    public static double cosine(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length || a.length == 0) {
            return 0d;
        }
        double dot = 0d;
        double normA = 0d;
        double normB = 0d;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            normA += (double) a[i] * a[i];
            normB += (double) b[i] * b[i];
        }
        if (normA == 0d || normB == 0d) {
            return 0d;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    /**
     * 序列化成 Redis VADD/VSIM 需要的**逐项**浮点参数。
     *
     * 【实测坑】Redis 8.4 的 `VALUES num` 之后要求每个分量都是独立参数；
     * 若拼成一个空格分隔的字符串（"1.0 0.0 0.0"）会报 invalid vector specification。
     */
    public static String[] toRedisArgs(float[] vector) {
        if (vector == null || vector.length == 0) {
            return new String[0];
        }
        String[] args = new String[vector.length];
        for (int i = 0; i < vector.length; i++) {
            args[i] = Float.toString(vector[i]);
        }
        return args;
    }
}
