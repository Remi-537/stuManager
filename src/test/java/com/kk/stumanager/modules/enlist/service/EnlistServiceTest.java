package com.kk.stumanager.modules.enlist.service;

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
import com.kk.stumanager.modules.enlist.dto.EnlistApplyCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistRecordQuery;
import com.kk.stumanager.modules.enlist.dto.EnlistRejectCreate;
import com.kk.stumanager.modules.enlist.entity.EnlistRecord;
import com.kk.stumanager.modules.enlist.mapper.EnlistRecordMapper;
import com.kk.stumanager.modules.enlist.vo.EnlistRecordVO;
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

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 征兵入伍服务测试（第 38 课）。
 *
 * 覆盖本课核心知识点：
 * ① 登记：学生本人、一人一年一条在途查重、驳回后可重新登记（新记录）、无档案 400；
 * ② 数据范围：辅导员本班、书记本院、未带班辅导员 0 条、学生不可见管理列表；
 * ③ 状态机：0→1→2→3 主干 + 0/1→9 驳回旁路、终态不可推进、CAS 语义；
 * ④ 越权：辅导员操作他班 403、学生调用管理列表 403。
 */
@SpringBootTest
@Transactional
@DisplayName("征兵入伍服务测试")
class EnlistServiceTest {

    @Autowired private EnlistService enlistService;
    @Autowired private EnlistRecordMapper enlistRecordMapper;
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

    // ===== 工具方法 =====

    private String uniqueNo() {
        return "EL" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    private void loginDean() {
        StpUtil.login(sysUserService.findByUsername("dean").getId());
    }

    private Long roleId(String code) {
        return sysRoleService.findAll().stream()
                .filter(r -> code.equals(r.getRoleCode()))
                .map(SysRole::getId).findFirst().orElseThrow();
    }

    /** 建教师账号（角色 + 身份 + 学院归属），返回 userId */
    private Long createAccount(String roleCode, Integer userType, Long collegeId) {
        loginDean();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername("elc" + uniqueNo());
        reg.setPassword("123456");
        reg.setRealName("征兵测试教师");
        Long uid = sysUserService.register(reg);
        SysUserUpdate upd = new SysUserUpdate();
        upd.setUserType(userType);
        if (collegeId != null) upd.setCollegeId(collegeId);
        sysUserService.update(uid, upd);
        if (roleCode != null) sysUserService.assignRoles(uid, List.of(roleId(roleCode)));
        return uid;
    }

    /** 给辅导员挂班级（带班关系存在 edu_class.counselor_id） */
    private void assignCounselorClass(Long counselorId, Long classId) {
        jdbcTemplate.update("UPDATE edu_class SET counselor_id = ? WHERE id = ?", counselorId, classId);
    }

    /** 建学生档案（dean 建，进班级 1），返回 studentId */
    private Long createStudent(Long classId) {
        loginDean();
        String no = uniqueNo();
        StuStudentCreate sc = new StuStudentCreate();
        sc.setStudentNo(no);
        sc.setName("征兵测试学生");
        sc.setGender(1);
        sc.setClassId(classId);
        sc.setEnrollYear("2025");
        return stuStudentService.create(sc);
    }

    private EnlistApplyCreate applyDto(String year, int branch) {
        EnlistApplyCreate d = new EnlistApplyCreate();
        d.setApplyYear(year);
        d.setBranch(branch);
        d.setContactPhone("13800000000");
        d.setRemark("测试应征登记");
        return d;
    }

    private EnlistRejectCreate rejectDto() {
        EnlistRejectCreate d = new EnlistRejectCreate();
        d.setRejectReason("不符合应征条件");
        return d;
    }

    private EnlistRecordQuery pageQuery() {
        EnlistRecordQuery q = new EnlistRecordQuery();
        q.setPageNum(1);
        q.setPageSize(50);
        return q;
    }

    /** 完整前置：辅导员挂班 1 + 书记本院 + 学生进班 1，返回 studentId */
    private Long preparePipeline() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        createAccount("secretary", 1, 1L);
        Long studentId = createStudent(1L);
        return studentId;
    }

