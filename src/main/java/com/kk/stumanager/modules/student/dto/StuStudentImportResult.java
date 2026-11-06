package com.kk.stumanager.modules.student.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 学生导入结果
 *
 * 随导入接口返回的响应体（POST /student/import 的 data），**不忽略**——
 * 前端拿到后展示「成功 N 行、失败 M 行 + 逐行失败原因」。
 * 失败绝不让整个导入中断：把每行错误收集起来一次返回，管理员照着错误明细改 Excel 重导即可。
 */
@Data
public class StuStudentImportResult {

    /** 当前结果对应的流程：IMPORT=正式导入，CHECK=只校验，PRECHECK=预检。 */
    private String mode;
    /** 读取流程是否完成；逐行容错导入即使存在失败行也会完成。 */
    private boolean committed;
    /** 正式导入中同时存在成功和失败行。 */
    private boolean partialSuccess;

    private int total;      // 数据总行数（不含表头）
    private int success;    // 成功建档数（dry-run 模式下 = 校验通过行数）
    private int fail;       // 失败行数

    /** 失败明细列表，无失败时为空列表 */
    private List<ImportError> errors = new ArrayList<>();

    /** 成功建档的初始凭据（仅正式导入返回；dry-run 为空） */
    private List<InitialCredential> initialCredentials = new ArrayList<>();

    /** 导入时不存在、需要用户选择已有班级或确认新建的班级 */
    private List<MissingClass> missingClasses = new ArrayList<>();

    /** 记录一个缺失班级；同名+同院系+同专业合并行号 */
    public void addMissingClass(MissingClass item) {
        for (MissingClass exist : missingClasses) {
            if (exist.getClassName().equals(item.getClassName())
                    && java.util.Objects.equals(exist.getCollegeId(), item.getCollegeId())
                    && java.util.Objects.equals(exist.getMajorId(), item.getMajorId())) {
                exist.getRowNumbers().addAll(item.getRowNumbers());
                exist.setCount(exist.getRowNumbers().size());
                return;
            }
        }
        item.setCount(item.getRowNumbers().size());
        missingClasses.add(item);
    }

    /** 缺失班级信息：前端据此弹出“选择已有班级 / 新建班级”窗口 */
    @Data
    public static class MissingClass {
        private String className;
        private String collegeName;
        private String majorName;
        private Long collegeId;
        private Long majorId;
        private String gradeSuggestion;
        private List<Integer> rowNumbers = new ArrayList<>();
        private int count;
    }

    /** 记一行导入错误 */
    public void addError(int rowNum, String studentNo, String reason) {
        ImportError e = new ImportError();
        e.setRowNum(rowNum);
        e.setStudentNo(studentNo);
        e.setReason(reason);
        this.errors.add(e);
    }

    /** 记一条成功建档的初始凭据（提示管理员告知本人） */
    public void addCredential(String studentNo, String name, String initialPassword) {
        InitialCredential credential = new InitialCredential();
        credential.setStudentNo(studentNo);
        credential.setName(name);
        credential.setInitialPassword(initialPassword);
        this.initialCredentials.add(credential);
    }

    /** 一条初始凭据：学号 / 姓名 / 初始密码（统一 123456） */
    @Data
    public static class InitialCredential {

        @ExcelProperty("学号")
        private String studentNo;

        @ExcelProperty("姓名")
        private String name;

        @ExcelProperty("初始密码")
        private String initialPassword;
    }

    /**
     * 一行导入错误。
     *
     * 校验报告「导入校验报告.xlsx」的一行：行号 / 学号 / 失败原因。
     */
    @Data
    public static class ImportError {
        @ExcelProperty("行号")
        private int rowNum;        // 出错的是 Excel 第几行（表头算第 1 行，数据从第 2 行起）

        @ExcelProperty("学号")
        private String studentNo;  // 该行学号（学号本身错了就原样返回，方便用户定位）

        @ExcelProperty("失败原因")
        private String reason;     // 失败原因（业务校验抛出的 message）
    }
}
