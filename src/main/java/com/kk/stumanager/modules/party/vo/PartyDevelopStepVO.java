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
    private Integer stepId;

    /** 步骤名称，如「入党申请书」 */
    private String stepName;

    /** 是否必答：1必答 0可选 */
    private Integer required;

    /** 是否仅团员必答：1=群众自动跳过 */
    private Integer onlyLeague;

    /** 本步骤对该生是否不适用：true=仅团员必答步骤且该生无团员档案（群众，跳过不要求上传） */
    private Boolean notApplicable;

    /** 时限提示文案（仅提醒不拦截；可空） */
    private String timeHint;

    /** 该步骤已上传的材料列表（未删材料；无材料时为空数组） */
    private List<PartyMaterialVO> materials;
}
