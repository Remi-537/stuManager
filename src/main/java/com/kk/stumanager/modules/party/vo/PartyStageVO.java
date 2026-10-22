package com.kk.stumanager.modules.party.vo;

import com.kk.stumanager.modules.party.entity.PartyStage;
import lombok.Data;

/**
 * 入党发展阶段字典项（阶段码 + 文案）。
 *
 * 【为什么要这个接口】前端"阶段筛选""建档起始阶段"都要显示阶段名；
 * 阶段文案是 Java 枚举 PartyStage 的唯一事实源（编码入库、文案出库），
 * 前端**禁止**自建"1=入党申请"这类映射，否则枚举改名后两边不一致。
 */
@Data
public class PartyStageVO {

    /** 阶段码：1入党申请 2积极分子确定培养 3发展对象确定考察 4预备党员接收 5预备党员教育考察转正 6正式党员 */
    /** 业务字段：code */
    private Integer code;

    /** 阶段文案（PartyStage.getText()） */
    /** 业务字段：text */
    private String text;

    /** 是否为可选的"起始阶段"（1~5 可建档补录；6 正式党员是终态，只能由流程推进到达） */
    /** 业务字段：selectable */
    private Boolean selectable;

    public static PartyStageVO from(PartyStage stage) {
        PartyStageVO vo = new PartyStageVO();
        vo.setCode(stage.getCode());
        vo.setText(stage.getText());
        vo.setSelectable(stage != PartyStage.FULL_MEMBER);
        return vo;
    }
}