    /** 学生登录并登记，返回登记 ID */
    private Long studentApply(Long studentId, String year, int branch) {
        Long stuUserId = stuStudentService.findByIdAny(studentId).getUserId();
        StpUtil.login(stuUserId);
        return enlistService.apply(applyDto(year, branch));
    }

    /** 辅导员登录（新建一个挂班 1 的辅导员） */
    private Long loginCounselorWithClass() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        StpUtil.login(counselorId);
        return counselorId;
    }

    /** 书记登录（新建一个本院书记） */
    private Long loginSecretary() {
        Long secretaryId = createAccount("secretary", 1, 1L);
        StpUtil.login(secretaryId);
        return secretaryId;
    }

    // ===== 一、登记 =====

    @Test
    @DisplayName("登记-成功：三列冗余同源、状态为已登记")
    void apply_shouldFillScopeColumnsFromStudent() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);

        EnlistRecord record = enlistRecordMapper.findById(id);
        assertThat(record).isNotNull();
        assertThat(record.getStudentId()).isEqualTo(studentId);
        assertThat(record.getClassId()).isEqualTo(1L);
        assertThat(record.getCollegeId()).isEqualTo(1L);
        assertThat(record.getStatus()).isEqualTo(0);
        assertThat(record.getApplyYear()).isEqualTo("2026");
        assertThat(record.getBranch()).isEqualTo(1);
    }

    @Test
    @DisplayName("登记-一人一年一条在途查重 400")
    void apply_shouldRejectDuplicateActiveYear() {
        Long studentId = preparePipeline();
        studentApply(studentId, "2026", 1);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> studentApply(studentId, "2026", 2));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("登记-驳回后可重新登记（新记录，旧记录保留）")
    void apply_shouldAllowAfterReject() {
        Long studentId = preparePipeline();
        Long id1 = studentApply(studentId, "2026", 1);

        loginCounselorWithClass();
        enlistService.reject(id1, rejectDto());

        Long id2 = studentApply(studentId, "2026", 2);
        assertThat(id2).isNotEqualTo(id1);
        EnlistRecord old = enlistRecordMapper.findById(id1);
        assertThat(old.getStatus()).isEqualTo(9);
    }

    @Test
    @DisplayName("登记-无学生档案 400")
    void apply_shouldRejectWithoutStudentRecord() {
        Long teacherId = createAccount("counselor", 1, 1L);
        StpUtil.login(teacherId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> enlistService.apply(applyDto("2026", 1)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    // ===== 二、我的应征 =====

    @Test
    @DisplayName("我的应征-仅返回本人记录")
    void myPage_shouldReturnOnlyOwnRecords() {
        Long studentId1 = preparePipeline();
        Long id1 = studentApply(studentId1, "2026", 1);

        Long studentId2 = createStudent(1L);
        studentApply(studentId2, "2026", 2);

        Long stuUserId1 = stuStudentService.findByIdAny(studentId1).getUserId();
        StpUtil.login(stuUserId1);
        PageResult<EnlistRecordVO> page = enlistService.myPage(pageQuery());
        assertThat(page.getRecords()).allMatch(r -> r.getStudentId().equals(studentId1));
        assertThat(page.getRecords()).anyMatch(r -> r.getId().equals(id1));
    }

    // ===== 三、管理列表与数据范围 =====

    @Test
    @DisplayName("列表-辅导员本班可见")
    void page_shouldShowCounselorOwnClass() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);

        loginCounselorWithClass();
        PageResult<EnlistRecordVO> page = enlistService.page(pageQuery());
        assertThat(page.getRecords()).anyMatch(r -> r.getId().equals(id));
    }

    @Test
    @DisplayName("列表-未带班辅导员 0 条（空范围 ≠ 全范围）")
    void page_shouldGiveEmptyToCounselorWithoutClass() {
        Long studentId = preparePipeline();
        studentApply(studentId, "2026", 1);

        Long counselorId = createAccount("counselor", 1, 1L);
        StpUtil.login(counselorId);
        PageResult<EnlistRecordVO> page = enlistService.page(pageQuery());
        assertThat(page.getTotal()).isEqualTo(0);
    }

    @Test
    @DisplayName("列表-学生无权限 403")
    void page_shouldRejectStudent() {
        Long studentId = preparePipeline();
        studentApply(studentId, "2026", 1);

        Long stuUserId = stuStudentService.findByIdAny(studentId).getUserId();
        StpUtil.login(stuUserId);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> enlistService.page(pageQuery()));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    // ===== 四、状态机主干 =====

    @Test
    @DisplayName("初审-成功 0→1")
    void confirm_shouldTransitToConfirmed() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);

        loginCounselorWithClass();
        enlistService.confirm(id, "材料齐全，同意初审");

        EnlistRecord record = enlistRecordMapper.findById(id);
        assertThat(record.getStatus()).isEqualTo(1);
        assertThat(record.getConfirmBy()).isEqualTo(StpUtil.getLoginIdAsLong());
        assertThat(record.getConfirmTime()).isNotNull();
    }

    @Test
    @DisplayName("终审-成功 1→2")
    void audit_shouldTransitToAudited() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);
        loginCounselorWithClass();
        enlistService.confirm(id, "同意");

        loginSecretary();
        enlistService.audit(id, "符合条件，同意终审");

        EnlistRecord record = enlistRecordMapper.findById(id);
        assertThat(record.getStatus()).isEqualTo(2);
        assertThat(record.getAuditBy()).isEqualTo(StpUtil.getLoginIdAsLong());
    }

    @Test
    @DisplayName("标记入伍-成功 2→3")
    void complete_shouldTransitToEnlisted() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);
        loginCounselorWithClass();
        enlistService.confirm(id, "同意");
        loginSecretary();
        enlistService.audit(id, "同意");

        enlistService.complete(id);

        EnlistRecord record = enlistRecordMapper.findById(id);
        assertThat(record.getStatus()).isEqualTo(3);
        assertThat(record.getEnlistTime()).isNotNull();
    }

    // ===== 五、驳回旁路 =====

    @Test
    @DisplayName("驳回-从已登记 0→9")
    void reject_shouldTransitFromRegistered() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);

        loginCounselorWithClass();
        enlistService.reject(id, rejectDto());

        EnlistRecord record = enlistRecordMapper.findById(id);
        assertThat(record.getStatus()).isEqualTo(9);
        assertThat(record.getRejectReason()).isNotBlank();
    }

    @Test
    @DisplayName("驳回-从初审通过 1→9")
    void reject_shouldTransitFromConfirmed() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);
        loginCounselorWithClass();
        enlistService.confirm(id, "同意");

        enlistService.reject(id, rejectDto());

        EnlistRecord record = enlistRecordMapper.findById(id);
        assertThat(record.getStatus()).isEqualTo(9);
    }

    // ===== 六、状态机校验 =====

    @Test
    @DisplayName("初审-已驳回记录不可初审 400（终态不可推进）")
    void confirm_shouldRejectRejectedRecord() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);
        loginCounselorWithClass();
        enlistService.reject(id, rejectDto());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> enlistService.confirm(id, "同意"));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("终审-未初审直接终审 400（状态机前置）")
    void audit_shouldRejectWithoutConfirm() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);

        loginSecretary();
        BusinessException ex = assertThrows(BusinessException.class,
                () -> enlistService.audit(id, "同意"));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("标记入伍-未终审直接标记入伍 400")
    void complete_shouldRejectWithoutAudit() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);
        loginCounselorWithClass();
        enlistService.confirm(id, "同意");

        loginSecretary();
        BusinessException ex = assertThrows(BusinessException.class,
                () -> enlistService.complete(id));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    // ===== 七、越权 =====

    @Test
    @DisplayName("初审-辅导员越权操作他班 403")
    void confirm_shouldRejectCounselorOutOfScope() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);

        Long counselorId = createAccount("counselor", 1, 1L);
        StpUtil.login(counselorId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> enlistService.confirm(id, "同意"));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }
}