package com.kk.stumanager.modules.employment.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.employment.dto.EmploymentConfirmCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentFillCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentImportResult;
import com.kk.stumanager.modules.employment.dto.EmploymentImportRow;
import com.kk.stumanager.modules.employment.dto.EmploymentRecordQuery;
import com.kk.stumanager.modules.employment.dto.EmploymentUpdateCreate;
import com.kk.stumanager.modules.employment.entity.EmploymentInfo;
import com.kk.stumanager.modules.employment.mapper.EmploymentInfoMapper;
import com.kk.stumanager.modules.employment.vo.EmploymentClassOverviewVO;
import com.kk.stumanager.modules.employment.vo.EmploymentDetailExport;
import com.kk.stumanager.modules.employment.vo.EmploymentOverviewVO;
import com.kk.stumanager.modules.employment.vo.EmploymentRecordVO;
import com.kk.stumanager.modules.employment.vo.EmploymentStatsVO;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysRole;
import com.kk.stumanager.modules.system.service.SysRoleService;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 就业协议台账服务测试（第 40 课立项 · 第 83 课改为纸质协议口径）。
 *
 * 覆盖：
 *  1. 学生填报（一人一年多条、阶段推导、日期校验、非就业类型不落阶段字段）；
 *  2. 列表/我的/数据范围；
 *  3. 辅导员确认/驳回状态机与作废保护；
 *  4. 统计（每生最新一条去重）与班级总览 KPI（网签完成百分比/个体工商户）；
 *  5. 导入（多格式日期、学号校验、upsert、表头识别、汇总页跳过）与导出明细；
 *  6. 导入后编辑（修改单位性质后 KPI 立即变化）。
 *
 * 用独立年份 2099 隔离种子数据，避免历史 fixture 干扰计数。
 */
@SpringBootTest
@Transactional
@DisplayName("就业协议台账服务测试")
class EmploymentServiceTest {

    /** 与种子数据隔离的毕业年份 */
    private static final String YEAR = "2099";
    private static final String STUDENT_NAME = "就业测试学生";

