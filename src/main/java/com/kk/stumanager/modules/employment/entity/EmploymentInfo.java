package com.kk.stumanager.modules.employment.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 就业升学信息实体：与 employment_info 表一一对应。
 *
 * 【第 83 课：协议台账】学生/辅导员按毕业年度登记去向；「已就业」走
 * 申请纸质协议 → 盖章上传 → 网签完成两阶段。一人一年可多条协议（换单位/毁约重签），
 * 统计按学生最新一条未作废记录去重。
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

    /** 毕业年份（yyyy） */
    private String graduateYear;

    /** 去向类型：1升学 2入伍 3已就业 4考公 5未就业 */
    private Integer agreementType;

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

    /** 协议阶段：1已申请纸质协议 2网签完成；NULL=不适用（升学/入伍/考公/未就业） */
    private Integer stage;

    /** 单位性质：1个体工商户 2企业 3机关事业单位 4其他 */
    private Integer employerNature;

    /** 纸质协议申请日期 */
    private LocalDate applyDate;

    /** 盖章上传日期（有值即网签完成） */
    private LocalDate stampDate;

    /** 校内指导老师（导入文本，不强制关联账号） */
    private String teacherName;

    /** 作废：0正常 1已作废（毁约/换单位后旧协议保留） */
    private Integer invalid;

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