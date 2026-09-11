package com.kk.stumanager.modules.employment.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.employment.dto.EmploymentConfirmCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentFillCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentRecordQuery;
import com.kk.stumanager.modules.employment.entity.EmploymentInfo;
import com.kk.stumanager.modules.employment.mapper.EmploymentInfoMapper;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 就业升学服务测试（第 40 课）。
 *
 * 覆盖：填报/查重/驳回后重填、数据范围、确认/驳回状态机、统计。
 */
@SpringBootTest
@Transactional
@DisplayName("就业升学服务测试")
class EmploymentServiceTest {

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

    private String uniqueNo() {
        return "EM" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    private void loginDean() {
        StpUtil.login(sysUserService.findByUsername("dean").getId());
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

    private Long createStudent(Long classId) {
        loginDean();
        String no = uniqueNo();
        StuStudentCreate sc = new StuStudentCreate();
        sc.setStudentNo(no);
        sc.setName("就业测试学生");
        sc.setGender(1);
        sc.setClassId(classId);
        sc.setEnrollYear("2025");
        return stuStudentService.create(sc);
    }

    private EmploymentFillCreate fillDto(String year, int type) {
        EmploymentFillCreate d = new EmploymentFillCreate();
        d.setGraduateYear(year);
        d.setDestinationType(type);
        d.setCompanyName("测试公司");
        d.setPosition("测试岗位");
        d.setSalary(new BigDecimal("10000"));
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

    private Long loginCounselorWithClass() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        StpUtil.login(counselorId);
        return counselorId;
    }

    private Long studentFill(Long studentId, String year, int type) {
        Long stuUserId = stuStudentService.findByIdAny(studentId).getUserId();
        StpUtil.login(stuUserId);
        return employmentService.fill(fillDto(year, type));
    }

    // ===== 一、填报 =====

    @Test
    @DisplayName("填报-成功：三列冗余同源、状态为待确认")
    void fill_shouldFillScopeColumns() {
        Long studentId = createStudent(1L);
        Long id = studentFill(studentId, "2026", 1);

        EmploymentInfo info = employmentInfoMapper.findById(id);
        assertThat(info).isNotNull();
        assertThat(info.getStudentId()).isEqualTo(studentId);
        assertThat(info.getClassId()).isEqualTo(1L);
        assertThat(info.getCollegeId()).isEqualTo(1L);
        assertThat(info.getStatus()).isEqualTo(0);
    }

    @Test
    @DisplayName("填报-一人一年一条查重 400")
    void fill_shouldRejectDuplicateYear() {
        Long studentId = createStudent(1L);
        studentFill(studentId, "2026", 1);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> studentFill(studentId, "2026", 2));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("填报-驳回后可重新填报")
    void fill_shouldAllowAfterReject() {
        Long studentId = createStudent(1L);
        Long id1 = studentFill(studentId, "2026", 1);

        loginCounselorWithClass();
        employmentService.confirm(id1, confirmDto(false));

        Long id2 = studentFill(studentId, "2026", 2);
        assertThat(id2).isNotEqualTo(id1);
    }

    @Test
    @DisplayName("填报-无学生档案 400")
    void fill_shouldRejectWithoutStudentRecord() {
        Long teacherId = createAccount("counselor", 1, 1L);
        StpUtil.login(teacherId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.fill(fillDto("2026", 1)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    // ===== 二、列表与数据范围 =====

    @Test
    @DisplayName("列表-辅导员本班可见")
    void page_shouldShowCounselorOwnClass() {
        Long studentId = createStudent(1L);
        Long id = studentFill(studentId, "2026", 1);

        loginCounselorWithClass();
        PageResult<EmploymentRecordVO> page = employmentService.page(pageQuery());
        assertThat(page.getRecords()).anyMatch(r -> r.getId().equals(id));
    }

    @Test
    @DisplayName("列表-未带班辅导员 0 条")
    void page_shouldGiveEmptyToCounselorWithoutClass() {
        Long studentId = createStudent(1L);
        studentFill(studentId, "2026", 1);

        Long counselorId = createAccount("counselor", 1, 1L);
        StpUtil.login(counselorId);
        PageResult<EmploymentRecordVO> page = employmentService.page(pageQuery());
        assertThat(page.getTotal()).isEqualTo(0);
    }

    @Test
    @DisplayName("列表-学生无权限 403")
    void page_shouldRejectStudent() {
        Long studentId = createStudent(1L);
        Long stuUserId = stuStudentService.findByIdAny(studentId).getUserId();
        StpUtil.login(stuUserId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.page(pageQuery()));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    @Test
    @DisplayName("我的-仅返回本人记录")
    void myPage_shouldReturnOnlyOwnRecords() {
        Long studentId1 = createStudent(1L);
        Long id1 = studentFill(studentId1, "2026", 1);

        Long studentId2 = createStudent(1L);
        studentFill(studentId2, "2026", 2);

        Long stuUserId1 = stuStudentService.findByIdAny(studentId1).getUserId();
        StpUtil.login(stuUserId1);
        PageResult<EmploymentRecordVO> page = employmentService.myPage(pageQuery());
        assertThat(page.getRecords()).allMatch(r -> r.getStudentId().equals(studentId1));
    }

    // ===== 三、确认/驳回 =====

    @Test
    @DisplayName("确认-成功 0→1")
    void confirm_shouldTransitToConfirmed() {
        Long studentId = createStudent(1L);
        Long id = studentFill(studentId, "2026", 1);

        loginCounselorWithClass();
        employmentService.confirm(id, confirmDto(true));

        EmploymentInfo info = employmentInfoMapper.findById(id);
        assertThat(info.getStatus()).isEqualTo(1);
        assertThat(info.getConfirmBy()).isEqualTo(StpUtil.getLoginIdAsLong());
    }

    @Test
    @DisplayName("驳回-成功 0→2")
    void confirm_shouldTransitToRejected() {
        Long studentId = createStudent(1L);
        Long id = studentFill(studentId, "2026", 1);

        loginCounselorWithClass();
        employmentService.confirm(id, confirmDto(false));

        EmploymentInfo info = employmentInfoMapper.findById(id);
        assertThat(info.getStatus()).isEqualTo(2);
        assertThat(info.getRejectReason()).isNotBlank();
    }

    @Test
    @DisplayName("确认-已确认记录不可再操作 400")
    void confirm_shouldRejectConfirmedRecord() {
        Long studentId = createStudent(1L);
        Long id = studentFill(studentId, "2026", 1);
        loginCounselorWithClass();
        employmentService.confirm(id, confirmDto(true));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.confirm(id, confirmDto(true)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("确认-辅导员越权他班 403")
    void confirm_shouldRejectCounselorOutOfScope() {
        Long studentId = createStudent(1L);
        Long id = studentFill(studentId, "2026", 1);

        Long counselorId = createAccount("counselor", 1, 1L);
        StpUtil.login(counselorId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.confirm(id, confirmDto(true)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    // ===== 四、统计 =====

    @Test
    @DisplayName("统计-按去向类型汇总已确认记录")
    void stats_shouldAggregateByDestinationType() {
        Long studentId1 = createStudent(1L);
        Long id1 = studentFill(studentId1, "2026", 1);
        Long studentId2 = createStudent(1L);
        Long id2 = studentFill(studentId2, "2026", 2);

        loginCounselorWithClass();
        employmentService.confirm(id1, confirmDto(true));
        employmentService.confirm(id2, confirmDto(true));

        List<EmploymentStatsVO> stats = employmentService.stats("2026");
        assertThat(stats).hasSize(2);
        assertThat(stats).allSatisfy(s -> {
            assertThat(s.getCount()).isGreaterThan(0);
            assertThat(s.getRatio()).isGreaterThan(0.0);
            assertThat(s.getDestinationTypeText()).isNotBlank();
        });
        long total = stats.stream().mapToLong(EmploymentStatsVO::getCount).sum();
        assertThat(total).isGreaterThanOrEqualTo(2);
    }

    @Test
    @DisplayName("统计-学生无权限 403")
    void stats_shouldRejectStudent() {
        Long studentId = createStudent(1L);
        Long stuUserId = stuStudentService.findByIdAny(studentId).getUserId();
        StpUtil.login(stuUserId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> employmentService.stats("2026"));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }
}