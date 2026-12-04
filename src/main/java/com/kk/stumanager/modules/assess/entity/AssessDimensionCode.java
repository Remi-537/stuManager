package com.kk.stumanager.modules.assess.entity;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

/**
 * 综合素质测评五维定义（v2 官方模板）。
 *
 * 【为什么权重写死在枚举】A20/B40/C10/D10/E20 是学校制度参数，不是每个方案可自由配置的
 * 业务字段。枚举把它钉在编译期，方案创建时只做快照；改权重必须发新版本，不能由某个方案
 * 随手改。数据库 assess_dimension 用于展示/映射说明，计算与快照以本枚举为官方模板。
 */
public enum AssessDimensionCode {

    IDEAL("IDEAL", "理想信念思想素质", "A", 1, new BigDecimal("20.00"),
            new BigDecimal("60.00"), 1, 1),
    CULTURE("CULTURE", "博学多才文化素质", "B", 2, new BigDecimal("40.00"),
            BigDecimal.ZERO, 2, 2),
    SUNNY("SUNNY", "阳光微笑身心素质", "C", 3, new BigDecimal("10.00"),
            new BigDecimal("60.00"), 1, 3),
    TALENT("TALENT", "才情才干人文素质", "D", 4, new BigDecimal("10.00"),
            new BigDecimal("60.00"), 1, 4),
    CAREER("CAREER", "精艺致远职业素质", "E", 5, new BigDecimal("20.00"),
            new BigDecimal("60.00"), 1, 5);

    private final String code;
    private final String name;
    private final String letter;
    private final int sort;
    private final BigDecimal defaultWeight;
    private final BigDecimal baseScore;
    private final int scoreSource;
    private final int scoreMode;

    AssessDimensionCode(String code, String name, String letter, int sort,
                        BigDecimal defaultWeight, BigDecimal baseScore,
                        int scoreSource, int scoreMode) {
        this.code = code;
        this.name = name;
        this.letter = letter;
        this.sort = sort;
        this.defaultWeight = defaultWeight;
        this.baseScore = baseScore;
        this.scoreSource = scoreSource;
        this.scoreMode = scoreMode;
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public String getLetter() { return letter; }
    public int getSort() { return sort; }
    public BigDecimal getDefaultWeight() { return defaultWeight; }
    public BigDecimal getBaseScore() { return baseScore; }
    public int getScoreSource() { return scoreSource; }
    public int getScoreMode() { return scoreMode; }

    /** PU 维度（A/C/D/E）：基础分 60，已到账 PU 直接累加。B 使用授权人员录入的最终成绩。 */
    public boolean isPuDimension() {
        return scoreSource == 1;
    }

    /** 码 → 枚举（未知码返回 null，列表/导入场景不因一条脏数据整体 500）。 */
    public static AssessDimensionCode of(String code) {
        if (code == null) return null;
        for (AssessDimensionCode value : values()) {
            if (value.code.equals(code)) return value;
        }
        return null;
    }

    public static String nameOf(String code) {
        AssessDimensionCode value = of(code);
        return value == null ? code : value.name;
    }

    public static String letterOf(String code) {
        AssessDimensionCode value = of(code);
        return value == null ? "" : value.letter;
    }

    /** 官方维度顺序（A→E），用于列表/导出列头。 */
    public static List<AssessDimensionCode> ordered() {
        return Arrays.stream(values())
                .sorted((a, b) -> Integer.compare(a.sort, b.sort))
                .toList();
    }
}
