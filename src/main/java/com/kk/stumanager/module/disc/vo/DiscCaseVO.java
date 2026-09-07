package com.kk.stumanager.module.disc.vo;

import com.kk.stumanager.module.disc.entity.DiscCase;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 违纪事件出参 VO（列表/详情共用）。
 *
 * 【知识点①】VO 与实体的边界（第 4 课知识点，本模块标准动作）：
 *   实体只装自己表的列；列表页要展示"学生姓名/班级名/登记人姓名/决定文号/级别文案"，
 *   这些来自 JOIN 的列装不进实体 → 查询直接返回 VO，XML 里 AS 别名映射到同名属性。
 *
 * 【知识点②】文案翻译放在 Service 而不是 SQL（编码入库、文案出库）：
 *   discLevelText / decisionStatusText 由 Service 用 DiscLevel/DiscStatus 枚举翻译，
 *   数据库只存数字码。好处：文案想改（如"记过"改"记过处分"）只改枚举一处，不动 SQL。
 *
 * 【知识点③】BeanUtils.copyProperties 的"同名属性才拷贝"特性：
 *   from(entity) 只拷贝实体与 VO 共有的基础字段，JOIN 字段必须由 XML 映射或显式 set——
 *   忘了显式 set 的关联字段永远是 null（踩坑 #13 记录过的坑）。
 */
@Data
public class DiscCaseVO {

    private Long id;
    private Long studentId;

    /** 学生姓名（JOIN stu_student 带出） */
    private String studentName;

    /** 班级名称（JOIN edu_class 带出） */
    private String className;

    private LocalDateTime occurTime;
    private String location;
    private String description;
    private Long reporterId;

    /** 登记人姓名（JOIN sys_user 带出） */
    private String reporterName;

    /** 事件状态：0待处理 1已处分 */
    private Integer status;
    private LocalDateTime createTime;

    // ===== 处分决定信息（LEFT JOIN disc_decision 带出；未处分时全为 null）=====

    /** 处分决定ID（告知生效/申诉/解除的前端入口用） */
    private Long decisionId;

    private String decisionNo;

    /** 处分级别码（1~5） */
    private Integer discLevel;

    /** 处分级别文案（Service 用 DiscLevel 翻译，如 记过） */
    private String discLevelText;

    /** 决定状态码（0决定中 1已生效 2已解除） */
    private Integer decisionStatus;

    /** 决定状态文案（Service 用 DiscStatus 翻译） */
    private String decisionStatusText;

    /** 实体 -> VO 基础字段拷贝（JOIN 字段由 XML 映射、文案字段由 Service 翻译） */
    public static DiscCaseVO from(DiscCase discCase) {
        DiscCaseVO vo = new DiscCaseVO();
        BeanUtils.copyProperties(discCase, vo);
        return vo;
    }
}
