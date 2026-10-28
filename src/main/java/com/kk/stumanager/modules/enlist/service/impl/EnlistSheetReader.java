package com.kk.stumanager.modules.enlist.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Excel 全表读取工具（第 81 课）：无模型逐行读取所有 Sheet。
 *
 * 真实下发文件带大标题行、表头可能不在第 1 行，因此不能用固定 headRowNumber +
 * 注解模型；这里把每个 Sheet 读成「行号 → (列号 → 单元格文本)」，
 * 表头识别与布局判断交给 EnlistServiceImpl。
 *
 * 数值单元格（Excel 日期串行数 45536、纯数字学费等）由 EasyExcel 转 General 显示文本，
 * 空白单元格不出现在 Map 中。
 */
final class EnlistSheetReader {

    /** 一个 Sheet 的原始行：rows 顺序即 Excel 行序（下标 0 = Excel 第 1 行）。 */
    record SheetData(String name, List<LinkedHashMap<Integer, String>> rows) {
        /** 取指定下标行的单元格文本（越界/空返回 null） */
        String cell(int rowIndex, int col) {
            if (rowIndex < 0 || rowIndex >= rows.size()) return null;
            return rows.get(rowIndex).get(col);
        }
    }

    private EnlistSheetReader() {
    }

    static List<SheetData> read(InputStream inputStream) {
        List<SheetData> sheets = new ArrayList<>();
        AnalysisEventListener<LinkedHashMap<Integer, String>> listener =
                new AnalysisEventListener<>() {
                    private int currentSheetNo = -1;
                    private String currentName;
                    private List<LinkedHashMap<Integer, String>> currentRows;

                    @Override
                    public void invoke(LinkedHashMap<Integer, String> row, AnalysisContext context) {
                        int sheetNo = context.readSheetHolder().getSheetNo();
                        if (sheetNo != currentSheetNo) {
                            flush();
                            currentSheetNo = sheetNo;
                            currentName = context.readSheetHolder().getSheetName();
                            currentRows = new ArrayList<>();
                        }
                        currentRows.add(row);
                    }

                    @Override
                    public void doAfterAllAnalysed(AnalysisContext context) {
                        flush();
                    }

                    private void flush() {
                        if (currentRows != null) {
                            sheets.add(new SheetData(currentName, currentRows));
                            currentRows = null;
                        }
                    }
                };
        EasyExcel.read(inputStream).headRowNumber(0).registerReadListener(listener).doReadAll();
        return sheets;
    }
}
