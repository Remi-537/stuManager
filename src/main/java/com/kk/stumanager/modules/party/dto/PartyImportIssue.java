package com.kk.stumanager.modules.party.dto;

import lombok.Data;

/** 党员档案导入的一条校验问题。 */
@Data
public class PartyImportIssue {

    /** Excel 行号（表头为第 1 行，数据从第 2 行开始） */
    private int rowNum;

    private String userNo;

    private String name;

    /** ERROR 阻止提交；WARNING 允许提交 */
    private String level;

    private String reason;

    public static PartyImportIssue error(int rowNum, String userNo, String name, String reason) {
        return issue(rowNum, userNo, name, "ERROR", reason);
    }

    public static PartyImportIssue warning(int rowNum, String userNo, String name, String reason) {
        return issue(rowNum, userNo, name, "WARNING", reason);
    }

    private static PartyImportIssue issue(int rowNum, String userNo, String name, String level, String reason) {
        PartyImportIssue issue = new PartyImportIssue();
        issue.setRowNum(rowNum);
        issue.setUserNo(userNo);
        issue.setName(name);
        issue.setLevel(level);
        issue.setReason(reason);
        return issue;
    }
}
