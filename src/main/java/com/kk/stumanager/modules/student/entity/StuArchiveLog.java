package com.kk.stumanager.modules.student.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学生归档操作日志（stu_archive_log 表）。
 *
 * 每个学生每次归档写一条，batch_no 用于把整班归档的操作串联成一批。
 */
@Data
public class StuArchiveLog {

    /** 主键 */
    private Long id;

    /** 归档批次号 */
    private String batchNo;

    /** 学生档案 ID */
    private Long studentId;

    /** 归档时姓名快照 */
    private String studentName;

    /** 归档时学号快照 */
    private String studentNo;

    /** 归档时班级 ID */
    private Long classId;

    /** 归档时班级名称快照 */
    private String className;

    /** 归档前学籍状态：1休学 2退学 3毕业 */
    private Integer beforeStatus;

    /** 操作人 ID */
    private Long archiveBy;

    /** 操作人姓名快照 */
    private String archiveByName;

    /** 操作时间 */
    private LocalDateTime archiveTime;

    /** 归档原因 */
    private String archiveReason;

    /** 操作来源：SINGLE 单条 / CLASS 整班 */
    private String source;
}
