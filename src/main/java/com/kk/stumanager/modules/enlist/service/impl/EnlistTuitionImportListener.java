package com.kk.stumanager.modules.enlist.service.impl;

import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.enlist.dto.EnlistImportResult;
import com.kk.stumanager.modules.enlist.dto.EnlistTuitionImport;
import com.kk.stumanager.modules.enlist.service.EnlistService;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.HashSet;
import java.util.Set;

/**
 * 学费资助汇总导入监听器：按身份证号匹配学生，每行一个事务。
 */
@Slf4j
public class EnlistTuitionImportListener extends AnalysisEventListener<EnlistTuitionImport> {

    private final EnlistService enlistService;
    private final Integer source;
    private final String applyYear;
    private final Set<String> seenIdCards = new HashSet<>();

    @Getter
    private final EnlistImportResult result = new EnlistImportResult();

    public EnlistTuitionImportListener(EnlistService enlistService, Integer source, String applyYear) {
        this.enlistService = enlistService;
        this.source = source;
        this.applyYear = applyYear;
    }

    @Override
    public void invoke(EnlistTuitionImport row, AnalysisContext context) {
        int excelRowNum = context.readRowHolder().getRowIndex() + 2;
        result.setTotal(result.getTotal() + 1);

        String idCard = normalizeIdCard(row.getIdCard());
        if (idCard == null) {
            fail(excelRowNum, null, null, "身份证号不能为空");
            return;
        }
        if (!seenIdCards.add(idCard)) {
            fail(excelRowNum, null, idCard, "文件内身份证号重复: " + idCard);
            return;
        }

        try {
            enlistService.importTuitionRow(row, source, applyYear);
            result.setSuccess(result.getSuccess() + 1);
        } catch (BusinessException e) {
            fail(excelRowNum, null, idCard, e.getMessage());
        }
    }

    private void fail(int rowNum, String studentNo, String idCard, String reason) {
        result.setFail(result.getFail() + 1);
        result.addError(rowNum, studentNo, idCard, reason);
    }

    /** 身份证号统一去空格并转大写（校验位 X 大小写不敏感） */
    public static String normalizeIdCard(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.replaceAll("\\s+", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }

    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        log.info("征兵学费资助导入完成：共 {} 行，成功 {} 行，失败 {} 行",
                result.getTotal(), result.getSuccess(), result.getFail());
    }
}
