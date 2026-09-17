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
    private Integer id;

    /** 所属大阶段：1入党申请 2积极分子确定培养 3发展对象确定考察 4预备党员接收 5预备教育考察转正 */
    private Integer stage;

    /** 步骤名称，如「入党申请书」 */
    private String stepName;

    /** 是否必答：1必答（计入提交/推进校验） 0可选（记录性） */
    private Integer required;

    /** 是否仅团员必答：1=群众自动跳过该步（如团组织推荐表） 0=全员必答 */
    private Integer onlyLeague;

    /** 时限提示文案（仅提醒不拦截；可空） */
    private String timeHint;

    /** 阶段内排序（越小越靠前） */
    private Integer sortOrder;
}
