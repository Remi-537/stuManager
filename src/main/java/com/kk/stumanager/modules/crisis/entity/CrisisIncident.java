package com.kk.stumanager.modules.crisis.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 突发事件实体：与 crisis_incident 表一一对应。
 *
 * 【知识点①：业务编号与主键分离】incident_no 是给人看的（CJ20260908001），
 * id 是给数据库/接口用的。对外展示、归档、口头汇报都用编号——
 * 把"业务标识"和"技术主键"分开，是第 3 课定稿的全局设计（见论文素材 3.2）。
 *
 * 【知识点②：三列冗余换数据范围】student_id 是主责学生，class_id/college_id 是**冗余**出来的范围键。
 * 为什么不每次 JOIN stu_student→edu_class 算？
 *   ① 危机查询是高频操作（值班表、态势看板），JOIN 越少越快；
 *   ② 学生转班/转专业后，历史事件应保留"当时"的归属——冗余反而是正确的历史快照。
 * 代价：写入时必须由 Service 同源保证三列一致（新增事件时统一从学生档案取）。
 */
@Data
public class CrisisIncident {

    /** 主键 */
    private Long id;

    /** 事件编号（CJ+日期+流水，唯一，对外展示） */
    private String incidentNo;

    /** 类型：1人身安全 2心理危机 3舆情 4公共卫生 5自然灾害 6其他 */
    private Integer incidentType;

    /** 等级：1一般 2较大 3重大 4特别重大 */
    private Integer incidentLevel;

    /** 事件标题 */
    private String title;

    /** 发生时间 */
    private LocalDateTime occurTime;

    /** 发生地点 */
    private String location;

    /** 事件描述（必填，上报即存） */
    private String description;

    /** 主责学生档案ID（可空：如公共卫生事件无单一主责学生） */
    private Long studentId;

    /** 班级ID（冗余：辅导员本班范围） */
    private Long classId;

    /** 学院ID（冗余：书记/院长本院范围） */
    private Long collegeId;

    /** 涉及学生ID列表（逗号分隔，仅展示用） */
    private String involveStudentIds;

    /** 上报人用户ID */
    private Long reporterId;

    /** 上报时间 */
    private LocalDateTime reportTime;

    /** 状态机：0待处置 1处置中 2已处置 3已复盘 */
    private Integer status;

    /** 处置结论（标记已处置时写入） */
    private String conclusion;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;
}
