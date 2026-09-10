package com.kk.stumanager.module.assess.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 测评结果响应模型
 *
 * <p>用于 GET /assess/result/page 分页列表项（学生本人视图只返回 status ≥ 1 的定稿行）。</p>
 *
 * <p>studentName / className 由 XML LEFT JOIN stu_student、edu_class 带出；statusText 由 Service 用 AssessResultStatus 枚举翻译。
 * totalScore / classRank / collegeRank 由方案计算任务（POST /assess/scheme/{id}/calculate）生成并落库快照。</p>
 *
 * <p>第 23 课知识点：结果状态机 草稿(0) → 已发布(1) → 已公示(2) 为方案级批量推进；
 * 同一张表对不同角色暴露不同行集——行级（数据范围）+ 值级（publishedOnly 状态）双层过滤。</p>
 */
@Data
public class AssessResultVO {

    /** 结果主键；数据来源：assess_result.id；非空 */
    private Long id;

    /** 方案ID（→assess_scheme.id）；数据来源：assess_result.scheme_id；非空（结果依附方案） */
    private Long schemeId;

    /** 学生档案ID（→stu_student.id）；数据来源：assess_result.student_id；非空 */
    private Long studentId;

    /** 学生姓名；数据来源：XML LEFT JOIN stu_student.name；学生档案被删除时为 null */
    private String studentName;

    /** 班级名称；数据来源：XML LEFT JOIN edu_class.class_name（经学生所在班级）；学生未分班时为 null */
    private String className;

    /** 总分（加权求和结果，计算时快照）；计算口径 = Σ(叶子指标三类评分算术平均 × 权重/100)，中间保留 4 位、最终 setScale(2) 收敛，即保留 2 位小数；数据来源：assess_result.total_score；非空 */
    private BigDecimal totalScore;

    /** 班级排名（同分并列，1,1,3 式）；取值范围 ≥1；数据来源：assess_result.class_rank；可空（计算时学生缺班级归属则该维度名次不写） */
    private Integer classRank;

    /** 学院排名（同分并列，1,1,3 式）；取值范围 ≥1；数据来源：assess_result.college_rank；可空（班级未归属学院时该维度名次不写） */
    private Integer collegeRank;

    /** 状态机：0草稿 1已发布 2已公示（AssessResultStatus 枚举）；数据来源：assess_result.status；非空（计算生成时为 0草稿） */
    private Integer status;

    /** 状态文案（草稿/已发布/已公示）；数据来源：Service 用 AssessResultStatus.of(code).getText() 翻译；该字段由 Service 回填，未回填时为 null */
    private String statusText;

    /** 创建时间；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：assess_result.create_time；非空 */
    private LocalDateTime createTime;
}
