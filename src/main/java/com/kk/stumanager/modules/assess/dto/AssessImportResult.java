package com.kk.stumanager.modules.assess.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 综测打分导入结果
 *
 * 随导入接口返回的响应体（POST /assess/record/import 的 data），**不忽略**——
 * 它是接口响应模型，Apifox 里必须能看到 total/success/fail/errors。
 * 逐行独立处理：坏行只记录错误，不影响好行。
 */
@Data
public class AssessImportResult {

    /** 总行数 */
    /** 总记录数 */
    private int total;

    /** 成功行数 */
    /** 成功条数 */
    private int success;

    /** 失败行数 */
    /** 失败条数 */
    private int fail;

    /** 错误明细（行号 + 原因） */
    private List<String> errors = new ArrayList<>();
}
