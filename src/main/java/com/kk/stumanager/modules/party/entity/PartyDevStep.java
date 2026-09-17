package com.kk.stumanager.modules.party.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 入党发展步骤字典实体：与 party_dev_step 表一一对应（第 49 课，39 步五大阶段）。
 * 字典是全局共享的"流程模板"，不含学生数据；材料表按 step_id 挂过来。
 */
@Data
public class PartyDevStep {

    /** 主键（显式 id：101 起按阶段分段） */
    private Integer id;

    /** 所属大阶段：1~5（PartyStage 码） */
    private Integer stage;

    /** 步骤名称，如「入党申请书」 */
    private String stepName;

    /** 阶段内排序 */
    private Integer sortOrder;

    /** 必答步骤：1计入进门闸 0可选（记录性） */
    private Integer required;

    /** 仅团员必答：1=群众自动跳过该步（如团组织推荐表） */
    private Integer onlyLeague;

    /** 时限提示文案（仅提醒，不做硬校验；可空） */
    private String timeHint;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
