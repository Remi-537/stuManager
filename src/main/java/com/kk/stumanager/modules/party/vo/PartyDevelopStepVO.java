package com.kk.stumanager.modules.party.vo;

import lombok.Data;

import java.util.List;

/**
 * 入党发展流程步骤节点模型
 *
 * 发展详情矩阵的阶段内步骤：步骤字典 + 该生该步已上传的材料列表。
 */
@Data
public class PartyDevelopStepVO {

    /** 步骤 ID */
    /** 业务字段：stepId */
    private Integer stepId;

    /** 步骤名称，如「入党申请书」 */
    /** 业务字段：stepName */
    private String stepName;

    /** 是否必答：1必答 0可选 */
    /** 业务字段：required */
    private Integer required;

    /** 时限提示文案（仅提醒不拦截；可空） */
    /** 业务字段：timeHint */
    private String timeHint;

    /** 该步骤已上传的材料列表（未删材料；无材料时为空数组） */
    /** 业务字段：materials */
    private List<PartyMaterialVO> materials;
}
