package com.kk.stumanager.modules.pu.support;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 视觉模型返回的 PU 截图结构化结果（解析后、校验前）。 */
@Data
public class PuVisionResult {

    /** 截图中的学年文本（"全部" 表示累计视图） */
    private String academicYear;

    private String studentName;

    private String studentNo;

    /** 截图中的 PU 总分；无法识别为 null */
    private BigDecimal totalScore;

    /** 九类明细（缺失的类别不出现） */
    private List<Category> categories = new ArrayList<>();

    /** 单个类别分值。 */
    @Data
    public static class Category {
        private Integer category;
        private String name;
        private BigDecimal score;
    }
}