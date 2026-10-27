package com.kk.stumanager.modules.enlist.service.impl;

import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.enlist.dto.EnlistImportResult;
import com.kk.stumanager.modules.enlist.dto.EnlistRosterImport;
import com.kk.stumanager.modules.enlist.service.EnlistService;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.HashSet;
import java.util.Set;

/**
 * 征兵花名册导入监听器：每行一个事务，失败只记明细不中断整批。
 *
 * 与服务层的关系同学生导入：监听器持有的是 Service 代理对象，
 * 逐行调用 importRosterRow（@Transactional）才会真正开启行级事务。
 */
@Slf4j
public class EnlistRosterImportListener extends AnalysisEventListener<EnlistRosterImport> {

    private final EnlistService enlistService;
    private final Integer source;
    private final String applyYear;
    private final Set<String> seenStudentNos = new HashSet<>();

    @Getter
    private final EnlistImportResult result = new EnlistImportResult();

    public EnlistRosterImportListener(EnlistService enlistService, Integer source, String applyYear) {
        this.enlistService = enlistService;
        this.source = source;
        this.applyYear = applyYear;
    }

    @Override
    public void invoke(EnlistRosterImport row, AnalysisContext context) {
        int excelRowNum = context.readRowHolder().getRowIndex() + 2;
        result.setTotal(result.getTotal() + 1);

        String studentNo = trimToNull(row.getStudentNo());
        if (studentNo == null) {
            fail(excelRowNum, null, null, "学号不能为空");
            return;
        }
        if (!seenStudentNos.add(studentNo)) {
            fail(excelRowNum, studentNo, null, "文件内学号重复: " + studentNo);
            return;
        }

        try {
            enlistService.importRosterRow(row, source, applyYear);
            result.setSuccess(result.getSuccess() + 1);
        } catch (BusinessException e) {
            fail(excelRowNum, studentNo, null, e.getMessage());
        }
    }

    private void fail(int rowNum, String studentNo, String idCard, String reason) {
        result.setFail(result.getFail() + 1);
        result.addError(rowNum, studentNo, idCard, reason);
    }

    private static String trimToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        return value.isEmpty() ? null : value;
    }

    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        log.info("征兵花名册导入完成：共 {} 行，成功 {} 行，失败 {} 行",
                result.getTotal(), result.getSuccess(), result.getFail());
    }
}
