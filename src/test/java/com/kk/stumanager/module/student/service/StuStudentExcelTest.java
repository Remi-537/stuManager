package com.kk.stumanager.module.student.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.module.student.dto.StuStudentImport;
import com.kk.stumanager.module.student.dto.StuStudentImportResult;
import com.kk.stumanager.module.student.dto.StuStudentQuery;
import com.kk.stumanager.module.student.vo.StuStudentExport;
import com.kk.stumanager.module.system.service.SysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 学生 Excel 导入导出测试（第 10 课）。
 *
 * 测试思路：不依赖真实 Excel 文件——用 EasyExcel.write 在【内存里】生成一个 xlsx 字节数组，
 * 再交给 importExcel 读回来，形成「写→读」闭环，顺带验证了行模型的正反两个方向。
 *
 * 你的任务：按 TODO-1~4 补全（完整答案：教程文档第 10 课第 10 步）。
 * 注意：TODO-3/4 的用例目前会【故意失败】（fail 占位）——填完才算过关。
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
    void initContextAndLoginAdmin() {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        StpUtil.login(1L);   // 管理员：导入导出数据权限全放行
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

    // ===== 工具方法（照教程第 10 步写） =====

    // TODO-1: 快捷造一行好行：private StuStudentImport row(String studentNo, String name, String classCode)
    //         —— new StuStudentImport() 后 set：studentNo/name/gender(1)/classCode/enrollYear("2025")，return 对象

    // TODO-2: 内存生成 xlsx：private byte[] buildExcel(List<StuStudentImport> rows)
    //         —— ByteArrayOutputStream out = new ByteArrayOutputStream();
    //            EasyExcel.write(out, StuStudentImport.class).sheet("学生导入").doWrite(rows);
    //            return out.toByteArray();
    //         知识点：把"字节数组"当文件用——new ByteArrayInputStream(buildExcel(rows)) 就是"上传的文件流"

    // ===== 测试用例 =====

    @Test
    @DisplayName("导入-好行建档、坏行记入错误明细且互不影响")
    void import_shouldSucceedGoodRowsAndCollectErrors() {
        // TODO-3: ① 造 3 行：好行(uniqueNo(),"张三","SE2401")、坏行1("","李四","SE2401")、坏行2(uniqueNo(),"王五","NOTEXIST")
        //         ② StuStudentImportResult r = stuStudentService.importExcel(new ByteArrayInputStream(buildExcel(rows)));
        //         ③ 断言：total=3、success=1、fail=2、errors 有 2 条；
        //            错误1原因含"学号不能为空"、错误2原因含"班级不存在"
        //         ④ 好行的账号建出来了：sysUserService.findByUsername(no1) 非 null
        //         ⑤ 坏行的账号绝不能残留：坏行2 的学号查无账号（逐行事务回滚验证）
        Assertions.fail("TODO-3 待填写：照教程文档第 10 课第 10 步抄写");
    }

    @Test
    @DisplayName("导出-含刚导入的学生且字段翻译成文案")
    void export_shouldContainStudentWithTranslatedFields() {
        // TODO-4: ① 导入一行好行（用 TODO-1/2 的工具方法）
        //         ② List<StuStudentExport> list = stuStudentService.buildExportRows(new StuStudentQuery());
        //         ③ 断言 list 中存在该学号，且 genderText="男"（编码1→文案）、statusText="在读"（编码0→文案）、
        //            className="2024级软件工程1班"（种子班联查）
        //         提示：assertThat(list).anyMatch(e -> e.getUserNo().equals(no1) && "男".equals(e.getGenderText()) ...);
        Assertions.fail("TODO-4 待填写：照教程文档第 10 课第 10 步抄写");
    }
}
