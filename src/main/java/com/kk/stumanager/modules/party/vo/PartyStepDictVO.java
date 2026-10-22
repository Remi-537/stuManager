package com.kk.stumanager.modules.party.vo;

import lombok.Data;

/**
 * 入党发展步骤字典响应模型
 *
 * 用于 GET /party/step/list 列表项（全量 39 步，按阶段+阶段内排序返回，前端分组渲染五阶段步骤清单）。
 */
@Data
public class PartyStepDictVO {

    /** 步骤 ID */
    /** 记录ID */
    private Integer id;

    /** 所属大阶段：1入党申请 2积极分子确定培养 3发展对象确定考察 4预备党员接收 5预备教育考察转正 */
    /** 业务字段：stage */
    private Integer stage;

    /** 步骤名称，如「入党申请书」 */
    /** 业务字段：stepName */
    private String stepName;

    /** 是否必答：1必答（计入提交/推进校验） 0可选（记录性） */
    /** 业务字段：required */
    private Integer required;

    /** 时限提示文案（仅提醒不拦截；可空） */
    /** 业务字段：timeHint */
    private String timeHint;

    /** 阶段内排序（越小越靠前） */
    /** 业务字段：sortOrder */
    private Integer sortOrder;
}
