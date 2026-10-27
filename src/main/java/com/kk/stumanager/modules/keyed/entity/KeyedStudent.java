package com.kk.stumanager.modules.keyed.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 重点关注学生实体：与 keyed_student 表一一对应。
 *
 * 【设计说明：与危机事件同源的"三列冗余"】student_id 指向学生档案，
 * class_id/college_id 是建档时从学生档案带出的**范围冗余列**——
 * 辅导员本班、书记/院长本院的范围过滤只看这两列，不必每次 JOIN 学生表；
 * 学生转班后历史档案保留"当时"的归属（快照语义）。
 *
 * 【敏感提示】重点学生档案涉及个人隐私，学生角色对本模块完全不可见
 * （Controller 无学生权限点 + Service 范围兜底 -1，双保险，同危机模块口径）。
 */
@Data
public class KeyedStudent {

    /** 主键 */
    private Long id;

    /** 学生档案ID（→stu_student.id，必填） */
    private Long studentId;

    /** 班级ID（冗余：辅导员本班范围） */
    private Long classId;

    /** 学院ID（冗余：书记/院长本院范围） */
    private Long collegeId;

    /** 关注类别：1心理健康 2宗教信仰 3身体疾病 4学业困难 5行为困难 6经济困难 7其他 */
    private Integer category;

    /** 关注等级：1一般 2重点 3紧急 */
    private Integer level;

    /** 建档原因（必填） */
    private String reason;

    /** 状态：0在档 1已解除 */
    private Integer status;

    /** 解除原因（解除时必填） */
    private String resolveReason;

    /** 解除人用户ID */
    private Long resolveBy;

    /** 解除时间 */
    private LocalDateTime resolveTime;

    /** 建档人用户ID */
    private Long creatorId;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}