package com.kk.stumanager.modules.award.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 申请/推荐实体：与 award_application 表一一对应。
 *
 * 【知识点①】apply_type 把"自荐"和"辅导员推荐"合并在一条记录里：
 *   两者后续流程完全一样（第 44 课项 9 起为单级审核：书记/院长一次审批定结果），只是发起人和理由语义不同。
 *   如果拆两张表，审核逻辑要写两遍——**流程相同就合并，流程不同才拆分**。
 *
 * 【知识点②】recommend_by 只在推荐时填：
 *   自荐时 recommend_by = NULL，Service 用 apply_type 判断是否必填。
 *   这类"条件必填字段"的校验属于业务规则，放 Service，数据库只保证非空列。
 *
 * 【知识点③】status 用 Integer 而不是枚举：
 *   实体是数据库的镜像（存的是 tinyint），枚举是业务层的语义——
 *   两者之间用 AwardApplicationStatus.of(code) 转换。实体不依赖枚举，
 *   换存储/加状态时实体不用动（这就是"实体与枚举解耦"）。
 */
@Data
public class AwardApplication {

    /** 主键 */
    private Long id;

    /** 奖项ID（→award_item.id） */
    private Long itemId;

    /** 学生档案ID（→stu_student.id） */
    private Long studentId;

    /** 申请方式：1自荐 2辅导员推荐 */
    private Integer applyType;

    /** 申请理由 / 推荐意见 */
    private String reason;

    /** 证明材料说明（附件清单/路径） */
    private String materials;

    /** 状态机：0待审核 1学院通过(历史) 2学院驳回(历史) 3复审通过(审批通过/候选池) 4复审驳回(审批驳回) 5已获奖 6未获奖 */
    private Integer status;

    /** 推荐人用户ID（apply_type=2 时必填） */
    private Long recommendBy;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
