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
import com.kk.stumanager.modules.student.dto.StuStudentImport;
import com.kk.stumanager.modules.student.dto.StuStudentImportResult;
import com.kk.stumanager.modules.student.dto.StuStudentQuery;
import com.kk.stumanager.modules.student.vo.StuStudentExport;
import com.kk.stumanager.modules.system.service.SysUserService;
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
 * 学生 Excel 导入导出测试（第 10 课）。
 *
 * 测试思路：不依赖真实 Excel 文件——用 EasyExcel.write 在【内存里】生成一个 xlsx 字节数组，
 * 再交给 importExcel 读回来，形成「写→读」闭环，顺带验证了行模型的正反两个方向。
 */
@SpringBootTest
@Transactional
@DisplayName("学生 Excel 导入导出测试")
class StuStudentExcelTest {

    @Autowired
    private StuStudentService stuStudentService;
    @Autowired
    private SysUserService sysUserService;

    /** 学号唯一后缀（同一毫秒内多次调用也不会撞） */
    private static final AtomicInteger SEQ = new AtomicInteger();

    private String uniqueNo() {
        return "UT" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    // ===== Sa-Token 上下文初始化（与 StuStudentServiceTest 相同：无 Web 请求时手动 mock） =====

    @BeforeEach
    void initContextAndLoginDean() {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        // 院长（dean）：导入导出数据权限全放行（admin 只做系统管理，不参与业务）
        StpUtil.login(sysUserService.findByUsername("dean").getId());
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

    /** 快捷造一行好行（班级编码 SE2401 是种子班：计算机学院/软件工程；性别默认 "1"） */
    private StuStudentImport row(String studentNo, String name, String classCode) {
        StuStudentImport r = new StuStudentImport();
        r.setStudentNo(studentNo);
        r.setName(name);
        r.setGender("1");
        r.setClassCode(classCode);
        r.setEnrollYear("2025");
        return r;
    }

    /** 快捷造一行（可指定性别文本：男/女/0/1/2，第 10.5 课兼容测试用） */
    private StuStudentImport row(String studentNo, String name, String gender, String classCode) {
        StuStudentImport r = row(studentNo, name, classCode);
        r.setGender(gender);
        return r;
    }

    /** 内存生成 xlsx 字节数组（EasyExcel 写方向）——new ByteArrayInputStream(它) 就是"上传的文件流" */
    private byte[] buildExcel(List<StuStudentImport> rows) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out, StuStudentImport.class).sheet("学生导入").doWrite(rows);
        return out.toByteArray();
    }

    // ===== 测试用例 =====

    @Test
    @DisplayName("导入-好行建档、坏行记入错误明细且互不影响")
    void import_shouldSucceedGoodRowsAndCollectErrors() {
        String no1 = uniqueNo();
        List<StuStudentImport> rows = new ArrayList<>();
        rows.add(row(no1, "张三", "SE2401"));          // 好行：应建档成功
        rows.add(row("", "李四", "SE2401"));            // 坏行 1：学号空 → 手动校验拦下
        rows.add(row(uniqueNo(), "王五", "NOTEXIST"));  // 坏行 2：班级编码不存在 → 业务校验拦下

        StuStudentImportResult r = stuStudentService.importExcel(new ByteArrayInputStream(buildExcel(rows)));

        assertThat(r.getTotal()).isEqualTo(3);
        assertThat(r.getSuccess()).isEqualTo(1);
        assertThat(r.getFail()).isEqualTo(2);
        assertThat(r.getErrors()).hasSize(2);
        assertThat(r.getErrors().get(0).getReason()).contains("学号不能为空");
        assertThat(r.getErrors().get(1).getReason()).contains("班级不存在");
        // 好行的账号已建出来；坏行的账号绝不能残留（逐行事务回滚验证）
        assertThat(sysUserService.findByUsername(no1)).isNotNull();
        assertThat(sysUserService.findByUsername("NOTEXIST")).isNull();
    }

    @Test
    @DisplayName("导入-空文件拒绝（0 行守卫）")
    void import_shouldRejectEmptyFile() {
        // 只有表头、没有数据行的"空 Excel"——EasyExcel 不会抛异常，必须靠 0 行守卫拦截
        byte[] empty = buildExcel(List.of());
        com.kk.stumanager.common.exception.BusinessException ex =
                org.junit.jupiter.api.Assertions.assertThrows(
                        com.kk.stumanager.common.exception.BusinessException.class,
                        () -> stuStudentService.importExcel(new ByteArrayInputStream(empty)));
        assertThat(ex.getMessage()).contains("没有数据");
    }

