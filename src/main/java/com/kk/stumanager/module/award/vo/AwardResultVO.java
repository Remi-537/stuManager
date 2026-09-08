package com.kk.stumanager.module.award.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 获奖结果 VO（分页列表项 / 公示名单项）。
 * itemName/studentName/className 由 XML JOIN 带出；状态文案由 Service 翻译。
 */
@Data
public class AwardResultVO {

    private Long id;

    private Long itemId;

    /** 奖项名称（JOIN 带出） */
    private String itemName;

    private Long studentId;

    /** 学生姓名（JOIN 带出） */
    private String studentName;

    /** 班级名称（JOIN 带出） */
    private String className;

    /** 项目内获奖名次（1~名额） */
    private Integer rankNo;

    /** 状态机：0待公示 1公示中 2已生效 */
    private Integer status;

    /** 状态文案（Service 翻译） */
    private String statusText;

    private LocalDate publicizeStart;

    private LocalDate publicizeEnd;

    /** 发文号（生效后回填） */
    private String docNo;

    private LocalDateTime createTime;
}
