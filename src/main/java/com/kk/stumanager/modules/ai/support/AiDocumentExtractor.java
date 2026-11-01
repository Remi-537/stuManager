package com.kk.stumanager.modules.ai.support;

import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.exception.BusinessException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 知识库文档文本抽取（不做图片理解、不做 OCR）。
 *
 * 支持：
 *  - 纯文本：txt / md / markdown / csv / json / log
 *  - 表格：xlsx / xls（EasyExcel 逐行读，拼成 "单元格 | 单元格" 的文本）
 *  - Word：docx（docx 本质是 zip，直接读 word/document.xml，避免额外引 POI）
 *          doc（Word 97-2003 二进制，用 POI HWPF 抽取）
 *  - PDF：pdf（PDFBox 抽取文字层；扫描件无文字层会解析为空并给出明确提示）
 */
@Component
public class AiDocumentExtractor {

    /** 纯文本扩展名 */
    public static final Set<String> PLAIN_EXT = Set.of("txt", "md", "markdown", "csv", "json", "log");

    /** Excel 扩展名 */
    public static final Set<String> EXCEL_EXT = Set.of("xlsx", "xls");

    /** Word 扩展名（docx 走 zip 解析，doc 走 POI HWPF） */
    public static final Set<String> WORD_EXT = Set.of("docx");

    /** 旧版二进制 Word */
    public static final Set<String> WORD_BINARY_EXT = Set.of("doc");

    /** PDF 扩展名 */
    public static final Set<String> PDF_EXT = Set.of("pdf");

    /**
     * 按扩展名抽取文本。
     *
     * @throws BusinessException 解析失败或未解析到文本（消息可直接展示给用户）
     */
    public String extract(String ext, byte[] bytes) {
        String type = ext == null ? "" : ext.toLowerCase();
        if (PLAIN_EXT.contains(type)) {
            return plainText(bytes);
        }
        if (EXCEL_EXT.contains(type)) {
            return excelText(bytes);
        }
        if (WORD_EXT.contains(type)) {
            return docxText(bytes);
        }
        if (WORD_BINARY_EXT.contains(type)) {
            return docText(bytes);
        }
        if (PDF_EXT.contains(type)) {
            return pdfText(bytes);
        }
        throw new BusinessException("不支持的文件类型：" + ext);
    }

    private String plainText(byte[] bytes) {
        String content = new String(bytes, StandardCharsets.UTF_8);
        if (looksBinary(content)) {
            throw new BusinessException("文件内容不是可读文本，请确认编码为 UTF-8");
        }
        return normalize(content);
    }

    /** Excel：逐行转文本；第一行通常就是表头，保留列间分隔便于检索 */
    @SuppressWarnings("unchecked")
    private String excelText(byte[] bytes) {
        try (InputStream in = new ByteArrayInputStream(bytes)) {
            List<Map<Integer, String>> rows = EasyExcel.read(in)
                    .headRowNumber(0)
                    .sheet()
                    .doReadSync();
            StringBuilder builder = new StringBuilder();
            for (Map<Integer, String> row : rows) {
                if (row == null || row.isEmpty()) {
                    continue;
                }
                StringBuilder line = new StringBuilder();
                for (Map.Entry<Integer, String> cell : row.entrySet()) {
                    String value = cell.getValue();
                    if (value == null || value.isBlank()) {
                        continue;
                    }
                    if (line.length() > 0) {
                        line.append(" | ");
                    }
                    line.append(value.trim());
                }
                if (line.length() > 0) {
                    builder.append(line).append('\n');
                }
            }
            String content = normalize(builder.toString());
            if (content.isBlank()) {
                throw new BusinessException("Excel 中没有可解析的文本内容");
            }
            return content;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("Excel 解析失败，请确认文件未加密且格式正确");
        }
    }

    /** docx：解压后读取 word/document.xml，按段落换行 */
    private String docxText(byte[] bytes) {
        byte[] documentXml = null;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if ("word/document.xml".equals(entry.getName())) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    zip.transferTo(out);
                    documentXml = out.toByteArray();
                    break;
                }
            }
        } catch (Exception e) {
            throw new BusinessException("Word 文件解析失败，请确认文件未损坏");
        }
        if (documentXml == null) {
            throw new BusinessException("不是有效的 .docx 文件（缺少 word/document.xml）");
        }
        // 先把段落/换行/制表符转成普通字符，再剥掉所有标签
        String xml = new String(documentXml, StandardCharsets.UTF_8)
                .replaceAll("<w:br[^>]*/>", "\n")
                .replaceAll("<w:tab[^>]*/>", "\t")
                .replaceAll("</w:p>", "\n");
        String text = xml.replaceAll("<[^>]+>", "");
        String content = normalize(unescapeXml(text));
        if (content.isBlank()) {
            throw new BusinessException("Word 中没有可解析的文字内容（可能只含图片或文本框）");
        }
        return content;
    }

    /**
     * doc（Word 97-2003 二进制）：POI HWPF 抽取正文。
     * 注意：加密文档会抛异常，这里统一转成可读提示。
     */
    private String docText(byte[] bytes) {
        try (HWPFDocument document = new HWPFDocument(new ByteArrayInputStream(bytes))) {
            String text = new WordExtractor(document).getText();
            String content = normalize(text);
            if (content.isBlank()) {
                throw new BusinessException("Word 中没有可解析的文字内容（可能只含图片或文本框）");
            }
            return content;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("Word(.doc) 解析失败，请确认文件未加密或另存为 .docx 后上传");
        }
    }

    /** PDF：只抽文字层；扫描件没有文字层，解析为空并提示 */
    private String pdfText(byte[] bytes) {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            String text = new PDFTextStripper().getText(document);
            String content = normalize(text);
            if (content.isBlank()) {
                throw new BusinessException("PDF 未解析到文字（可能是扫描件/图片型 PDF，暂不做图片识别）");
            }
            return content;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("PDF 解析失败，请确认文件未加密且格式正确");
        }
    }

    /** 统一空白：去掉多余空行与行尾空格 */
    private static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\r\n", "\n")
                .replace('\r', '\n')
                .replaceAll("[\\t\\x0B\\f]", " ")
                .replaceAll("\n{3,}", "\n\n")
                .trim();
    }

    private static String unescapeXml(String value) {
        return value.replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&apos;", "'")
                .replace("&#39;", "'")
                .replace("&amp;", "&");
    }

    /** 二进制噪声检测：UTF-8 解码后大量替换字符说明不是文本 */
    private static boolean looksBinary(String content) {
        if (content.isEmpty()) {
            return true;
        }
        int replacement = 0;
        for (int i = 0; i < content.length(); i++) {
            if (content.charAt(i) == '\uFFFD') {
                replacement++;
            }
        }
        return replacement > content.length() / 10;
    }
}
