package com.kk.stumanager.module.disc.vo;

import com.kk.stumanager.module.disc.entity.DiscCase;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 违纪事件响应模型
 *
 * <p>对应接口：GET /disc/case/page（违纪事件分页，列表/详情共用）。
 *
 * <p>【知识点①】VO 与实体的边界（第 4 课知识点，本模块标准动作）：
 *   实体只装自己表的列；列表页要展示"学生姓名/班级名/登记人姓名/决定文号/级别文案"，
 *   这些来自 JOIN 的列装不进实体 → 查询直接返回 VO，XML 里 AS 别名映射到同名属性。
 *
 * <p>【知识点②】文案翻译放在 Service 而不是 SQL（编码入库、文案出库）：
 *   discLevelText / decisionStatusText 由 Service 用 DiscLevel/DiscStatus 枚举翻译，
 *   数据库只存数字码。好处：文案想改（如"记过"改"记过处分"）只改枚举一处，不动 SQL。
 *
 * <p>【知识点③】BeanUtils.copyProperties 的"同名属性才拷贝"特性：
 *   from(entity) 只拷贝实体与 VO 共有的基础字段，JOIN 字段必须由 XML 映射或显式 set——
 *   忘了显式 set 的关联字段永远是 null（踩坑 #13 记录过的坑）。
 */
@Data
public class DiscCaseVO {

    /** 违纪事件ID（主键，不可为 null；来源：disc_case.id） */
    private Long id;
    /** 违纪学生档案ID（不可为 null；来源：disc_case.student_id → stu_student.id） */
    private Long studentId;

    /** 学生姓名（联表查询填充，未关联时为 null；来源：stu_student.name） */
    private String studentName;

    /** 班级名称（联表查询填充，未关联时为 null；来源：edu_class.class_name） */
    private String className;

    /** 违纪发生时间（格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；不可为 null；来源：disc_case.occur_time） */
    private LocalDateTime occurTime;
    /** 违纪地点（可为 null，≤100 字符；来源：disc_case.location） */
    private String location;
    /** 违纪事实描述（不可为 null，≤1000 字符；来源：disc_case.description） */
    private String description;
    /** 登记人ID（不可为 null；来源：disc_case.reporter_id → sys_user.id） */
    private Long reporterId;

    /** 登记人姓名（联表查询填充，未关联时为 null；来源：sys_user.real_name） */
    private String reporterName;

    /** 违纪事件状态（不可为 null；0待处理 1已处分；来源：disc_case.status） */
    private Integer status;
    /** 创建时间（格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，序列化为 ISO-8601）；不可为 null；来源：disc_case.create_time） */
    private LocalDateTime createTime;

    // ===== 处分决定信息（LEFT JOIN disc_decision 带出；未处分时全为 null）=====

    /** 处分决定ID（联表查询填充，未作处分决定时为 null；来源：disc_decision.id；告知生效/申诉/解除的前端入口用） */
    private Long decisionId;

    /** 处分决定文号（联表查询填充，未作处分决定时为 null；来源：disc_decision.decision_no，如 校学字〔2026〕12号） */
    private String decisionNo;

    /** 处分级别码（联表查询填充，未作处分决定时为 null；1警告 2严重警告 3记过 4留校察看 5开除学籍；来源：disc_decision.disc_level，字典取自 DiscLevel 枚举） */
    private Integer discLevel;

    /** 处分级别文案（来源：Service 用 DiscLevel 翻译，如 记过；discLevel 为 null 时保持 null） */
    private String discLevelText;

    /** 处分决定状态码（联表查询填充，未作处分决定时为 null；0决定中 1已生效 2已解除；来源：disc_decision.status，字典取自 DiscStatus 枚举） */
    private Integer decisionStatus;

    /** 处分决定状态文案（来源：Service 用 DiscStatus 翻译；decisionStatus 为 null 时保持 null） */
    private String decisionStatusText;

    /** 实体 -> VO 基础字段拷贝（JOIN 字段由 XML 映射、文案字段由 Service 翻译） */
    public static DiscCaseVO from(DiscCase discCase) {
        DiscCaseVO vo = new DiscCaseVO();
        BeanUtils.copyProperties(discCase, vo);
        return vo;
    }
}
