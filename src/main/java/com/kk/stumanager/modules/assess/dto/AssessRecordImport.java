package com.kk.stumanager.modules.assess.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 综测打分导入行模型
 *
 * EasyExcel 专用行模型，不是接口请求/响应模型，不参与 API 文档。
 * 模板列：学号 / 姓名 / 指标编码 / 评分人类型 / 分值 / 备注。
 * 姓名只作人工核对（匹配以学号为准）；评分人类型支持中文（自评/班评/辅导员评）或数字（1/2/3）。
 *
 * @ignore
 */
@Data
public class AssessRecordImport {

    @ExcelProperty("学号")
    private String studentNo;

    @ExcelProperty("姓名")
    private String studentName;

    @ExcelProperty("指标编码")
    private String indicatorCode;

    @ExcelProperty("评分人类型")
    private String scorerTypeText;

    @ExcelProperty("分值")
    private BigDecimal score;

    @ExcelProperty("备注")
    private String remark;
}
