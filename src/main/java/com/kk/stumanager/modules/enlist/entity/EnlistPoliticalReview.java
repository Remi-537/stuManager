package com.kk.stumanager.modules.enlist.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 征兵政审统计（第 81 课）：政审表寄送记录，按批次/学院/班级登记，无学生主键。
 *
 * 数据来源为「征兵工作资料」政审统计 Sheet 导入；寄件流转信息，独立于 enlist_record。
 */
@Data
public class EnlistPoliticalReview {

    /** 主键 */
    private Long id;

    /** 应征年份（导入时选择，yyyy） */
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

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
