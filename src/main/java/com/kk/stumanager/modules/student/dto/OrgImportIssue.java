package com.kk.stumanager.modules.student.dto;

import lombok.Data;

/** 组织架构导入的一条校验问题。 */
@Data
public class OrgImportIssue {

    /** 学院 / 专业 / 班级 */
    private String sheet;

    /** Excel 数据行号（表头为第 1 行，数据从第 2 行开始） */
    private int rowNum;

    /** 该行编码（为空时原样返回，便于定位） */
    private String code;

    /** 该行名称 */
    private String name;

    /** ERROR 阻止提交；WARNING 允许提交 */
    private String level;

    private String reason;

    public static OrgImportIssue error(String sheet, int rowNum, String code, String name, String reason) {
        return issue(sheet, rowNum, code, name, "ERROR", reason);
    }

    public static OrgImportIssue warning(String sheet, int rowNum, String code, String name, String reason) {
        return issue(sheet, rowNum, code, name, "WARNING", reason);
    }

    private static OrgImportIssue issue(String sheet, int rowNum, String code, String name,
                                       String level, String reason) {
        OrgImportIssue issue = new OrgImportIssue();
        issue.setSheet(sheet);
        issue.setRowNum(rowNum);
        issue.setCode(code);
        issue.setName(name);
        issue.setLevel(level);
        issue.setReason(reason);
        return issue;
    }
}
