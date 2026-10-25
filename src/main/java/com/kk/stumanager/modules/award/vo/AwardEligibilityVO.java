package com.kk.stumanager.modules.award.vo;

import lombok.Data;

import java.util.List;

/** 奖项资格自检结果。 */
@Data
public class AwardEligibilityVO {

    private Long itemId;
    private String itemName;
    private String academicYear;
    private boolean eligible;
    private List<AwardEligibilityLineVO> lines;
    /** 是否存在未解除处分（恒提醒，不因未设硬门槛而消失） */
    private boolean hasActiveDiscipline;
    /** 提醒文案（无处分时为 null） */
    private String disciplineWarning;
    /** 待发放 PU 提示（待发放不计入资格） */
    private String pendingPuNote;
}
