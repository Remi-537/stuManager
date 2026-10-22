package com.kk.stumanager.modules.student.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.modules.student.dto.EduClassImport;
import com.kk.stumanager.modules.student.dto.EduClassImportResult;
import com.kk.stumanager.modules.student.dto.EduClassQuery;
import com.kk.stumanager.modules.student.vo.EduClassExport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 班级 Excel 导入导出测试（第 10 课作业 4，照抄 StuStudentExcelTest）。
 */
@SpringBootTest
@Transactional
@DisplayName("班级 Excel 导入导出测试")
class EduClassExcelTest {

    @Autowired
    private EduClassService eduClassService;

    /** 班级编码唯一后缀 */
    private static final AtomicInteger SEQ = new AtomicInteger();

    private String uniqueCode() {
        return "UTC" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    // ===== Sa-Token 上下文初始化（照抄 StuStudentExcelTest 的同一段） =====

    @BeforeEach
    void initContextAndLoginAdmin() {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        StpUtil.login(1L);   // 管理员
    }

    @AfterEach
    void clearContext() {
        StpUtil.logout();
        SaHolder.getContext().clearContext();
    }

    private static class MockSaResponse implements SaResponse {
        @Override public Object getSource() { return null; }
        @Override public SaResponse setStatus(int sc) { return this; }
        @Override public SaResponse setHeader(String name, String value) { return this; }
        @Override public SaResponse addHeader(String name, String value) { return this; }
        @Override public Object redirect(String url) { return null; }
    }

    // ===== 工具方法 =====

    /** 快捷造一行好行（种子：学院编码 CS=计算机学院、专业编码 SE=软件工程 且 SE 属于 CS） */
    private EduClassImport row(String classCode, String className, String collegeCode, String majorCode) {
        EduClassImport r = new EduClassImport();
        r.setClassCode(classCode);
        r.setClassName(className);
        r.setGrade("2025");
        r.setCollegeCode(collegeCode);
        r.setMajorCode(majorCode);
        return r;
    }

    /** 内存生成 xlsx 字节数组（EasyExcel 写方向）——new ByteArrayInputStream(它) 就是"上传的文件流" */
    private byte[] buildExcel(List<EduClassImport> rows) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out, EduClassImport.class).sheet("班级导入").doWrite(rows);
        return out.toByteArray();
    }

    // ===== 测试用例 =====

    @Test
    @DisplayName("导入-好行建档、坏行记入错误明细且互不影响")
    void import_shouldSucceedGoodRowsAndCollectErrors() {
        String code = uniqueCode();
        List<EduClassImport> rows = new ArrayList<>();
        rows.add(row(code, "测试班1", "CS", "SE"));              // 好行
        rows.add(row("", "测试班2", "CS", "SE"));                 // 坏行 1：编码空
        rows.add(row(uniqueCode(), "测试班3", "CS", "NOTEXIST")); // 坏行 2：专业编码不存在

        EduClassImportResult r = eduClassService.importExcel(new ByteArrayInputStream(buildExcel(rows)));

        assertThat(r.getTotal()).isEqualTo(3);
        assertThat(r.getSuccess()).isEqualTo(1);
        assertThat(r.getFail()).isEqualTo(2);
        assertThat(r.getErrors().get(0).getReason()).contains("班级编码不能为空");
        assertThat(r.getErrors().get(1).getReason()).contains("专业不存在");
        // 好行已建档：按编码能查到
        EduClassQuery q = new EduClassQuery();
        q.setKeyword(code);
        assertThat(eduClassService.page(q).getTotal()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("导入-文件内重复班级编码只处理第一行")
    void import_shouldDedupWithinFile() {
        String code = uniqueCode();
        List<EduClassImport> rows = List.of(
                row(code, "测试班1", "CS", "SE"),
                row(code, "测试班2", "CS", "SE"));   // 同编码第二行 → 文件内去重拦下
        EduClassImportResult r = eduClassService.importExcel(new ByteArrayInputStream(buildExcel(rows)));
        assertThat(r.getSuccess()).isEqualTo(1);
        assertThat(r.getFail()).isEqualTo(1);
        assertThat(r.getErrors().get(0).getReason()).contains("文件内班级编码重复");
    }

    @Test
    @DisplayName("校验-干跑不建档且错误入明细")
    void check_shouldNotPersistAndCollectErrors() {
        String code = uniqueCode();
        List<EduClassImport> rows = List.of(
                row(code, "测试班1", "CS", "SE"),     // 好行（SE 属于 CS）
                row(uniqueCode(), "测试班2", "CS", "EN"));   // 坏行：EN 英语属于外国语学院 → 一致性拦截
        EduClassImportResult r = eduClassService.checkImport(new ByteArrayInputStream(buildExcel(rows)));
        assertThat(r.getSuccess()).isEqualTo(1);
        assertThat(r.getFail()).isEqualTo(1);
        assertThat(r.getErrors().get(0).getReason()).contains("不属于");
        // dry-run 不落库：好行的班级也查不到
        EduClassQuery q = new EduClassQuery();
        q.setKeyword(code);
        assertThat(eduClassService.page(q).getTotal()).isZero();
    }

    @Test
    @DisplayName("校验-已存在班级编码入错误明细（整改 #12：校验与导入同规则）")
    void check_shouldReportExistingClassCode() {
        String code = uniqueCode();
        // 先正式导入一行，让编码在库里真实存在
        eduClassService.importExcel(new ByteArrayInputStream(buildExcel(List.of(row(code, "测试班1", "CS", "SE")))));
        // 再用同文件做 dry-run：必须报"已存在"，而不是"校验通过"
        EduClassImportResult r = eduClassService.checkImport(new ByteArrayInputStream(buildExcel(List.of(row(code, "测试班2", "CS", "SE")))));
        assertThat(r.getFail()).isEqualTo(1);
        assertThat(r.getErrors().get(0).getReason()).contains(code, "测试班1", "占用", "id=");
    }

    @Test
    @DisplayName("导出-含刚导入的班级且状态翻译成文案")
    void export_shouldContainImportedClassWithTranslatedFields() {
        String code = uniqueCode();
        List<EduClassImport> rows = List.of(row(code, "测试班1", "CS", "SE"));
        eduClassService.importExcel(new ByteArrayInputStream(buildExcel(rows)));

        List<EduClassExport> list = eduClassService.buildExportRows(new EduClassQuery());
        assertThat(list).anyMatch(e -> e.getClassCode().equals(code)
                && "正常".equals(e.getStatusText())          // 编码 0 → 文案"正常"
                && "计算机学院".equals(e.getCollegeName())   // 联查学院名
                && "软件工程".equals(e.getMajorName()));     // 联查专业名
    }
}
