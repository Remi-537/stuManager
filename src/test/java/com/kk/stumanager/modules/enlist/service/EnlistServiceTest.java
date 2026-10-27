package com.kk.stumanager.modules.enlist.service;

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
import com.kk.stumanager.modules.enlist.dto.EnlistApplyCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistAttachmentInput;
import com.kk.stumanager.modules.enlist.dto.EnlistEditDTO;
import com.kk.stumanager.modules.enlist.dto.EnlistImportResult;
import com.kk.stumanager.modules.enlist.dto.EnlistRecordQuery;
import com.kk.stumanager.modules.enlist.dto.EnlistRejectCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistRosterImport;
import com.kk.stumanager.modules.enlist.dto.EnlistTuitionImport;
import com.kk.stumanager.modules.enlist.entity.EnlistRecord;
import com.kk.stumanager.modules.enlist.mapper.EnlistRecordMapper;
import com.kk.stumanager.modules.enlist.vo.EnlistAttachmentVO;
import com.kk.stumanager.modules.enlist.vo.EnlistRecordVO;
import com.kk.stumanager.modules.enlist.vo.EnlistRosterExport;
import com.kk.stumanager.modules.enlist.vo.EnlistTuitionExport;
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
 * ④ 越权：辅导员操作他班 404（与不存在同口径防探测）、学生调用管理列表 403。
 * 第 75 课补充：详情范围、教师维护全量字段、材料附件、花名册/学费资助导入导出。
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
    @DisplayName("初审-辅导员越权操作他班 404（与不存在同口径防探测）")
    void confirm_shouldRejectCounselorOutOfScope() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);

        Long counselorId = createAccount("counselor", 1, 1L);
        StpUtil.login(counselorId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> enlistService.confirm(id, "同意"));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(404);
    }

    // ===== 八、详情与维护（第 75 课） =====

    @Test
    @DisplayName("详情-管理员可查看任意记录（角色判定必须包含 admin）")
    void detail_shouldAllowAdmin() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);

        Long adminId = createAccount("admin", 1, null);
        StpUtil.login(adminId);

        EnlistRecordVO vo = enlistService.detail(id);
        assertThat(vo.getId()).isEqualTo(id);
        assertThat(vo.getStudentName()).isEqualTo("征兵测试学生");
    }

    @Test
    @DisplayName("详情-学生查看他人记录 404（与不存在同口径）")
    void detail_shouldRejectOtherStudent() {
        Long studentId1 = preparePipeline();
        Long id = studentApply(studentId1, "2026", 1);
        Long studentId2 = createStudent(1L);

        Long stuUserId2 = stuStudentService.findByIdAny(studentId2).getUserId();
        StpUtil.login(stuUserId2);

        BusinessException ex = assertThrows(BusinessException.class, () -> enlistService.detail(id));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(404);
    }

    @Test
    @DisplayName("维护-花名册/资助/银行卡与入伍时间全量落库")
    void update_shouldPersistExtendedFields() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);

        loginCounselorWithClass();
        enlistService.update(id, fullEditDto());

        EnlistRecord record = enlistRecordMapper.findById(id);
        assertThat(record.getSource()).isEqualTo(2);
        assertThat(record.getBranch()).isEqualTo(3);
        assertThat(record.getEnlistTime()).isEqualTo(LocalDate.of(2026, 3, 1).atStartOfDay());
        assertThat(record.getTuitionReduceFormSent()).isEqualTo(1);
        assertThat(record.getGrantPaid()).isEqualTo(1);
        assertThat(record.getGrantAmount()).isEqualByComparingTo("3300.00");
        assertThat(record.getTuitionCompensated()).isEqualTo(1);
        assertThat(record.getCompensationAmount()).isEqualByComparingTo("5000.00");
        assertThat(record.getBankCardNo()).isEqualTo("6222020000000000123");
    }

    // ===== 九、材料附件 =====

    @Test
    @DisplayName("附件-学生本人添加/查看/删除")
    void attachment_shouldSupportOwnLifecycle() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);

        EnlistAttachmentVO added = enlistService.addAttachment(id,
                attachment("入伍通知书.pdf", "/file/view/2026/10/notice.pdf"));
        assertThat(added.getId()).isNotNull();
        assertThat(enlistService.detail(id).getAttachments()).hasSize(1);

        enlistService.deleteAttachment(id, added.getId());
        assertThat(enlistService.detail(id).getAttachments()).isEmpty();
    }

    @Test
    @DisplayName("附件-非法地址 400")
    void attachment_shouldRejectInvalidUrl() {
        Long studentId = preparePipeline();
        Long id = studentApply(studentId, "2026", 1);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> enlistService.addAttachment(id, attachment("x.pdf", "javascript:alert(1)")));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("附件-学生不能给他人记录上传 404")
    void attachment_shouldRejectOtherStudent() {
        Long studentId1 = preparePipeline();
        Long id = studentApply(studentId1, "2026", 1);
        Long studentId2 = createStudent(1L);

        Long stuUserId2 = stuStudentService.findByIdAny(studentId2).getUserId();
        StpUtil.login(stuUserId2);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> enlistService.addAttachment(id, attachment("x.pdf", "/file/view/2026/10/x.pdf")));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(404);
    }

    // ===== 十、导入 / 导出（第 75 课） =====

    @Test
    @DisplayName("导入花名册-逐行容错 + 同年二次导入更新原记录")
    void importRoster_shouldIsolateErrorsAndUpdateExisting() {
        Long studentId = preparePipeline();
        String no = studentNoOf(studentId);
        Long otherStudentId = createStudent(1L);
        String otherNo = studentNoOf(otherStudentId);
        loginCounselorWithClass();

        EnlistRosterImport good = rosterRow(no, "征兵测试学生");
        EnlistRosterImport unknown = rosterRow("NO_SUCH_NO", "无此人");
        EnlistRosterImport mismatch = rosterRow(otherNo, "错误姓名");
        byte[] bytes = workbook(EnlistRosterImport.class, List.of(good, unknown, mismatch), "花名册");

        EnlistImportResult result = enlistService.importRoster(
                new ByteArrayInputStream(bytes), 2, "2027");
        assertThat(result.getTotal()).isEqualTo(3);
        assertThat(result.getSuccess()).isEqualTo(1);
        assertThat(result.getFail()).isEqualTo(2);
        assertThat(result.getErrors())
                .extracting(EnlistImportResult.ImportError::getReason)
                .anyMatch(reason -> reason.contains("学号不存在"))
                .anyMatch(reason -> reason.contains("不一致"));

        Long recordId = jdbcTemplate.queryForObject(
                "SELECT id FROM enlist_record WHERE student_id = ? AND apply_year = '2027' AND deleted = 0",
                Long.class, studentId);
        EnlistRecord imported = enlistRecordMapper.findById(recordId);
        assertThat(imported.getStatus()).isEqualTo(3);
        assertThat(imported.getSource()).isEqualTo(2);
        assertThat(imported.getBranch()).isEqualTo(2);
        assertThat(imported.getSuspended()).isEqualTo(1);
        assertThat(imported.getEnrollDate()).isEqualTo(LocalDate.of(2024, 9, 1));

        EnlistRosterImport update = rosterRow(no, "征兵测试学生");
        update.setBatch("2026年秋季");
        EnlistImportResult again = enlistService.importRoster(
                new ByteArrayInputStream(workbook(EnlistRosterImport.class, List.of(update), "花名册")), 2, "2027");
        assertThat(again.getSuccess()).isEqualTo(1);

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM enlist_record WHERE student_id = ? AND apply_year = '2027' AND deleted = 0",
                Integer.class, studentId);
        assertThat(count).isEqualTo(1);
        assertThat(enlistRecordMapper.findById(recordId).getBatch()).isEqualTo("2026年秋季");
    }

    @Test
    @DisplayName("导入学费资助-身份证末位小写 x 归一化匹配，金额与银行卡落库")
    void importTuition_shouldMatchIdCardAndPersistFunding() {
        Long studentId = preparePipeline();
        jdbcTemplate.update("UPDATE stu_student SET id_card = ? WHERE id = ?",
                "37010220050302123X", studentId);
        loginCounselorWithClass();

        EnlistTuitionImport good = tuitionRow("37010220050302123x", "征兵测试学生");
        EnlistTuitionImport unknown = tuitionRow("999999199901019999", "查无此人");
        EnlistImportResult result = enlistService.importTuition(
                new ByteArrayInputStream(workbook(EnlistTuitionImport.class, List.of(good, unknown), "学费资助汇总")),
                1, "2027");

        assertThat(result.getTotal()).isEqualTo(2);
        assertThat(result.getSuccess()).isEqualTo(1);
        assertThat(result.getFail()).isEqualTo(1);
        assertThat(result.getErrors().get(0).getReason()).contains("未匹配");

        Long recordId = jdbcTemplate.queryForObject(
                "SELECT id FROM enlist_record WHERE student_id = ? AND apply_year = '2027' AND deleted = 0",
                Long.class, studentId);
        EnlistRecord imported = enlistRecordMapper.findById(recordId);
        assertThat(imported.getStatus()).isEqualTo(3);
        assertThat(imported.getBranch()).isEqualTo(6);
        assertThat(imported.getEnlistTime()).isEqualTo(LocalDate.of(2026, 3, 1).atStartOfDay());
        assertThat(imported.getTuitionAidAmount()).isEqualByComparingTo("4800.00");
        assertThat(imported.getRetireTuitionDue()).isEqualByComparingTo("5000.00");
        assertThat(imported.getBankCardNo()).isEqualTo("6222020000000000123");
        assertThat(imported.getResumeEducationLevel()).isEqualTo("本科");
    }

    @Test
    @DisplayName("导出-花名册与学费资助字段映射（入伍时间只到日）")
    void export_shouldMapColumnsAndFormatDates() {
        Long studentId = preparePipeline();
        String no = studentNoOf(studentId);
        jdbcTemplate.update("UPDATE stu_student SET id_card = ? WHERE id = ?",
                "37010220050302123X", studentId);
        loginCounselorWithClass();
        enlistService.importRoster(new ByteArrayInputStream(
                workbook(EnlistRosterImport.class, List.of(rosterRow(no, "征兵测试学生")), "花名册")), 1, "2027");
        enlistService.importTuition(new ByteArrayInputStream(
                workbook(EnlistTuitionImport.class, List.of(tuitionRow("37010220050302123X", "征兵测试学生")), "学费资助汇总")), 1, "2027");

        EnlistRecordQuery query = new EnlistRecordQuery();
        query.setApplyYear("2027");

        List<EnlistRosterExport> rosterRows = enlistService.buildRosterExportRows(query);
        assertThat(rosterRows).hasSize(1);
        EnlistRosterExport roster = rosterRows.get(0);
        assertThat(roster.getSeq()).isEqualTo(1);
        assertThat(roster.getStudentNo()).isEqualTo(no);
        assertThat(roster.getName()).isEqualTo("征兵测试学生");
        assertThat(roster.getIdCard()).isEqualTo("37010220050302123X");
        assertThat(roster.getBranchText()).isEqualTo("海军");
        assertThat(roster.getSuspendedText()).isEqualTo("是");
        assertThat(roster.getEnrollDate()).isEqualTo("2024-09-01");

        List<EnlistTuitionExport> tuitionRows = enlistService.buildTuitionExportRows(query);
        assertThat(tuitionRows).hasSize(1);
        EnlistTuitionExport tuition = tuitionRows.get(0);
        assertThat(tuition.getEnlistTime()).isEqualTo("2026-03-01");
        assertThat(tuition.getIdCard()).isEqualTo("37010220050302123X");
        assertThat(tuition.getSchoolingYears()).isEqualTo("4");
        assertThat(tuition.getTuitionAidAmount()).isEqualByComparingTo("4800.00");
        assertThat(tuition.getBankCardNo()).isEqualTo("6222020000000000123");
    }

    @Test
    @DisplayName("导入/导出-学生无权限 403")
    void importAndExport_shouldRejectStudent() {
        Long studentId = preparePipeline();
        studentApply(studentId, "2026", 1);

        Long stuUserId = stuStudentService.findByIdAny(studentId).getUserId();
        StpUtil.login(stuUserId);

        BusinessException importEx = assertThrows(BusinessException.class,
                () -> enlistService.importRoster(new ByteArrayInputStream(new byte[0]), 1, "2027"));
        assertThat(importEx.getErrorCode().getCode()).isEqualTo(403);

        BusinessException exportEx = assertThrows(BusinessException.class,
                () -> enlistService.buildRosterExportRows(pageQuery()));
        assertThat(exportEx.getErrorCode().getCode()).isEqualTo(403);
    }

    // ===== 工具方法（第 75 课：导入/导出/维护） =====

    private String studentNoOf(Long studentId) {
        return jdbcTemplate.queryForObject(
                "SELECT su.user_no FROM stu_student s JOIN sys_user su ON su.id = s.user_id WHERE s.id = ?",
                String.class, studentId);
    }

    private byte[] workbook(Class<?> head, List<?> rows, String sheetName) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out, head).sheet(sheetName).doWrite(rows);
        return out.toByteArray();
    }

    private EnlistRosterImport rosterRow(String studentNo, String name) {
        EnlistRosterImport row = new EnlistRosterImport();
        row.setStudentNo(studentNo);
        row.setName(name);
        row.setBatch("2026年春季");
        row.setBranchText("海军");
        row.setNativePlace("山东济南");
        row.setPhone("13800000001");
        row.setMotherPhone("13900000001");
        row.setFatherPhone("13700000001");
        row.setHomeAddress("山东省济南市测试路1号");
        row.setEnrollDate("2024/9/1");
        row.setExpectedGraduateDate("2028-06-30");
        row.setEducationLevel("本科");
        row.setSuspended("是");
        row.setEnlistPlace("山东济南");
        row.setNoticeNo("TZ-001");
        row.setMaterialStatus("已收齐");
        return row;
    }

    private EnlistTuitionImport tuitionRow(String idCard, String name) {
        EnlistTuitionImport row = new EnlistTuitionImport();
        row.setIdCard(idCard);
        row.setName(name);
        row.setSchoolingYears("4");
        row.setEnrollDate("2024-09-01");
        row.setEnlistTime("2026-3-1");
        row.setRetireTime("2028-03-01");
        row.setResumeTime("2028-09-01");
        row.setGraduateTime("2030-06-30");
        row.setResumeYears("2");
        row.setResumeEducationLevel("本科");
        row.setRetireTuitionDue("5000.00");
        row.setTuitionAidAmount("4800.00");
        row.setTuitionReduceDetail("学费减免");
        row.setCardHolder("征兵测试学生");
        row.setBankCardNo("6222020000000000123");
        row.setBankBranch("中国工商银行济南历下支行");
        return row;
    }

    private EnlistEditDTO fullEditDto() {
        EnlistEditDTO dto = new EnlistEditDTO();
        dto.setSource(2);
        dto.setBranch(3);
        dto.setBatch("2026年秋季");
        dto.setNativePlace("山东青岛");
        dto.setContactPhone("13800000002");
        dto.setMotherPhone("13900000002");
        dto.setFatherPhone("13700000002");
        dto.setHomeAddress("山东省青岛市测试路2号");
        dto.setEnrollDate(LocalDate.of(2024, 9, 1));
        dto.setExpectedGraduateDate(LocalDate.of(2028, 6, 30));
        dto.setEducationLevel("本科");
        dto.setSuspended(0);
        dto.setEnlistPlace("山东青岛");
        dto.setNoticeNo("TZ-002");
        dto.setMaterialStatus("已收齐");
        dto.setSchoolingYears("4");
        dto.setEnlistTime(LocalDate.of(2026, 3, 1));
        dto.setRetireTime(LocalDate.of(2028, 3, 1));
        dto.setResumeTime(LocalDate.of(2028, 9, 1));
        dto.setGraduateTime(LocalDate.of(2030, 6, 30));
        dto.setResumeYears("2");
        dto.setResumeEducationLevel("本科");
        dto.setRetireTuitionDue(new BigDecimal("5000.00"));
        dto.setTuitionAidAmount(new BigDecimal("4800.00"));
        dto.setTuitionReduceDetail("学费减免");
        dto.setTuitionReduceFormSent(1);
        dto.setGrantPaid(1);
        dto.setGrantAmount(new BigDecimal("3300.00"));
        dto.setTuitionCompensated(1);
        dto.setCompensationAmount(new BigDecimal("5000.00"));
        dto.setCardHolder("征兵测试学生");
        dto.setBankCardNo("6222020000000000123");
        dto.setBankBranch("中国工商银行济南历下支行");
        return dto;
    }

    private EnlistAttachmentInput attachment(String name, String url) {
        EnlistAttachmentInput input = new EnlistAttachmentInput();
        input.setName(name);
        input.setUrl(url);
        input.setSize(1024L);
        return input;
    }
}