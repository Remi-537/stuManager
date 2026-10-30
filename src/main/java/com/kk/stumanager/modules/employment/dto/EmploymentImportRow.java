package com.kk.stumanager.modules.employment.dto;

import lombok.Data;

/**
 * 就业协议导入行（第 83 课）：解析阶段只保留原始文本，落库前再统一校验与转换。
 */
@Data
public class EmploymentImportRow {

    /** Sheet 名（错误定位用） */
    private String sheetName;

    /** Excel 行号（1 起） */
    private int rowNum;

    /** 学号（匹配学生档案的唯一键） */
    private String studentNo;

    /** 姓名（与档案不一致时记错误，防止学号错位） */
    private String studentName;

    /** 工作单位 */
    private String companyName;

    /** 单位性质文本（个体工商户/企业/机关事业单位/其他，可空） */
    private String employerNatureText;

    /** 去向类型文本（升学/入伍/已就业/考公/未就业，可空=已就业） */
    private String agreementTypeText;

    /** 申请日期原文（支持多种格式） */
    private String applyDateText;

    /** 盖章上传日期原文（支持多种格式；有值即网签完成） */
    private String stampDateText;

    /** 校内指导老师 */
    private String teacherName;

    /** 备注 */
    private String remark;
}
