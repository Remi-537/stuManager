package com.kk.stumanager.module.aid.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 困难认定申请响应模型
 *
 * <p>对应接口：GET /aid/difficulty/page（困难认定分页，dean/书记本院、辅导员本班、学生本人可见）。
 *
 * <p>studentName/className 由 XML JOIN 带出（联表字段装不进实体 → 返回 VO）；
 * levelText/statusText 由 Service 翻译（字典 label / 状态枚举 text）。
 */
@Data
public class AidDifficultyApplyVO {

    /** 困难认定申请ID（主键，不可为 null；来源：aid_difficulty_apply.id） */
    private Long id;
    /** 学生档案ID（不可为 null；来源：aid_difficulty_apply.student_id → stu_student.id） */
    private Long studentId;

    /** 学生姓名（联表查询填充，未关联时为 null；来源：stu_student.name） */
    private String studentName;

    /** 班级名称（联表查询填充，未关联时为 null；来源：edu_class.class_name） */
    private String className;

    /** 申请理由（家庭情况说明）（不可为 null，≤1000 字符；来源：aid_difficulty_apply.reason） */
    private String reason;

    /** 认定结果等级编码（可为 null，申请时为 null、认定通过后回填；字典 difficulty_level：special特别困难/comparative比较困难/general一般困难；来源：aid_difficulty_apply.level） */
    private String level;

    /** 认定等级文案（来源：Service 用字典 difficulty_level 的 dict_label 翻译，如 特别困难；level 为 null 时保持 null） */
    private String levelText;

    /** 困难认定状态（不可为 null；0待评议 1待学院审核 2已认定 3未通过；来源：aid_difficulty_apply.status，字典取自 AidDifficultyStatus 枚举） */
    private Integer status;

    /** 认定状态文案（不可为 null；来源：Service 用 AidDifficultyStatus.of(status).getText() 翻译，如 待评议） */
    private String statusText;

    /** 审核意见（可为 null，申请时为 null、评审时由 AidReviewCreate.opinion 回填，≤500 字符；来源：aid_difficulty_apply.remark） */
    private String remark;
    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；不可为 null；来源：aid_difficulty_apply.create_time） */
    private LocalDateTime createTime;
}
