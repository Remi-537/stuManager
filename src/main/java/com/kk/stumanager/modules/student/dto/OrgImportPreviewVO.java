package com.kk.stumanager.modules.student.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 架构导入预览结果。 */
@Data
public class OrgImportPreviewVO {

    private boolean canCommit;
    private String mode;
    private int totalRows;
    private int errorCount;
    private int warningCount;
    private List<OrgImportSheetSummary> sheets = new ArrayList<>();
    private List<OrgImportIssue> issues = new ArrayList<>();
    /** 专业/班级引用但库里和文件里都不存在的学院，前端据此弹窗确认已有或新建 */
    private List<MissingCollege> missingColleges = new ArrayList<>();

    public boolean hasError() {
        return errorCount > 0;
    }

    /** 缺失学院（按编码聚合，多行引用只出现一次）。 */
    @Data
    public static class MissingCollege {

        /** 文件中引用的学院编码 */
        private String collegeCode;
        /** 引用该学院的行号（Sheet 内行号） */
        private List<Integer> rowNumbers = new ArrayList<>();
        /** 引用该学院的专业名称示例（最多 5 个） */
        private List<String> majorNames = new ArrayList<>();
        /** 引用行数 */
        private int count;
    }
}
