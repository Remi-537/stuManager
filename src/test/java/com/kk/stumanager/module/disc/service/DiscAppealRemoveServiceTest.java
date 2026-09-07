package com.kk.stumanager.module.disc.service;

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
import com.kk.stumanager.module.disc.dto.DiscAppealCreate;
import com.kk.stumanager.module.disc.dto.DiscCaseCreate;
import com.kk.stumanager.module.disc.dto.DiscDecisionCreate;
import com.kk.stumanager.module.disc.dto.DiscRemoveApproveCreate;
import com.kk.stumanager.module.disc.dto.DiscRemoveCreate;
import com.kk.stumanager.module.disc.entity.DiscAppealStatus;
import com.kk.stumanager.module.disc.entity.DiscRemove;
import com.kk.stumanager.module.disc.entity.DiscRemoveStatus;
import com.kk.stumanager.module.disc.entity.DiscStatus;
import com.kk.stumanager.module.disc.mapper.DiscDecisionMapper;
import com.kk.stumanager.module.disc.mapper.DiscRemoveMapper;
import com.kk.stumanager.module.student.dto.EduClassCreate;
import com.kk.stumanager.module.student.dto.StuStudentCreate;
import com.kk.stumanager.module.student.service.EduClassService;
import com.kk.stumanager.module.student.service.StuStudentService;
import com.kk.stumanager.module.system.dto.SysUserRegister;
import com.kk.stumanager.module.system.dto.SysUserUpdate;
import com.kk.stumanager.module.system.entity.SysRole;
import com.kk.stumanager.module.system.service.SysMessageService;
import com.kk.stumanager.module.system.service.SysRoleService;
import com.kk.stumanager.module.system.service.SysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 申诉与解除申请服务测试（第 14 课）。
 *
 * 覆盖本课四大知识点：
 * ① 状态是业务前置条件：只有"已生效"的处分才能申诉/申请解除；
 * ② 身份与归属：只能申诉/解除本人处分（403）；
 * ③ 重复提交拦截与"驳回后重提=插新行"；
 * ④ 两个状态机衔接：批准解除 → 决定 已生效→已解除，驳回 → 决定保持已生效。
 */
@SpringBootTest
@Transactional
@DisplayName("申诉与解除申请服务测试")
class DiscAppealRemoveServiceTest {

