package com.kk.stumanager.common.excel;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 导入模板写出工具。
 *
 * <p>所有业务导入模板统一带一张“基础编码参照”Sheet，避免用户先去各管理页抄编码。
 * 这里集中处理响应头、中文文件名和多 Sheet 写出，避免各 Controller 各写一套。</p>
 */
public final class ExcelTemplateUtils {

    public static final String REFERENCE_SHEET_NAME = "基础编码参照";

    private ExcelTemplateUtils() {
    }

    /**
     * 写一个多 Sheet 模板，并在末尾附加基础编码参照页。
     *
     * @param response  HTTP 响应
     * @param fileName  下载文件名（中文）
     * @param sheets    业务 Sheet（可多个）
     * @param references 参照行；为空也会写表头，方便用户知道该 Sheet 存在
     */
    public static void writeWorkbook(HttpServletResponse response,
                                     String fileName,
                                     List<TemplateSheet> sheets,
                                     List<ImportReferenceRow> references) throws IOException {
        write(response, fileName, sheets, references, true);
    }

    /**
     * 写一个多 Sheet 模板，不附加“基础编码参照”页（模板自带专属参照 Sheet 时使用）。
     */
    public static void writeWorkbook(HttpServletResponse response,
                                     String fileName,
                                     List<TemplateSheet> sheets) throws IOException {
        write(response, fileName, sheets, List.of(), false);
    }

    private static void write(HttpServletResponse response,
                              String fileName,
                              List<TemplateSheet> sheets,
                              List<ImportReferenceRow> references,
                              boolean appendReference) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + encoded);

        try (ExcelWriter writer = EasyExcel.write(response.getOutputStream()).build()) {
            int index = 0;
            for (TemplateSheet sheet : sheets) {
                WriteSheet writeSheet = EasyExcel.writerSheet(index++, sheet.name())
                        .head(sheet.head())
                        .build();
                writer.write(sheet.rows(), writeSheet);
            }
            if (!appendReference) {
                return;
            }
            WriteSheet referenceSheet = EasyExcel.writerSheet(index, REFERENCE_SHEET_NAME)
                    .head(ImportReferenceRow.class)
                    .build();
            writer.write(references == null ? List.of() : references, referenceSheet);
        }
    }

    /** 单 Sheet 模板 + 编码参照页。 */
    public static void writeSingleSheet(HttpServletResponse response,
                                        String fileName,
                                        String sheetName,
                                        Class<?> head,
                                        List<?> rows,
                                        List<ImportReferenceRow> references) throws IOException {
        writeWorkbook(response, fileName, List.of(new TemplateSheet(sheetName, head, rows)), references);
    }
}
