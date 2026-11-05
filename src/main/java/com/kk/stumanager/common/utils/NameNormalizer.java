package com.kk.stumanager.common.utils;

import java.util.Locale;

/**
 * 名称匹配归一化工具：用于导入时把「看起来一样、编码不同」的名称视为同一个。
 *
 * <p>典型场景：Excel 里写「软件工程技术（本科）」，库里存「软件工程技术(本科)」。
 * 归一化只消除排版差异（全角/半角、空白、大小写），不做模糊或简称匹配，
 * 避免把真正不同的学院/专业/班级误绑到一起。</p>
 */
public final class NameNormalizer {

    /** 工具类：禁止实例化（全是静态方法） */
    private NameNormalizer() {
    }

    /**
     * 生成名称匹配键：全角 ASCII 转半角、丢弃全部空白、统一大写。
     *
     * @param raw 原始名称
     * @return 归一化后的键；入参为 null 时返回 null
     */
    public static String key(String raw) {
        if (raw == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\u3000') {
                // 全角空格直接丢弃（后续 isWhitespace 判断不到它）
                continue;
            }
            if (c >= '\uFF01' && c <= '\uFF5E') {
                // 全角 ASCII → 半角：（ ）→ ( )、， → ,、／ → / 等
                c = (char) (c - 0xFEE0);
            }
            if (!Character.isWhitespace(c)) {
                sb.append(c);
            }
        }
        return sb.toString().toUpperCase(Locale.ROOT);
    }
}
