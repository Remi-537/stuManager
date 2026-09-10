package com.kk.stumanager.modules.award.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 获奖结果实体：与 award_result 表一一对应。
 *
 * 【知识点①】rank_no 是"名额竞争的产物"：
 *   学校审定通过的人可能多于名额（候选池），定名单时按排序键（综测总分/排名）取前 quota，
 *   名次落库。落选者**不写本表**——结果表只记获奖者，落选在申请状态里体现。
 *   这样"结果表 = 获奖名单"，语义干净，导出/公示直接用。
 *
 * 【知识点②】student_id 冗余（与 award_application 重复）：
 *   结果查询/公示导出要按学生姓名排序展示，冗余后少一次 JOIN；
 *   代价是"两处一致"，由 Service 写入时同源保证（与 disc_decision 的冗余同款设计）。
 */
@Data
public class AwardResult {

    /** 主键 */
    private Long id;

    /** 奖项ID（→award_item.id） */
    private Long itemId;

    /** 申请ID（→award_application.id） */
    private Long applicationId;

    /** 学生档案ID（→stu_student.id，冗余便于查询） */
    private Long studentId;

    /** 项目内获奖名次（1~名额，名额竞争的排序键） */
    private Integer rankNo;

    /** 状态机：0待公示 1公示中 2已生效 */
    private Integer status;

    /** 公示开始日期 */
    private LocalDate publicizeStart;

    /** 公示结束日期 */
    private LocalDate publicizeEnd;

    /** 发文号（生效时回填，如 校学字〔2026〕8号） */
    private String docNo;

    /** 创建时间 */
    private LocalDateTime createTime;
}