    @Autowired private DiscService discService;
    @Autowired private DiscDecisionMapper discDecisionMapper;
    @Autowired private DiscRemoveMapper discRemoveMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private EduClassService eduClassService;
    @Autowired private SysUserService sysUserService;
    @Autowired private SysRoleService sysRoleService;
    @Autowired private SysMessageService sysMessageService;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        loginDean();
    }

    /** 切换到 dean（院长）登录态——业务数据权限全放行（admin 只做系统管理，不参与业务） */
    private void loginDean() {
        StpUtil.login(sysUserService.findByUsername("dean").getId());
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
        return "UT" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    private record StudentPair(Long userId, Long studentId) {
    }

    private StudentPair createStudent(Long classId) {
        loginDean();
        String no = uniqueNo();
        StuStudentCreate sc = new StuStudentCreate();
        sc.setStudentNo(no);
        sc.setName("测试学生");
        sc.setGender(1);
        sc.setClassId(classId);
        sc.setEnrollYear("2025");
        Long studentId = stuStudentService.create(sc);
        Long userId = sysUserService.findByUsername(no).getId();
        StpUtil.login(userId);
        return new StudentPair(userId, studentId);
    }

    private Long roleId(String code) {
        return sysRoleService.findAll().stream()
                .filter(r -> code.equals(r.getRoleCode()))
                .map(SysRole::getId).findFirst().orElseThrow();
    }

    private Long createAccount(String roleCode, Integer userType, Long collegeId) {
        loginDean();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername("ut" + uniqueNo());
        reg.setPassword("123456");
        reg.setRealName("测试教师");
        Long uid = sysUserService.register(reg);
        SysUserUpdate upd = new SysUserUpdate();
        upd.setUserType(userType);
        if (collegeId != null) upd.setCollegeId(collegeId);
        sysUserService.update(uid, upd);
        if (roleCode != null) sysUserService.assignRoles(uid, List.of(roleId(roleCode)));
        return uid;
    }

    private void setCounselorOfClass1(Long counselorId) {
        loginDean();
        EduClassCreate dto = new EduClassCreate();
        dto.setClassCode("SE2401");
        dto.setClassName("2024级软件工程1班");
        dto.setGrade("2024");
        dto.setCollegeId(1L);
        dto.setMajorId(1L);
        dto.setCounselorId(counselorId);
        dto.setSort(0);
        dto.setStatus(0);
        eduClassService.update(1L, dto);
    }

    private DiscCaseCreate caseDto(Long studentId) {
        DiscCaseCreate dto = new DiscCaseCreate();
        dto.setStudentId(studentId);
        dto.setOccurTime(LocalDateTime.of(2026, 8, 1, 10, 0));
        dto.setLocation("教学楼 A201");
        dto.setDescription("测试：考试作弊");
        return dto;
    }

    private DiscDecisionCreate decisionDto() {
        DiscDecisionCreate dto = new DiscDecisionCreate();
        dto.setDiscLevel(3);
        dto.setDecisionNo("校学字〔2026〕1号");
        dto.setDecisionDate(LocalDate.of(2026, 8, 10));
        dto.setValidPeriod(12);
        dto.setRemark("测试处分");
        return dto;
    }

    /** 准备"已生效"的决定（登记→决定→生效），返回学生与决定 ID */
    private record Prepared(StudentPair student, Long decisionId) {
    }

    private Prepared prepareEffectiveDecision() {
        Long counselorId = createAccount("counselor", 1, null);
        Long secretaryId = createAccount("secretary", 1, 1L);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);
        StpUtil.login(counselorId);
        Long caseId = discService.createCase(caseDto(s.studentId()));
        StpUtil.login(secretaryId);
        Long decisionId = discService.createDecision(caseId, decisionDto());
        discService.effect(decisionId);
        return new Prepared(s, decisionId);
    }

    private DiscAppealCreate appealDto(Long decisionId) {
        DiscAppealCreate dto = new DiscAppealCreate();
        dto.setDecisionId(decisionId);
        dto.setReason("处分事实认定有误，申请复核");
        return dto;
    }

    private DiscRemoveCreate removeDto(Long decisionId) {
        DiscRemoveCreate dto = new DiscRemoveCreate();
        dto.setDecisionId(decisionId);
        dto.setReason("表现良好，申请解除处分");
        return dto;
    }

    private DiscRemoveApproveCreate approveDto(Integer result) {
        DiscRemoveApproveCreate dto = new DiscRemoveApproveCreate();
        dto.setResult(result);
        dto.setRemark("同意解除");
        return dto;
    }

    // ===== 申诉用例 =====

    @Test
    @DisplayName("申诉-已生效处分可申诉，落库待处理并通知")
    void appeal_byStudent_shouldCreatePendingAndNotify() {
        Prepared p = prepareEffectiveDecision();

        StpUtil.login(p.student().userId());
        Long appealId = discService.appeal(appealDto(p.decisionId()));

        assertThat(appealId).isNotNull();
        // 学生应收到 3 条消息：违纪处分决定 + 处分已生效 + 申诉已提交（本方法新增的那条）
        PageResult<?> msgs = sysMessageService.myPage(1, 10, null);
        assertThat(msgs.getTotal()).isEqualTo(3);
        assertThat(msgs.getRecords().toString()).contains("申诉已提交");
    }

    @Test
    @DisplayName("申诉-非已生效状态应 400")
    void appeal_onNonEffective_shouldThrow() {
        Long counselorId = createAccount("counselor", 1, null);
        Long secretaryId = createAccount("secretary", 1, 1L);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);
        StpUtil.login(counselorId);
        Long caseId = discService.createCase(caseDto(s.studentId()));
        StpUtil.login(secretaryId);
        Long decisionId = discService.createDecision(caseId, decisionDto());   // 仍"决定中"，未生效

        StpUtil.login(s.userId());
        BusinessException ex = assertThrows(BusinessException.class,
                () -> discService.appeal(appealDto(decisionId)));
        assertThat(ex.getMessage()).contains("只有已生效的处分才能申诉");
    }

    @Test
    @DisplayName("申诉-申诉他人处分应 403")
    void appeal_byOtherStudent_shouldThrow() {
        Prepared p = prepareEffectiveDecision();
        StudentPair other = createStudent(1L);   // 同班另一个学生

        StpUtil.login(other.userId());
        BusinessException ex = assertThrows(BusinessException.class,
                () -> discService.appeal(appealDto(p.decisionId())));
        assertThat(ex.getMessage()).contains("只能申诉本人的处分决定");
    }

    @Test
    @DisplayName("申诉-重复申诉应 400")
    void appeal_duplicate_shouldThrow() {
        Prepared p = prepareEffectiveDecision();

        StpUtil.login(p.student().userId());
        discService.appeal(appealDto(p.decisionId()));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> discService.appeal(appealDto(p.decisionId())));
        assertThat(ex.getMessage()).contains("已提交申诉");
    }

    // ===== 解除申请用例 =====

    @Test
    @DisplayName("解除申请-已生效处分可申请，落库待审批并通知")
    void removeApply_byStudent_shouldCreatePendingAndNotify() {
        Prepared p = prepareEffectiveDecision();

        StpUtil.login(p.student().userId());
        Long removeId = discService.removeApply(removeDto(p.decisionId()));

        assertThat(removeId).isNotNull();
        DiscRemove row = discRemoveMapper.findById(removeId);
        assertThat(row.getStatus()).isEqualTo(DiscRemoveStatus.PENDING.getCode());
        PageResult<?> msgs = sysMessageService.myPage(1, 10, null);
        assertThat(msgs.getRecords().toString()).contains("解除申请已提交");
    }

    @Test
    @DisplayName("解除申请-有进行中的申请应 400")
    void removeApply_duplicatePending_shouldThrow() {
        Prepared p = prepareEffectiveDecision();

        StpUtil.login(p.student().userId());
        discService.removeApply(removeDto(p.decisionId()));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> discService.removeApply(removeDto(p.decisionId())));
        assertThat(ex.getMessage()).contains("已有进行中的解除申请");
    }

    @Test
    @DisplayName("解除申请-非学生（辅导员）应 403")
    void removeApply_byCounselor_shouldThrow() {
        Long counselorId = createAccount("counselor", 1, null);
        Long secretaryId = createAccount("secretary", 1, 1L);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);
        StpUtil.login(counselorId);
        Long caseId = discService.createCase(caseDto(s.studentId()));
        StpUtil.login(secretaryId);
        Long decisionId = discService.createDecision(caseId, decisionDto());
        discService.effect(decisionId);

        StpUtil.login(counselorId);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> discService.removeApply(removeDto(decisionId)));
        assertThat(ex.getMessage()).contains("仅学生可申请解除处分");
    }

    // ===== 解除审批用例 =====

    @Test
    @DisplayName("审批-批准：申请已批准，决定已生效→已解除（两个状态机衔接），并通知")
    void approveRemove_approve_shouldTransitDecisionToRemovedAndNotify() {
        Prepared p = prepareEffectiveDecision();
        StpUtil.login(p.student().userId());
        Long removeId = discService.removeApply(removeDto(p.decisionId()));

        Long secretaryId = createAccount("secretary", 1, 1L);
        StpUtil.login(secretaryId);
        String result = discService.approveRemove(removeId, approveDto(1));

        assertThat(result).isEqualTo("已批准");
        DiscRemove row = discRemoveMapper.findById(removeId);
        assertThat(row.getStatus()).isEqualTo(DiscRemoveStatus.APPROVED.getCode());
        assertThat(row.getApproveBy()).isEqualTo(secretaryId);
        assertThat(discDecisionMapper.findById(p.decisionId()).getStatus())
                .isEqualTo(DiscStatus.REMOVED.getCode());   // ★ 决定状态机被联动
        StpUtil.login(p.student().userId());
        PageResult<?> msgs = sysMessageService.myPage(1, 10, null);
        assertThat(msgs.getRecords().toString()).contains("处分已解除");
    }

    @Test
    @DisplayName("审批-驳回：申请已驳回，决定保持已生效")
    void approveRemove_reject_shouldKeepDecisionEffective() {
        Prepared p = prepareEffectiveDecision();
        StpUtil.login(p.student().userId());
        Long removeId = discService.removeApply(removeDto(p.decisionId()));

        Long secretaryId = createAccount("secretary", 1, 1L);
        StpUtil.login(secretaryId);
        String result = discService.approveRemove(removeId, approveDto(0));

        assertThat(result).isEqualTo("已驳回");
        assertThat(discRemoveMapper.findById(removeId).getStatus()).isEqualTo(DiscRemoveStatus.REJECTED.getCode());
        assertThat(discDecisionMapper.findById(p.decisionId()).getStatus())
                .isEqualTo(DiscStatus.EFFECTIVE.getCode());   // 决定不受影响
    }

    @Test
    @DisplayName("审批-重复审批应 400（状态机拦截）")
    void approveRemove_illegalState_shouldThrow() {
        Prepared p = prepareEffectiveDecision();
        StpUtil.login(p.student().userId());
        Long removeId = discService.removeApply(removeDto(p.decisionId()));

        Long secretaryId = createAccount("secretary", 1, 1L);
        StpUtil.login(secretaryId);
        discService.approveRemove(removeId, approveDto(1));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> discService.approveRemove(removeId, approveDto(1)));
        assertThat(ex.getMessage()).contains("状态流转不合法");
    }
}
