package com.kk.stumanager.modules.party.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 入党流程记录实体：与 party_process 表一一对应（一阶段一行，形成时间线）。
 * 流程行只 insert + 补完成信息——不 update 全字段、不 delete（审计留痕）。
 * 第 49 课：阶段 6（正式党员）为终态标记，新流程推进到 5 完成即毕业不再开行，仅存量数据保留 6 行。
 */
@Data
public class PartyProcess {

    /** 主键 */
    private Long id;

    /** 学生档案ID（→stu_student.id） */
    private Long studentId;

    /** 阶段码：1~6（PartyStage 枚举） */
    private Integer stage;

    /** 阶段状态：0进行中 1已提交待审 2已通过已推进（PartyStageStatus 枚举） */
    private Integer stageStatus;

    /** 进入本阶段的日期 */
    private LocalDate enterDate;

    /** 完成日期（Service 推进时回填） */
    private LocalDate completeDate;

    /** 操作人ID（→sys_user.id，审计链） */
    private Long approverId;

    /** 阶段意见 */
    private String opinion;

    /** 创建时间 */
    private LocalDateTime createTime;
}
