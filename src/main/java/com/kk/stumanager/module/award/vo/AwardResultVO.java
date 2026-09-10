package com.kk.stumanager.module.award.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 获奖结果响应模型
 *
 * <p>用于 GET /award/result/page 分页列表项 / 公示名单项（学生本人视图只返回 status ≥ 1 的行）。</p>
 *
 * <p>itemName / studentName / className 由 XML LEFT JOIN 带出；statusText 由 Service 用 AwardResultStatus 枚举翻译。</p>
 *
 * <p>第 25 课知识点：结果表只记获奖者（落选者不写本表，落选体现在申请状态 6未获奖）——
 * 「结果表 = 获奖名单」，导出/公示直接用。状态机纯线性：待公示(0) → 公示中(1) → 已生效(2)，
 * 已生效后结果不可再改（要改只能走线下纠错 + 补录）。</p>
 */
@Data
public class AwardResultVO {

    /** 结果主键；数据来源：award_result.id；非空 */
    private Long id;

    /** 奖项ID（→award_item.id）；数据来源：award_result.item_id；非空 */
    private Long itemId;

    /** 奖项名称；数据来源：XML LEFT JOIN award_item.item_name；奖项记录缺失时为 null */
    private String itemName;

    /** 学生档案ID（→stu_student.id，冗余便于查询）；数据来源：award_result.student_id；非空 */
    private Long studentId;

    /** 学生姓名；数据来源：XML LEFT JOIN stu_student.name；学生档案缺失时为 null */
    private String studentName;

    /** 班级名称；数据来源：XML LEFT JOIN edu_class.class_name（经学生所在班级）；学生未分班时为 null */
    private String className;

    /** 项目内获奖名次；取值范围 1~奖项名额 quota（名额竞争的排序键：综测总分降序、无结果排最后、同分先申请优先）；数据来源：award_result.rank_no；非空 */
    private Integer rankNo;

    /** 状态机：0待公示 1公示中 2已生效（AwardResultStatus 枚举）；数据来源：award_result.status；非空（定名单落库时固定为 0待公示） */
    private Integer status;

    /** 状态文案（待公示/公示中/已生效）；数据来源：Service 用 AwardResultStatus.of(code).getText() 翻译，未知码兜底「未知」；该字段由 Service 回填，未回填时为 null */
    private String statusText;

    /** 公示开始日期；格式 yyyy-MM-dd（LocalDate）；数据来源：award_result.publicize_start（开始公示动作时写入）；可空（未进入公示时为 null） */
    private LocalDate publicizeStart;

    /** 公示结束日期；格式 yyyy-MM-dd（LocalDate）；数据来源：award_result.publicize_end；可空（未进入公示时为 null） */
    private LocalDate publicizeEnd;

    /** 发文号（生效后回填），如「校学字〔2026〕8号」；数据来源：award_result.doc_no（发文生效动作时写入）；可空（未生效时为 null） */
    private String docNo;

    /** 创建时间（即定名单时间）；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：award_result.create_time；非空 */
    private LocalDateTime createTime;
}
