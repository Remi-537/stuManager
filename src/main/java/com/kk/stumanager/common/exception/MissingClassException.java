package com.kk.stumanager.common.exception;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.student.dto.StuStudentImportResult;

/**
 * 导入时班级不存在：携带缺失班级信息，供预检汇总后前端弹窗处理。
 */
public class MissingClassException extends BusinessException {

    private final StuStudentImportResult.MissingClass missingClass;

    public MissingClassException(StuStudentImportResult.MissingClass missingClass) {
        super("班级不存在: " + missingClass.getClassName());
        this.missingClass = missingClass;
    }

    public StuStudentImportResult.MissingClass getMissingClass() {
        return missingClass;
    }
}
