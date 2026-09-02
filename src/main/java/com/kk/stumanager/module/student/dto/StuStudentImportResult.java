package com.kk.stumanager.module.student.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 导入结果：前端拿到后展示「成功 N 行、失败 M 行 + 逐行失败原因」。
 *
 * 设计要点：失败绝不让整个导入中断——把每行错误收集起来一次返回，
 * 管理员照着错误明细改 Excel，改完重导即可。
 *
 * 你的任务：按 TODO-1~4 补全（完整答案：教程文档第 10 课第 4 步）。
 * 内部静态类知识点：static 内部类不持有外部类实例的引用，可以独立 new；
 * final 字段 + 全参构造器 = 不可变，创建后不允许改（错误信息不需要改）。
 */
@Data
public class StuStudentImportResult {

    // TODO-1: 三个统计字段（int 基本类型，默认 0）：
    //         private int total;      // 数据总行数（不含表头）
    //         private int success;    // 成功建档数
    //         private int fail;       // 失败行数

    // TODO-2: 失败明细列表（先 new 好，外部直接 add，不怕空指针）：
    //         private List<ImportError> errors = new ArrayList<>();

    // TODO-3: 工具方法 addError(int rowNum, String studentNo, String reason)
    //         —— 一行：this.errors.add(new ImportError(rowNum, studentNo, reason));
    //         把「组装明细对象」的动作收在结果类里，调用方一行搞定。

    // TODO-4: 内部静态类 ImportError（放在本类内部、TODO-3 之后）：
    //         @Data
    //         public static class ImportError {
    //             private final int rowNum;        // Excel 第几行（表头算第 1 行）
    //             private final String studentNo;  // 该行学号（错了就原样返回，方便定位）
    //             private final String reason;     // 失败原因（业务校验抛出的 message）
    //             public ImportError(int rowNum, String studentNo, String reason) { ...三个 this 赋值... }
    //         }
}
