package com.kk.stumanager.modules.award.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 获奖结果响应模型
 *
 * 用于 GET /award/result/page 分页列表项 / 公示名单项（学生本人视图只返回已公示及之后的行）。
 *
 * itemName / studentName / className 联表带出；statusText 由 Service 按结果状态枚举翻译。
 *
 * 结果表只记获奖者（落选者不写本表，落选体现在申请状态 6未获奖）；
 * 状态机纯线性：待公示(0) → 公示中(1) → 已生效(2)，已生效后结果不可再改。
 */
@Data
public class AwardResultVO {

    /** 结果主键 */
    private Long id;

    /** 奖项ID */
    private Long itemId;

    /** 奖项名称；联表带出，未关联时为 null */
    private String itemName;

    /** 学生档案ID（冗余，便于查询） */
    private Long studentId;

    /** 学生姓名；联表带出，未关联时为 null */
    private String studentName;

    /** 班级名称；联表带出，未关联时为 null */
    private String className;

    /** 项目内获奖名次，取值 1~名额上限；综测总分降序，同分先申请优先 */
    private Integer rankNo;

    /** 状态：0待公示 1公示中 2已生效 */
    private Integer status;

    /** 状态文案：待公示/公示中/已生效；未回填时为 null */
    private String statusText;

    /** 公示开始日期，格式 yyyy-MM-dd；未进入公示时为 null */
    private LocalDate publicizeStart;

    /** 公示结束日期，格式 yyyy-MM-dd；未进入公示时为 null */
    private LocalDate publicizeEnd;

    /** 发文号（生效后回填），如「校学字〔2026〕8号」；未生效时为 null */
    private String docNo;

    /** 创建时间（即定名单时间），格式 yyyy-MM-dd HH:mm:ss */
    private LocalDateTime createTime;
}
