package com.kk.stumanager.modules.party.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 党员档案批量导入模板行。
 *
 * <p>只导入"当前状态"：人员按学号/工号匹配系统中已有账号，不在此处新建账号或学生档案。</p>
 */
@Data
public class PartyImportRow {

    /** 人员类型：学生/教师；留空默认学生 */
    @ExcelProperty(value = "人员类型", index = 0)
    private String personTypeText;

    /** 学号/工号（必填，用于匹配系统内已有人员） */
    @ExcelProperty(value = "学号/工号", index = 1)
    private String userNo;

    /** 姓名（必填，须与系统记录一致，防止学号填错串档案） */
    @ExcelProperty(value = "姓名", index = 2)
    private String name;

    /** 当前阶段：填阶段名称或 1~6 阶段码；预备党员=5、正式党员=6 */
    @ExcelProperty(value = "当前阶段", index = 3)
    private String stageText;

    /** 支部名称（可空） */
    @ExcelProperty(value = "支部名称", index = 4)
    private String branchName;

    /** 入党日期（可空，yyyy-MM-dd） */
    @ExcelProperty(value = "入党日期", index = 5)
    private String joinDateText;

    /** 备注（可空） */
    @ExcelProperty(value = "备注", index = 6)
    private String remark;
}