    @Test
    @DisplayName("导入-性别中文兼容（第 10.5 课）")
    void import_shouldAcceptChineseGender() {
        String no1 = uniqueNo();
        List<StuStudentImport> rows = List.of(row(no1, "张三", "男", "SE2401"));
        StuStudentImportResult r = stuStudentService.importExcel(new ByteArrayInputStream(buildExcel(rows)));
        assertThat(r.getSuccess()).isEqualTo(1);
        // 翻译验证："男" → 编码 1 → 导出文案"男"
        List<StuStudentExport> list = stuStudentService.buildExportRows(new StuStudentQuery());
        assertThat(list).anyMatch(e -> e.getUserNo().equals(no1) && "男".equals(e.getGenderText()));
    }

    @Test
    @DisplayName("导入-文件内重复学号只处理第一行（第 10.5 课：幂等第一道闸）")
    void import_shouldDedupWithinFile() {
        String no1 = uniqueNo();
        List<StuStudentImport> rows = List.of(
                row(no1, "张三", "SE2401"),
                row(no1, "李四", "SE2401"));   // 同一学号第二次出现 → 文件内去重拦下
        StuStudentImportResult r = stuStudentService.importExcel(new ByteArrayInputStream(buildExcel(rows)));
        assertThat(r.getSuccess()).isEqualTo(1);
        assertThat(r.getFail()).isEqualTo(1);
        assertThat(r.getErrors().get(0).getReason()).contains("文件内学号重复");
    }

    @Test
    @DisplayName("校验-干跑不建档且错误入明细（第 10.5 课）")
    void check_shouldNotPersistAndCollectErrors() {
        String no1 = uniqueNo();
        List<StuStudentImport> rows = List.of(
                row(no1, "张三", "SE2401"),                 // 校验应通过
                row(uniqueNo(), "王五", "NOTEXIST"));        // 班级编码不存在 → 入错误明细
        StuStudentImportResult r = stuStudentService.checkImport(new ByteArrayInputStream(buildExcel(rows)));
        assertThat(r.getTotal()).isEqualTo(2);
        assertThat(r.getSuccess()).isEqualTo(1);
        assertThat(r.getFail()).isEqualTo(1);
        assertThat(r.getErrors().get(0).getReason()).contains("班级不存在");
        // dry-run 不落库：好行的账号也不能存在
        assertThat(sysUserService.findByUsername(no1)).isNull();
    }

    @Test
    @DisplayName("校验-已存在学号入错误明细（整改 #12：校验与导入同规则）")
    void check_shouldReportExistingStudentNo() {
        String no1 = uniqueNo();
        // 先正式导入一行，让学号在库里真实存在
        stuStudentService.importExcel(new ByteArrayInputStream(buildExcel(List.of(row(no1, "张三", "SE2401")))));
        // 再用同文件做 dry-run：必须报"已存在"，而不是"校验通过"
        StuStudentImportResult r = stuStudentService.checkImport(new ByteArrayInputStream(buildExcel(List.of(row(no1, "李四", "SE2401")))));
        assertThat(r.getFail()).isEqualTo(1);
        assertThat(r.getErrors().get(0).getReason()).contains("学号已存在");
    }

    @Test
    @DisplayName("导出-含刚导入的学生且字段翻译成文案")
    void export_shouldContainStudentWithTranslatedFields() {
        String no1 = uniqueNo();
        List<StuStudentImport> rows = List.of(row(no1, "张三", "SE2401"));
        stuStudentService.importExcel(new ByteArrayInputStream(buildExcel(rows)));

        List<StuStudentExport> list = stuStudentService.buildExportRows(new StuStudentQuery());
        assertThat(list).anyMatch(e -> e.getUserNo().equals(no1)
                && "男".equals(e.getGenderText())          // 编码 1 → 文案"男"
                && "在读".equals(e.getStatusText())        // 编码 0 → 文案"在读"
                && "2024级软件工程1班".equals(e.getClassName()));   // 种子班联查名称
    }
}
