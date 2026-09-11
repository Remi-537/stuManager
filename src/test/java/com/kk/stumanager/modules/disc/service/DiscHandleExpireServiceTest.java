package com.kk.stumanager.modules.disc.service;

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
import com.kk.stumanager.modules.disc.dto.DiscAppealCreate;
import com.kk.stumanager.modules.disc.dto.DiscAppealHandleCreate;
import com.kk.stumanager.modules.disc.dto.DiscAppealQuery;
import com.kk.stumanager.modules.disc.dto.DiscCaseCreate;
import com.kk.stumanager.modules.disc.dto.DiscDecisionCreate;
import com.kk.stumanager.modules.disc.entity.DiscAppealStatus;
import com.kk.stumanager.modules.disc.entity.DiscStatus;
import com.kk.stumanager.modules.disc.mapper.DiscAppealMapper;
import com.kk.stumanager.modules.disc.mapper.DiscDecisionMapper;
import com.kk.stumanager.modules.disc.task.DiscExpireReminderJob;
import com.kk.stumanager.modules.disc.vo.DiscAppealVO;
import com.kk.stumanager.modules.student.dto.EduClassCreate;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysRole;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysRoleService;
import com.kk.stumanager.modules.system.service.SysUserService;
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
 * 申诉处理与期满提醒测试（第 15 课）。
 *
 * 覆盖：
 * ① 处理申诉：维持原决定 / 撤销处分（撤销联动决定状态机 已生效→已解除）；
 * ② 处理幂等：已处理的申诉再处理 → 400；
 * ③ 申诉列表数据范围：书记本院；
 * ④ 定时任务幂等：期满提醒只发一次（expire_notified 标记）。
 */
@SpringBootTest
@Transactional
@DisplayName("申诉处理与期满提醒测试")
class DiscHandleExpireServiceTest {

    @Autowired private DiscService discService;
    @Autowired private DiscAppealMapper discAppealMapper;
    @Autowired private DiscDecisionMapper discDecisionMapper;
    @Autowired private DiscExpireReminderJob discExpireReminderJob;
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

    private DiscDecisionCreate decisionDto(LocalDate decisionDate) {
        DiscDecisionCreate dto = new DiscDecisionCreate();
        dto.setDiscLevel(3);
        dto.setDecisionNo("校学字〔2026〕" + SEQ.incrementAndGet() + "号");
        dto.setDecisionDate(decisionDate);
        dto.setValidPeriod(6);
        return dto;
    }

    private record Prepared(StudentPair student, Long decisionId, Long counselorId, Long secretaryId) {
    }

