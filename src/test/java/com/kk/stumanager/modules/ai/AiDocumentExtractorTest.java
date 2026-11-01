package com.kk.stumanager.modules.ai;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.ai.support.AiDocumentExtractor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 多格式文本抽取：纯文本 / docx / pdf 三条主路径 + 不支持类型的明确报错。
 * （Excel 走 EasyExcel，项目其余模块已在用，这里不重复造样例文件。）
 */
@DisplayName("知识库文档抽取")
class AiDocumentExtractorTest {

    private final AiDocumentExtractor extractor = new AiDocumentExtractor();

    @Test
    @DisplayName("docx：从 word/document.xml 抽文字，段落转成换行")
    void extractDocx() throws Exception {
        String documentXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<w:body><w:p><w:r><w:t>学生请假管理办法</w:t></w:r></w:p>"
                + "<w:p><w:r><w:t>第二条：请假需提前申请</w:t></w:r></w:p></w:body></w:document>";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write(documentXml.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }

        String text = extractor.extract("docx", out.toByteArray());
        assertThat(text).contains("学生请假管理办法").contains("第二条：请假需提前申请");
        assertThat(text).contains("\n");
    }

    @Test
    @DisplayName("pdf：抽取文字层内容")
    void extractPdf() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.showText("Leave Policy");
                content.endText();
            }
            document.save(out);
        }

        String text = extractor.extract("pdf", out.toByteArray());
        assertThat(text).contains("Leave Policy");
    }

    @Test
    @DisplayName("纯文本：UTF-8 正常读取；二进制内容被拒绝")
    void extractPlain() {
        String text = extractor.extract("txt", "病假申请流程".getBytes(StandardCharsets.UTF_8));
        assertThat(text).isEqualTo("病假申请流程");

        byte[] binary = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        assertThatThrownBy(() -> extractor.extract("txt", binary))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不是可读文本");
    }

    @Test
    @DisplayName(".doc 已支持；损坏或加密的 doc 给出可读提示；未知类型明确拒绝")
    void docAndUnsupported() {
        assertThatThrownBy(() -> extractor.extract("doc", new byte[] {1}))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("解析失败");
        assertThatThrownBy(() -> extractor.extract("zip", new byte[] {1}))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不支持的文件类型");
    }
}
