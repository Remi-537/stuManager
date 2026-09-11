package com.kk.stumanager.modules.employment.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 就业升学信息实体：与 employment_info 表一一对应。
 *
 * 【设计说明：学生填报型模块】学生本人填报毕业去向，辅导员本班确认，
 * 书记/院长本院查看统计。一人一年一条（按毕业年份）。
 *
 * 【三列冗余同源】student_id/class_id/college_id 与其他模块同款。
 */
@Data
public class EmploymentInfo {

    /** 主键 */
    private Long id;

    /** 学生档案ID（→stu_student.id） */
    private Long studentId;

    /** 班级ID（冗余：辅导员本班范围） */
    private Long classId;

    /** 学院ID（冗余：书记/院长本院范围） */
    private Long collegeId;

    /** 毕业年份（yyyy，一人一年一条） */
    private String graduateYear;

    /** 去向类型：1就业 2升学 3考公 4创业 5待就业 6其他 */
    private Integer destinationType;

    /** 单位名称（就业/考公时填，可空） */
    private String companyName;

    /** 职位（就业时填，可空） */
    private String position;

    /** 录取院校（升学时填，可空） */
    private String schoolName;

    /** 录取专业（升学时填，可空） */
    private String major;

    /** 薪资（就业时填，可空，单位元/月） */
    private BigDecimal salary;

    /** 状态机：0待确认 1已确认 2已驳回 */
    private Integer status;

    /** 确认人用户ID */
    private Long confirmBy;

    /** 确认时间 */
    private LocalDateTime confirmTime;

    /** 驳回原因（驳回时填） */
    private String rejectReason;

    /** 备注（学生填报时可填） */
    private String remark;

    /** 逻辑删除：0正常 1已删除 */
    private Integer deleted;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}