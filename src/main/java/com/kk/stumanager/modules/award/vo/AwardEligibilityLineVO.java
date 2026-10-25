package com.kk.stumanager.modules.award.vo;

import lombok.Data;

/** 资格自检单行：逐条 ✔/✘ + 实际值与要求。 */
@Data
public class AwardEligibilityLineVO {

    /** PU / ACTIVITY / ORG / ASSESS / DIFFICULTY / DISCIPLINE */
    private String code;
    private String name;
    private boolean pass;
    /** 实际值文案（如 12.5 分 / 3 次 / 班排 5） */
    private String actual;
    /** 要求文案（如 ≥8 分 / ≥2 次） */
    private String required;
    /** 可直接展示的一句话说明 */
    private String text;
}
