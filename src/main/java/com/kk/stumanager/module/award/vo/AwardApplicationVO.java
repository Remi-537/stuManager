package com.kk.stumanager.module.award.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 奖项申请响应模型
 *
 * <p>用于 GET /award/application/page 分页列表项（含学生自荐与辅导员推荐两类申请）。</p>
 *
 * <p>itemName / studentName / className / collegeName / recommendByName 由 XML LEFT JOIN 带出；
 * applyType、status 的中文文案由 Service 翻译。</p>
 *
 * <p>第 25 课知识点：一份申请两级审核 + 名额竞争——
 * 待审核(0) → 学院通过(1) → 学校通过(3) → 定名单「已获奖(5)/未获奖(6)」；
 * 学院驳回(2)、学校驳回(4) 是终态，驳回后需重新申请（每条申请状态只往前走，审计线干净）。</p>
 */
@Data
public class AwardApplicationVO {

    /** 申请主键；数据来源：award_application.id；非空 */
    private Long id;

    /** 奖项ID（→award_item.id）；数据来源：award_application.item_id；非空 */
    private Long itemId;

    /** 奖项名称；数据来源：XML LEFT JOIN award_item.item_name；奖项记录缺失时为 null */
    private String itemName;

    /** 学生档案ID（→stu_student.id）；数据来源：award_application.student_id；非空 */
    private Long studentId;

    /** 学生姓名；数据来源：XML LEFT JOIN stu_student.name；学生档案缺失时为 null */
    private String studentName;

    /** 班级名称；数据来源：XML LEFT JOIN edu_class.class_name（经学生所在班级）；学生未分班时为 null */
    private String className;

    /** 学院名称；数据来源：XML LEFT JOIN edu_college.college_name（经学生班级的学院），便于学院审核时确认归属；班级未归属学院时为 null */
    private String collegeName;

    /** 申请方式：1自荐 2辅导员推荐；数据来源：award_application.apply_type；非空（建表默认 1自荐） */
    private Integer applyType;

    /** 申请方式文案（自荐/辅导员推荐）；数据来源：Service 按 applyType 用 switch 常量翻译，未知码兜底「未知」；该字段由 Service 回填，未回填时为 null */
    private String applyTypeText;

    /** 申请理由 / 推荐意见；数据来源：award_application.reason；非空 */
    private String reason;

    /** 证明材料说明（附件清单/路径）；数据来源：award_application.materials；可空 */
    private String materials;

    /** 状态机：0待审核 1学院通过 2学院驳回 3学校通过 4学校驳回 5已获奖 6未获奖（AwardApplicationStatus 枚举）；数据来源：award_application.status；非空（新建申请固定为 0待审核） */
    private Integer status;

    /** 状态文案（待审核/学院通过/学院驳回/学校通过/学校驳回/已获奖/未获奖）；数据来源：Service 用 AwardApplicationStatus.of(code).getText() 翻译，未知码兜底「未知」；该字段由 Service 回填，未回填时为 null */
    private String statusText;

    /** 推荐人用户ID（→sys_user.id）；数据来源：award_application.recommend_by；可空（applyType=1 自荐时为 null） */
    private Long recommendBy;

    /** 推荐人姓名；数据来源：XML LEFT JOIN sys_user.real_name（别名 recommend_by_name）；自荐（recommend_by 为 null）或账号缺失时为 null */
    private String recommendByName;

    /** 创建时间（即申请时间）；格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；数据来源：award_application.create_time；非空 */
    private LocalDateTime createTime;
}