    @Autowired private EmploymentService employmentService;
    @Autowired private EmploymentInfoMapper employmentInfoMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private SysUserService sysUserService;
    @Autowired private SysRoleService sysRoleService;
    @Autowired private JdbcTemplate jdbcTemplate;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        loginDean();
    }

    @AfterEach
    void logoutAndClearContext() {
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

    // ===== 账号/学生/入参工厂 =====

    private record StudentRef(Long id, String no) {
    }

    private String uniqueNo() {
        return "EM" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    private void loginDean() {
        StpUtil.login(sysUserService.findByUsername("dean").getId());
    }

    private void loginAdmin() {
        StpUtil.login(sysUserService.findByUsername("admin").getId());
    }

    private Long roleId(String code) {
        return sysRoleService.findAll().stream()
                .filter(r -> code.equals(r.getRoleCode()))
                .map(SysRole::getId).findFirst().orElseThrow();
    }

    private Long createAccount(String roleCode, Integer userType, Long collegeId) {
        loginDean();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername("emc" + uniqueNo());
        reg.setPassword("123456");
        reg.setRealName("就业测试教师");
        Long uid = sysUserService.register(reg);
        SysUserUpdate upd = new SysUserUpdate();
        upd.setUserType(userType);
        if (collegeId != null) upd.setCollegeId(collegeId);
        sysUserService.update(uid, upd);
        if (roleCode != null) sysUserService.assignRoles(uid, List.of(roleId(roleCode)));
        return uid;
    }

    private void assignCounselorClass(Long counselorId, Long classId) {
        jdbcTemplate.update("UPDATE edu_class SET counselor_id = ? WHERE id = ?", counselorId, classId);
    }

    private StudentRef createStudent(Long classId) {
        loginDean();
        String no = uniqueNo();
        StuStudentCreate sc = new StuStudentCreate();
        sc.setStudentNo(no);
        sc.setName(STUDENT_NAME);
        sc.setGender(1);
        sc.setClassId(classId);
        sc.setEnrollYear("2025");
        return new StudentRef(stuStudentService.create(sc), no);
    }

    private Long loginCounselorWithClass() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        StpUtil.login(counselorId);
        return counselorId;
    }

    private Long studentFill(StudentRef student, EmploymentFillCreate dto) {
        Long stuUserId = stuStudentService.findByIdAny(student.id()).getUserId();
        StpUtil.login(stuUserId);
        return employmentService.fill(dto);
    }

    private EmploymentFillCreate fillDto(String year, int type) {
        EmploymentFillCreate d = new EmploymentFillCreate();
        d.setGraduateYear(year);
        d.setAgreementType(type);
        return d;
    }

    private EmploymentFillCreate employedDto(String year, String company, Integer nature,
                                             LocalDate applyDate, LocalDate stampDate) {
        EmploymentFillCreate d = fillDto(year, 3);
        d.setCompanyName(company);
        d.setPosition("测试岗位");
        d.setSalary(new BigDecimal("10000"));
        d.setEmployerNature(nature);
        d.setApplyDate(applyDate);
        d.setStampDate(stampDate);
        return d;
    }

    private EmploymentUpdateCreate updateDto(String year, int type) {
        EmploymentUpdateCreate d = new EmploymentUpdateCreate();
        d.setGraduateYear(year);
        d.setAgreementType(type);
        return d;
    }

    private EmploymentConfirmCreate confirmDto(boolean approved) {
        EmploymentConfirmCreate d = new EmploymentConfirmCreate();
        d.setApproved(approved);
        if (!approved) d.setRejectReason("信息有误");
        return d;
    }

    private EmploymentRecordQuery pageQuery() {
        EmploymentRecordQuery q = new EmploymentRecordQuery();
        q.setPageNum(1);
        q.setPageSize(50);
        return q;
    }

    private EmploymentRecordQuery yearQuery(String year) {
        EmploymentRecordQuery q = pageQuery();
        q.setGraduateYear(year);
        return q;
    }

    // ===== 一、学生填报 =====

    @Test
    @DisplayName("填报-已就业有盖章日期：阶段=网签完成，三列冗余落库")
    void fill_shouldFillScopeAndDeriveCompletedStage() {
        StudentRef student = createStudent(1L);
        LocalDate applyDate = LocalDate.of(2025, 3, 1);
        LocalDate stampDate = LocalDate.of(2025, 4, 1);
        Long id = studentFill(student, employedDto(YEAR, "甲公司", 2, applyDate, stampDate));

        EmploymentInfo info = employmentInfoMapper.findById(id);
        assertThat(info).isNotNull();
        assertThat(info.getStudentId()).isEqualTo(student.id());
        assertThat(info.getClassId()).isEqualTo(1L);
        assertThat(info.getCollegeId()).isEqualTo(1L);
        assertThat(info.getAgreementType()).isEqualTo(3);
        assertThat(info.getStage()).isEqualTo(2);
        assertThat(info.getEmployerNature()).isEqualTo(2);
        assertThat(info.getApplyDate()).isEqualTo(applyDate);
        assertThat(info.getStampDate()).isEqualTo(stampDate);
        assertThat(info.getStatus()).isEqualTo(0);
        assertThat(info.getInvalid()).isEqualTo(0);
    }

    @Test
    @DisplayName("填报-已就业只有申请日期：阶段=已申请纸质")
    void fill_shouldDeriveAppliedStage() {
        StudentRef student = createStudent(1L);
        Long id = studentFill(student, employedDto(YEAR, "乙公司", 2, LocalDate.of(2025, 3, 1), null));

        EmploymentInfo info = employmentInfoMapper.findById(id);
        assertThat(info.getStage()).isEqualTo(1);
        assertThat(info.getStampDate()).isNull();
    }

    @Test
    @DisplayName("填报-一人一年可多条协议")
    void fill_shouldAllowMultipleAgreementsInSameYear() {
        StudentRef student = createStudent(1L);
        Long first = studentFill(student, employedDto(YEAR, "甲公司", 2, LocalDate.of(2025, 1, 1), null));
        Long second = studentFill(student, employedDto(YEAR, "乙公司", 3, LocalDate.of(2025, 6, 1), null));

        assertThat(second).isNotEqualTo(first);
        assertThat(employmentInfoMapper.findById(first).getCompanyName()).isEqualTo("甲公司");
        assertThat(employmentInfoMapper.findById(second).getCompanyName()).isEqualTo("乙公司");
    }

    @Test
    @DisplayName("填报-已就业缺两个日期 400")
    void fill_shouldRejectEmployedWithoutDates() {
        StudentRef student = createStudent(1L);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> studentFill(student, employedDto(YEAR, "甲公司", 2, null, null)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("填报-盖章日期早于申请日期 400")
    void fill_shouldRejectStampBeforeApply() {
        StudentRef student = createStudent(1L);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> studentFill(student,
                        employedDto(YEAR, "甲公司", 2, LocalDate.of(2025, 5, 1), LocalDate.of(2025, 4, 1))));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("填报-非就业类型忽略阶段/单位性质字段")
    void fill_shouldIgnoreStageFieldsForNonEmployed() {
        StudentRef student = createStudent(1L);
        EmploymentFillCreate d = fillDto(YEAR, 1);
        d.setSchoolName("某某大学");
        d.setApplyDate(LocalDate.of(2025, 3, 1));
        d.setStampDate(LocalDate.of(2025, 4, 1));
        d.setEmployerNature(1);

        EmploymentInfo info = employmentInfoMapper.findById(studentFill(student, d));
        assertThat(info.getAgreementType()).isEqualTo(1);
        assertThat(info.getSchoolName()).isEqualTo("某某大学");
        assertThat(info.getStage()).isNull();
        assertThat(info.getApplyDate()).isNull();
        assertThat(info.getStampDate()).isNull();
        assertThat(info.getEmployerNature()).isNull();
    }

    @Test
    @DisplayName("填报-无学生档案 400")
    void fill_shouldRejectWithoutStudentRecord() {
        Long teacherId = createAccount("counselor", 1, 1L);
        StpUtil.login(teacherId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.fill(fillDto(YEAR, 1)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    // ===== 二、列表与数据范围 =====

    @Test
    @DisplayName("列表-辅导员本班可见")
    void page_shouldShowCounselorOwnClass() {
        StudentRef student = createStudent(1L);
        Long id = studentFill(student, fillDto(YEAR, 1));

        loginCounselorWithClass();
        PageResult<EmploymentRecordVO> page = employmentService.page(yearQuery(YEAR));
        assertThat(page.getRecords()).anyMatch(r -> r.getId().equals(id));
        assertThat(page.getRecords()).allSatisfy(r -> {
            assertThat(r.getAgreementTypeText()).isNotBlank();
            assertThat(r.getStageText()).isNotBlank();
            assertThat(r.getStatusText()).isNotBlank();
        });
    }

    @Test
    @DisplayName("列表-未带班辅导员 0 条")
    void page_shouldGiveEmptyToCounselorWithoutClass() {
        StudentRef student = createStudent(1L);
        studentFill(student, fillDto(YEAR, 1));

        Long counselorId = createAccount("counselor", 1, 1L);
        StpUtil.login(counselorId);
        PageResult<EmploymentRecordVO> page = employmentService.page(yearQuery(YEAR));
        assertThat(page.getTotal()).isZero();
    }

    @Test
    @DisplayName("列表-学生无权限 403")
    void page_shouldRejectStudent() {
        StudentRef student = createStudent(1L);
        Long stuUserId = stuStudentService.findByIdAny(student.id()).getUserId();
        StpUtil.login(stuUserId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.page(yearQuery(YEAR)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    @Test
    @DisplayName("我的-仅返回本人记录")
    void myPage_shouldReturnOnlyOwnRecords() {
        StudentRef first = createStudent(1L);
        Long id = studentFill(first, fillDto(YEAR, 1));

        StudentRef second = createStudent(1L);
        studentFill(second, fillDto(YEAR, 2));

        Long stuUserId = stuStudentService.findByIdAny(first.id()).getUserId();
        StpUtil.login(stuUserId);
        PageResult<EmploymentRecordVO> page = employmentService.myPage(yearQuery(YEAR));
        assertThat(page.getRecords()).extracting(EmploymentRecordVO::getId).containsExactly(id);
    }

    // ===== 三、确认/驳回/作废 =====

    @Test
    @DisplayName("确认-成功 0→1")
    void confirm_shouldTransitToConfirmed() {
        StudentRef student = createStudent(1L);
        Long id = studentFill(student, fillDto(YEAR, 1));

        Long counselorId = loginCounselorWithClass();
        employmentService.confirm(id, confirmDto(true));

        EmploymentInfo info = employmentInfoMapper.findById(id);
        assertThat(info.getStatus()).isEqualTo(1);
        assertThat(info.getConfirmBy()).isEqualTo(counselorId);
    }

    @Test
    @DisplayName("驳回-成功 0→2，记录原因")
    void confirm_shouldTransitToRejected() {
        StudentRef student = createStudent(1L);
        Long id = studentFill(student, fillDto(YEAR, 1));

        loginCounselorWithClass();
        employmentService.confirm(id, confirmDto(false));

        EmploymentInfo info = employmentInfoMapper.findById(id);
        assertThat(info.getStatus()).isEqualTo(2);
        assertThat(info.getRejectReason()).isEqualTo("信息有误");
    }

    @Test
    @DisplayName("驳回-不填原因 400")
    void confirm_shouldRejectBlankReason() {
        StudentRef student = createStudent(1L);
        Long id = studentFill(student, fillDto(YEAR, 1));

        loginCounselorWithClass();
        EmploymentConfirmCreate dto = confirmDto(false);
        dto.setRejectReason(null);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.confirm(id, dto));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("确认-已确认记录不可再操作 400")
    void confirm_shouldRejectConfirmedRecord() {
        StudentRef student = createStudent(1L);
        Long id = studentFill(student, fillDto(YEAR, 1));
        loginCounselorWithClass();
        employmentService.confirm(id, confirmDto(true));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.confirm(id, confirmDto(true)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("确认-作废协议不可确认 400")
    void confirm_shouldRejectInvalidRecord() {
        StudentRef student = createStudent(1L);
        Long id = studentFill(student, fillDto(YEAR, 1));
        loginCounselorWithClass();
        employmentService.setInvalid(id, 1);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.confirm(id, confirmDto(true)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("确认-辅导员越权他班 404")
    void confirm_shouldRejectCounselorOutOfScope() {
        StudentRef student = createStudent(1L);
        Long id = studentFill(student, fillDto(YEAR, 1));

        Long counselorId = createAccount("counselor", 1, 1L);
        StpUtil.login(counselorId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.confirm(id, confirmDto(true)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(404);
    }

    // ===== 四、维护（编辑/作废） =====

    @Test
    @DisplayName("编辑-修改单位性质后已确认状态保留")
    void update_shouldEditNatureAndKeepConfirmState() {
        StudentRef student = createStudent(1L);
        LocalDate applyDate = LocalDate.of(2025, 3, 1);
        LocalDate stampDate = LocalDate.of(2025, 4, 1);
        Long id = studentFill(student, employedDto(YEAR, "甲公司", 2, applyDate, stampDate));

        Long counselorId = loginCounselorWithClass();
        employmentService.confirm(id, confirmDto(true));

        EmploymentUpdateCreate dto = updateDto(YEAR, 3);
        dto.setCompanyName("甲公司");
        dto.setEmployerNature(1);
        dto.setApplyDate(applyDate);
        dto.setStampDate(stampDate);
        dto.setTeacherName("王老师");
        employmentService.update(id, dto);

        EmploymentInfo info = employmentInfoMapper.findById(id);
        assertThat(info.getEmployerNature()).isEqualTo(1);
        assertThat(info.getTeacherName()).isEqualTo("王老师");
        assertThat(info.getStatus()).isEqualTo(1);
        assertThat(info.getConfirmBy()).isEqualTo(counselorId);
    }

    @Test
    @DisplayName("编辑-改为非就业类型时清空阶段/日期/单位性质")
    void update_shouldClearStageForNonEmployed() {
        StudentRef student = createStudent(1L);
        Long id = studentFill(student,
                employedDto(YEAR, "甲公司", 1, LocalDate.of(2025, 3, 1), LocalDate.of(2025, 4, 1)));
        loginCounselorWithClass();

        EmploymentUpdateCreate dto = updateDto(YEAR, 1);
        dto.setSchoolName("某某大学");
        dto.setApplyDate(LocalDate.of(2025, 3, 1));
        dto.setStampDate(LocalDate.of(2025, 4, 1));
        dto.setEmployerNature(1);
        employmentService.update(id, dto);

        EmploymentInfo info = employmentInfoMapper.findById(id);
        assertThat(info.getAgreementType()).isEqualTo(1);
        assertThat(info.getStage()).isNull();
        assertThat(info.getApplyDate()).isNull();
        assertThat(info.getStampDate()).isNull();
        assertThat(info.getEmployerNature()).isNull();
    }

    @Test
    @DisplayName("编辑-网签完成缺盖章日期 400")
    void update_shouldRejectCompletedWithoutStampDate() {
        StudentRef student = createStudent(1L);
        Long id = studentFill(student, employedDto(YEAR, "甲公司", 2, LocalDate.of(2025, 3, 1), null));
        loginCounselorWithClass();

        EmploymentUpdateCreate dto = updateDto(YEAR, 3);
        dto.setStage(2);
        dto.setApplyDate(LocalDate.of(2025, 3, 1));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.update(id, dto));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("编辑-已作废协议不可编辑 400")
    void update_shouldRejectInvalidRecord() {
        StudentRef student = createStudent(1L);
        Long id = studentFill(student, fillDto(YEAR, 1));
        loginCounselorWithClass();
        employmentService.setInvalid(id, 1);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.update(id, updateDto(YEAR, 2)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("作废-非法标记 400")
    void setInvalid_shouldRejectIllegalFlag() {
        StudentRef student = createStudent(1L);
        Long id = studentFill(student, fillDto(YEAR, 1));
        loginCounselorWithClass();

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.setInvalid(id, 3));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    // ===== 五、统计（每生最新一条去重） =====

    @Test
    @DisplayName("统计-固定 5 类；同一学生只算最新一条未作废记录")
    void stats_shouldDedupeLatestRecordPerStudent() {
        StudentRef first = createStudent(1L);
        Long employedId = studentFill(first,
                employedDto(YEAR, "旧单位", 2, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 2, 1)));
        Long studyId = studentFill(first, fillDto(YEAR, 1));

        StudentRef second = createStudent(1L);
        Long enlistId = studentFill(second, fillDto(YEAR, 2));

        loginCounselorWithClass();
        employmentService.confirm(employedId, confirmDto(true));
        employmentService.confirm(studyId, confirmDto(true));
        employmentService.confirm(enlistId, confirmDto(true));

        List<EmploymentStatsVO> stats = employmentService.stats(YEAR);
        assertThat(stats).hasSize(5);
        Map<Integer, Long> counts = new LinkedHashMap<>();
        stats.forEach(s -> counts.put(s.getAgreementType(), s.getCount()));

        // 第一个学生最新记录（升学，create_time 晚于 2025-01-01）胜出，已就业不计
        assertThat(counts).containsEntry(1, 1L).containsEntry(2, 1L)
                .containsEntry(3, 0L).containsEntry(4, 0L).containsEntry(5, 0L);
        assertThat(stats).allSatisfy(s -> assertThat(s.getAgreementTypeText()).isNotBlank());
        assertThat(stats.stream().mapToDouble(EmploymentStatsVO::getRatio).sum()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("统计-学生无权限 403")
    void stats_shouldRejectStudent() {
        StudentRef student = createStudent(1L);
        Long stuUserId = stuStudentService.findByIdAny(student.id()).getUserId();
        StpUtil.login(stuUserId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.stats(YEAR));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    // ===== 六、班级总览 KPI =====

    @Test
    @DisplayName("总览-申请/网签/个体工商户计数与完成率；作废后自动回落")
    void overview_shouldAggregateClassKpi() {
        LocalDate applyDate = LocalDate.of(2025, 3, 1);
        LocalDate stampDate = LocalDate.of(2025, 4, 1);

        StudentRef completedIndividual = createStudent(1L);
        Long first = studentFill(completedIndividual,
                employedDto(YEAR, "个体户", 1, applyDate, stampDate));

        StudentRef appliedOnly = createStudent(1L);
        Long second = studentFill(appliedOnly,
                employedDto(YEAR, "乙公司", 2, applyDate, null));

        StudentRef completedEnterprise = createStudent(1L);
        Long third = studentFill(completedEnterprise,
                employedDto(YEAR, "丙公司", 2, applyDate, stampDate));

        loginCounselorWithClass();
        employmentService.confirm(first, confirmDto(true));
        employmentService.confirm(second, confirmDto(true));
        employmentService.confirm(third, confirmDto(true));

        EmploymentOverviewVO overview = employmentService.overview(yearQuery(YEAR));
        EmploymentClassOverviewVO row = rowOf(overview, 1L);
        long students = row.getStudentCount();
        assertThat(students).isGreaterThanOrEqualTo(3);
        assertThat(row.getAppliedCount()).isEqualTo(3);
        assertThat(row.getCompletedCount()).isEqualTo(2);
        assertThat(row.getIndividualCount()).isEqualTo(1);
        assertThat(row.getCompleteRate()).isEqualTo(rate(2, students));

        EmploymentClassOverviewVO total = overview.getTotal();
        assertThat(total.getClassName()).isEqualTo("总数");
        assertThat(total.getAppliedCount()).isEqualTo(3);
        assertThat(total.getCompletedCount()).isEqualTo(2);
        assertThat(total.getIndividualCount()).isEqualTo(1);
        assertThat(total.getCompleteRate()).isEqualTo(rate(2, students));

        employmentService.setInvalid(first, 1);
        EmploymentClassOverviewVO after = rowOf(employmentService.overview(yearQuery(YEAR)), 1L);
        assertThat(after.getAppliedCount()).isEqualTo(2);
        assertThat(after.getCompletedCount()).isEqualTo(1);
        assertThat(after.getIndividualCount()).isZero();
    }

    private EmploymentClassOverviewVO rowOf(EmploymentOverviewVO overview, Long classId) {
        return overview.getRecords().stream()
                .filter(r -> classId.equals(r.getClassId()))
                .findFirst().orElseThrow();
    }

    private double rate(long completed, long students) {
        return students <= 0 ? 0.0 : Math.round(completed * 10000.0 / students) / 10000.0;
    }

    // ===== 七、导入 =====

    @Test
    @DisplayName("导入-多格式日期/Excel 序列数解析与 upsert")
    void importRow_shouldParseDatesAndUpsert() {
        StudentRef student = createStudent(1L);
        loginAdmin();

        EmploymentImportRow row = importRow(student.no(), STUDENT_NAME);
        assertThat(employmentService.importRow(row, YEAR, null)).isTrue();

        EmploymentInfo imported = employmentInfoMapper.findDuplicate(
                student.id(), YEAR, 3, "个体户", LocalDate.of(2024, 8, 1));
        assertThat(imported).isNotNull();
        assertThat(imported.getStatus()).isEqualTo(1);
        assertThat(imported.getStage()).isEqualTo(2);
        assertThat(imported.getEmployerNature()).isEqualTo(1);
        assertThat(imported.getStampDate()).isEqualTo(LocalDate.of(2024, 9, 1));
        assertThat(imported.getTeacherName()).isEqualTo("王老师");

        assertThat(employmentService.importRow(row, YEAR, null)).isFalse();
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM employment_info WHERE student_id = ? AND graduate_year = ? AND deleted = 0",
                Integer.class, student.id(), YEAR);
        assertThat(count).isEqualTo(1);
    }

    @Test
    @DisplayName("导入-单位性质为导出占位符「—」视为空")
    void importRow_shouldTreatDashNatureAsNull() {
        StudentRef student = createStudent(1L);
        loginAdmin();
        EmploymentImportRow row = importRow(student.no(), STUDENT_NAME);
        row.setEmployerNatureText("—");

        assertThat(employmentService.importRow(row, YEAR, null)).isTrue();
        EmploymentInfo info = employmentInfoMapper.findDuplicate(
                student.id(), YEAR, 3, "个体户", LocalDate.of(2024, 8, 1));
        assertThat(info.getEmployerNature()).isNull();
    }

    @Test
    @DisplayName("导入-学号不存在/姓名不匹配/未知类型/未知单位性质 400")
    void importRow_shouldValidateStudentAndDictionary() {
        StudentRef student = createStudent(1L);
        loginAdmin();

        EmploymentImportRow unknown = importRow("X" + uniqueNo(), "查无此人");
        assertThat(assertThrows(BusinessException.class,
                () -> employmentService.importRow(unknown, YEAR, null))
                .getErrorCode().getCode()).isEqualTo(400);

        EmploymentImportRow mismatch = importRow(student.no(), "张三丰");
        assertThat(assertThrows(BusinessException.class,
                () -> employmentService.importRow(mismatch, YEAR, null))
                .getErrorCode().getCode()).isEqualTo(400);

        EmploymentImportRow badType = importRow(student.no(), STUDENT_NAME);
        badType.setAgreementTypeText("出国");
        assertThat(assertThrows(BusinessException.class,
                () -> employmentService.importRow(badType, YEAR, null))
                .getErrorCode().getCode()).isEqualTo(400);

        EmploymentImportRow badNature = importRow(student.no(), STUDENT_NAME);
        badNature.setEmployerNatureText("外星企业");
        assertThat(assertThrows(BusinessException.class,
                () -> employmentService.importRow(badNature, YEAR, null))
                .getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("导入-辅导员越权班级 400")
    void importRow_shouldRejectOutOfScopeClass() {
        StudentRef student = createStudent(1L);
        loginCounselorWithClass();

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.importRow(importRow(student.no(), STUDENT_NAME), YEAR, List.of(-1L)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("导入-工作簿识别表头、跳过模板空行与文件内重复，逐行返回错误")
    void importExcel_shouldImportAndCollectRowErrors() {
        StudentRef good = createStudent(1L);
        StudentRef other = createStudent(1L);
        loginAdmin();

        List<List<Object>> rows = new ArrayList<>();
        rows.add(importCells(good.no(), STUDENT_NAME, "个体户", "个体工商户", "已就业",
                "2024-08-01", "45536", "王老师", "首份协议"));
        rows.add(importCells(good.no(), STUDENT_NAME, "个体户", "个体工商户", "已就业",
                "2024-08-01", "45536", "王老师", "首份协议"));
        rows.add(importCells("X" + uniqueNo(), "查无此人", "某公司", "企业", "已就业",
                "2024-08-01", "", "", ""));
        rows.add(importCells(other.no(), "张三丰", "某公司", "企业", "已就业",
                "2024-08-01", "", "", ""));
        rows.add(importCells(good.no(), "", "", "", "", "", "", "", ""));

        EmploymentImportResult result = employmentService.importExcel(
                new ByteArrayInputStream(importWorkbook(rows)), YEAR);

        assertThat(result.getTotal()).isEqualTo(5);
        assertThat(result.getInserted()).isEqualTo(1);
        assertThat(result.getUpdated()).isZero();
        assertThat(result.getSkipped()).isEqualTo(2);
        assertThat(result.getFail()).isEqualTo(2);
        assertThat(result.getErrors()).hasSize(2);

        EmploymentImportResult again = employmentService.importExcel(
                new ByteArrayInputStream(importWorkbook(List.of(importCells(good.no(), STUDENT_NAME,
                        "个体户", "个体工商户", "已就业", "2024-08-01", "45536", "王老师", "首份协议")))),
                YEAR);
        assertThat(again.getInserted()).isZero();
        assertThat(again.getUpdated()).isEqualTo(1);
    }

    @Test
    @DisplayName("导入-真实模板没有单位性质/去向类型列，默认已就业")
    void importExcel_shouldHandleRealTemplateWithoutOptionalColumns() {
        StudentRef student = createStudent(1L);
        loginAdmin();
        List<List<String>> heads = List.of(
                List.of("序号"), List.of("班级"), List.of("学号"), List.of("姓名"), List.of("工作单位"),
                List.of("申请日期"), List.of("盖章上传日期"), List.of("备注"), List.of("校内指导老师"));
        List<List<Object>> rows = List.of(Arrays.asList(
                1, "23软件工程技术（本科）5班", student.no(), STUDENT_NAME,
                "某公司", "2025/3/2", "", "真实模板", "王老师"));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out).head(heads).sheet("23软件工程技术（本科）5班").doWrite(rows);

        EmploymentImportResult result = employmentService.importExcel(
                new ByteArrayInputStream(out.toByteArray()), YEAR);
        assertThat(result.getInserted()).isEqualTo(1);
        assertThat(result.getFail()).isZero();

        EmploymentInfo info = employmentInfoMapper.findDuplicate(
                student.id(), YEAR, 3, "某公司", LocalDate.of(2025, 3, 2));
        assertThat(info).isNotNull();
        assertThat(info.getStage()).isEqualTo(1);
        assertThat(info.getEmployerNature()).isNull();
        assertThat(info.getTeacherName()).isEqualTo("王老师");
    }

    @Test
    @DisplayName("导入-只有汇总页 400")
    void importExcel_shouldRejectSummaryOnlyWorkbook() {
        loginAdmin();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out).head(importHeads()).sheet("就业总览")
                .doWrite(List.of(importCells("", "", "", "", "", "", "", "", "")));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.importExcel(new ByteArrayInputStream(out.toByteArray()), YEAR));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("导入-年份非法 400")
    void importExcel_shouldRejectBadYear() {
        loginAdmin();
        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.importExcel(new ByteArrayInputStream(new byte[0]), "20x9"));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("导入-学生无权限 403")
    void importExcel_shouldRejectStudent() {
        StudentRef student = createStudent(1L);
        Long stuUserId = stuStudentService.findByIdAny(student.id()).getUserId();
        StpUtil.login(stuUserId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.importExcel(new ByteArrayInputStream(new byte[0]), YEAR));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    private EmploymentImportRow importRow(String studentNo, String studentName) {
        EmploymentImportRow row = new EmploymentImportRow();
        row.setSheetName("计科2401");
        row.setRowNum(3);
        row.setStudentNo(studentNo);
        row.setStudentName(studentName);
        row.setCompanyName("个体户");
        row.setEmployerNatureText("个体工商户");
        row.setAgreementTypeText("已就业");
        row.setApplyDateText("2024-08-01");
        row.setStampDateText("45536");
        row.setTeacherName("王老师");
        row.setRemark("首份协议");
        return row;
    }

    private List<List<String>> importHeads() {
        return List.of(
                List.of("学号"), List.of("姓名"), List.of("工作单位"), List.of("单位性质"),
                List.of("去向类型"), List.of("申请日期"), List.of("盖章上传日期"),
                List.of("校内指导老师"), List.of("备注"));
    }

    private List<Object> importCells(String studentNo, String name, String company, String nature,
                                     String type, String applyDate, String stampDate,
                                     String teacher, String remark) {
        return Arrays.asList(studentNo, name, company, nature, type, applyDate, stampDate, teacher, remark);
    }

    private byte[] importWorkbook(List<List<Object>> rows) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out).head(importHeads()).sheet("计科2401").doWrite(rows);
        return out.toByteArray();
    }

    // ===== 八、导出明细 =====

    @Test
    @DisplayName("导出-班级明细含类型/性质/日期；升学用院校回填工作单位")
    void buildDetailExports_shouldFormatRows() {
        LocalDate applyDate = LocalDate.of(2025, 3, 1);
        LocalDate stampDate = LocalDate.of(2025, 4, 1);

        StudentRef employed = createStudent(1L);
        Long employedId = studentFill(employed, employedDto(YEAR, "甲公司", 1, applyDate, stampDate));

        StudentRef studying = createStudent(1L);
        EmploymentFillCreate studyDto = fillDto(YEAR, 1);
        studyDto.setSchoolName("某某大学");
        Long studyId = studentFill(studying, studyDto);

        loginCounselorWithClass();
        employmentService.confirm(employedId, confirmDto(true));
        employmentService.confirm(studyId, confirmDto(true));

        List<EmploymentDetailExport> rows = employmentService.buildDetailExports(yearQuery(YEAR));
        assertThat(rows).hasSize(2);
        assertThat(rows).extracting(EmploymentDetailExport::getSeq).containsExactly(1, 2);
        EmploymentDetailExport first = rows.get(0);
        assertThat(first.getStudentNo()).isEqualTo(employed.no());
        assertThat(first.getCompanyName()).isEqualTo("甲公司");
        assertThat(first.getEmployerNatureText()).isEqualTo("个体工商户");
        assertThat(first.getAgreementTypeText()).isEqualTo("已就业");
        assertThat(first.getApplyDate()).isEqualTo("2025-03-01");
        assertThat(first.getStampDate()).isEqualTo("2025-04-01");
        EmploymentDetailExport second = rows.get(1);
        assertThat(second.getCompanyName()).isEqualTo("某某大学");
        assertThat(second.getAgreementTypeText()).isEqualTo("升学");
        // 空值必须写空单元格，「—」无法回灌
        assertThat(second.getEmployerNatureText()).isNull();

        employmentService.setInvalid(employedId, 1);
        assertThat(employmentService.buildDetailExports(yearQuery(YEAR))).hasSize(1);
    }
}
