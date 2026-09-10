package com.kk.stumanager.modules.disc.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 处分决定实体：与 disc_decision 表一一对应。
 *
 * 【知识点①】为什么 student_id 在两张表里都存（冗余设计）？
 *   disc_case.student_id 是"事实归属"，disc_decision.student_id 是"查询便利"——
 *   查某个学生的所有处分时，直接按决定表的 student_id 过滤，不必每次 JOIN 回事件表。
 *   冗余的代价是"两处要一致"——所以本模块所有写入都走 Service 层（由 Service 保证同源写入），
 *   这是"冗余换性能"与"一致性靠服务层"的典型组合（论文"设计决策"素材）。
 *
 * 【知识点②】LocalDate 与 LocalDateTime 的区别：
 *   decision_date 用 LocalDate（只有年月日，处分文号上的日期），
 *   create_time 用 LocalDateTime（精确到时分秒，审计时间线）——
 *   能用 LocalDate 就别用 LocalDateTime，语义越精确越不容易用错。
 *
 * 【知识点③】valid_period 为什么用 Integer 而不是 VARCHAR：
 *   处分期限要参与计算（第 14 课：到期提醒 = decision_date + valid_period 月），
 *   数字类型才能算，存字符串将来还得转。**要参与计算的数据，类型在入库时就定好**。
 */
@Data
public class DiscDecision {

    /** 主键（自增） */
    private Long id;

    /** 违纪事件ID（→disc_case.id） */
    private Long caseId;

    /** 学生档案ID（→stu_student.id，冗余存储） */
    private Long studentId;

    /** 处分级别：1警告 2严重警告 3记过 4留校察看 5开除学籍（DiscLevel 枚举） */
    private Integer discLevel;

    /** 处分决定文号，如 校学字〔2026〕12号 */
    private String decisionNo;

    /** 决定日期 */
    private LocalDate decisionDate;

    /** 处分期限（月）；开除学籍无期限=NULL */
    private Integer validPeriod;

    /** 状态机：0决定中 1已生效 2已解除（DiscStatus 枚举） */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 期满提醒是否已发：0未发 1已发（定时任务幂等去重） */
    private Integer expireNotified;

    /** 创建时间 */
    private LocalDateTime createTime;
}
