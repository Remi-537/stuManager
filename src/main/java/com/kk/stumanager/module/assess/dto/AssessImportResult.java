package com.kk.stumanager.module.assess.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 综测打分导入结果（第 29 课整改 22）。
 * 逐行独立处理：坏行只记录错误、不影响好行（与第 10 课学生导入同一套容错思路）。
 */
@Data
public class AssessImportResult {

    /** 总行数 */
    private int total;

    /** 成功行数 */
    private int success;

    /** 失败行数 */
    private int fail;

    /** 错误明细（行号 + 原因） */
    private List<String> errors = new ArrayList<>();
}