    /** 准备"已生效"决定（可指定决定日期），返回学生/决定/辅导员/书记 */
    private Prepared prepareEffectiveDecision(LocalDate decisionDate) {
        Long counselorId = createAccount("counselor", 1, null);
        Long secretaryId = createAccount("secretary", 1, 1L);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);
        StpUtil.login(counselorId);
        Long caseId = discService.createCase(caseDto(s.studentId()));
        StpUtil.login(secretaryId);
        Long decisionId = discService.createDecision(caseId, decisionDto(decisionDate));
        discService.effect(decisionId);
        return new Prepared(s, decisionId, counselorId, secretaryId);
    }

    private Long submitAppeal(Prepared p) {
        StpUtil.login(p.student().userId());
        DiscAppealCreate dto = new DiscAppealCreate();
        dto.setDecisionId(p.decisionId());
        dto.setReason("处分认定有误，申请复核");
        return discService.appeal(dto);
    }

    private DiscAppealHandleCreate handleDto(Integer result) {
        DiscAppealHandleCreate dto = new DiscAppealHandleCreate();
        dto.setResult(result);
        dto.setRemark("处理意见");
        return dto;
    }

    // ===== 用例 =====

    @Test
    @DisplayName("处理申诉-维持原决定：申诉已处理，决定保持已生效")
    void handleAppeal_maintain_shouldKeepDecisionEffective() {
        Prepared p = prepareEffectiveDecision(LocalDate.of(2026, 8, 10));
        Long appealId = submitAppeal(p);

        StpUtil.login(p.secretaryId());
        String result = discService.handleAppeal(appealId, handleDto(1));

        assertThat(result).isEqualTo("已维持原决定");
        assertThat(discAppealMapper.findById(appealId).getStatus()).isEqualTo(DiscAppealStatus.HANDLED.getCode());
        assertThat(discDecisionMapper.findById(p.decisionId()).getStatus()).isEqualTo(DiscStatus.EFFECTIVE.getCode());
    }

    @Test
    @DisplayName("处理申诉-撤销处分：申诉已处理，决定联动为已解除")
    void handleAppeal_revoke_shouldTransitDecisionToRemoved() {
        Prepared p = prepareEffectiveDecision(LocalDate.of(2026, 8, 10));
        Long appealId = submitAppeal(p);

        StpUtil.login(p.secretaryId());
        String result = discService.handleAppeal(appealId, handleDto(0));

        assertThat(result).isEqualTo("已撤销处分");
        assertThat(discAppealMapper.findById(appealId).getStatus()).isEqualTo(DiscAppealStatus.HANDLED.getCode());
        assertThat(discDecisionMapper.findById(p.decisionId()).getStatus()).isEqualTo(DiscStatus.REMOVED.getCode());
        StpUtil.login(p.student().userId());
        assertThat(sysMessageService.myPage(1, 10, null).getRecords().toString()).contains("处分已撤销");
    }

    @Test
    @DisplayName("处理申诉-重复处理应 400")
    void handleAppeal_illegalState_shouldThrow() {
        Prepared p = prepareEffectiveDecision(LocalDate.of(2026, 8, 10));
        Long appealId = submitAppeal(p);

        StpUtil.login(p.secretaryId());
        discService.handleAppeal(appealId, handleDto(1));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> discService.handleAppeal(appealId, handleDto(1)));
        assertThat(ex.getMessage()).contains("当前状态不允许处理");
    }

    @Test
    @DisplayName("申诉列表-书记看到本院学生的申诉（范围断言）")
    void appealPage_secretarySeesOwnCollege() {
        Prepared p = prepareEffectiveDecision(LocalDate.of(2026, 8, 10));
        Long appealId = submitAppeal(p);

        StpUtil.login(p.secretaryId());
        DiscAppealQuery q = new DiscAppealQuery();
        q.setPageSize(100);
        PageResult<DiscAppealVO> page = discService.appealPage(q);
        assertThat(page.getRecords()).anyMatch(v -> v.getId().equals(appealId));
        // 断言"范围=本院"而不是"列表里只有我"——库里存在其他用例/人工演示产生的本院申诉，
        // 旧写法 allMatch(等于本次学生) 对无关数据没有免疫力（正确语义：出现的每一行都属于本院班级）。
        assertThat(page.getRecords()).allMatch(v -> v.getClassName() != null && v.getClassName().contains("软件工程"));
    }

    @Test
    @DisplayName("期满提醒-到期只提醒一次（幂等），并标记 expireNotified")
    void expireJob_shouldNotifyOnce() {
        // 决定日期 = 8 个月前，期限 6 个月 → 早已到期
        Prepared p = prepareEffectiveDecision(LocalDate.now().minusMonths(8));

        // 第一次执行：应提醒
        discExpireReminderJob.remindExpired();
        assertThat(discDecisionMapper.findById(p.decisionId()).getExpireNotified()).isEqualTo(1);

        // 第二次执行：不再重复提醒
        StpUtil.login(p.student().userId());
        long countAfterFirst = sysMessageService.myPage(1, 10, null).getTotal();
        discExpireReminderJob.remindExpired();
        long countAfterSecond = sysMessageService.myPage(1, 10, null).getTotal();
        assertThat(countAfterSecond).isEqualTo(countAfterFirst);
        assertThat(sysMessageService.myPage(1, 10, null).getRecords().toString()).contains("处分期满提醒");
    }
}
