package com.kk.stumanager.modules.enlist.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 政审统计响应模型（分页列表用）。
 *
 * 字段与「征兵工作资料」政审统计 Sheet 一一对应；数据范围：admin 全量、
 * 书记/院长本院（collegeName 匹配）、辅导员本班（className 匹配）。
 */
@Data
public class EnlistPoliticalVO {

    /** 主键 */
    private Long id;

    /** 应征年份（yyyy） */
    private String applyYear;

    /** 批次（春季/秋季） */
    private String batch;

    /** 学院名称 */
    private String collegeName;

    /** 班级（专业全称） */
    private String className;

    /** 班主任 */
    private String classTeacher;

    /** 政审学生 */
    private String reviewStudents;

    /** 学历情况：毕业班/在校生/毕业生 */
    private String educationStatus;

    /** 学制（专科二年/本科4年等） */
    private String schoolingYears;

    /** 邮政运单号 */
    private String trackingNo;

    /** 收件人 */
    private String receiver;

    /** 收件地址 */
    private String receiverAddress;

    /** 寄件人 */
    private String sender;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
