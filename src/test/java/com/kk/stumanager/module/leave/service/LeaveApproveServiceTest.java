package com.kk.stumanager.module.leave.service;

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
import com.kk.stumanager.module.leave.dto.LeaveApproveCreate;
import com.kk.stumanager.module.leave.dto.LeaveApplyCreate;
import com.kk.stumanager.module.leave.dto.LeaveApplyQuery;
import com.kk.stumanager.module.leave.dto.LeaveReturnCreate;
import com.kk.stumanager.module.leave.entity.LeaveApply;
import com.kk.stumanager.module.leave.entity.LeaveApprove;
import com.kk.stumanager.module.leave.entity.LeaveStatus;
import com.kk.stumanager.module.leave.mapper.LeaveApplyMapper;
import com.kk.stumanager.module.leave.mapper.LeaveApproveMapper;
import com.kk.stumanager.module.leave.vo.LeaveApplyVO;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 请假审批服务测试（第 12 课）。
 *
 * 覆盖本课四大知识点：
 * ① 多级审批：≤3 天辅导员一级通过；>3 天转书记二级（阈值来自 sys_config）；
 * ② 级别匹配：一级只能辅导员批、二级只能书记批；
 * ③ 数据范围：辅导员本班、书记本院，越界 403；
 * ④ 审批留痕 + 站内消息：只增不改的记录 + 与业务同事务的通知。
 */
@SpringBootTest
@Transactional
@DisplayName("请假审批服务测试")
class LeaveApproveServiceTest {

    @Autowired private LeaveApplyService leaveApplyService;
    @Autowired private LeaveApplyMapper leaveApplyMapper;
    @Autowired private LeaveApproveMapper leaveApproveMapper;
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
        loginDean();   // 默认院长：准备数据（建账号/建档/改辅导员）需要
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

    /** 建档前切回 dean（写路径数据权限），建完切到新学生 */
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

    /** 建教师账号（可选学院归属 + 角色），返回 userId */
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

    /** 把种子班级 1（SE2401）的辅导员换成指定用户 */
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

    /** 学生提交 n 天病假，返回申请 ID */
    private Long apply(StudentPair student, int days) {
        StpUtil.login(student.userId());
        LeaveApplyCreate dto = new LeaveApplyCreate();
        dto.setLeaveType("sick");
        dto.setStartTime(LocalDateTime.of(2026, 9, 1, 8, 0));
        dto.setEndTime(LocalDateTime.of(2026, 9, 1, 8, 0).plusDays(days));
        dto.setReason("身体不适");
        return leaveApplyService.apply(dto);
    }

    private LeaveApproveCreate approveDto(Integer result, String opinion) {
        LeaveApproveCreate dto = new LeaveApproveCreate();
        dto.setResult(result);
        dto.setOpinion(opinion);
        return dto;
    }

    private LeaveStatus statusOf(Long applyId) {
        return LeaveStatus.of(leaveApplyMapper.findById(applyId).getStatus());
    }

    // ===== 用例 =====

    @Test
    @DisplayName("审批-1天病假辅导员同意直接批准，落一级记录并通知学生")
    void approve_shortLeaveByCounselor_shouldApproveAndNotify() {
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);
        Long applyId = apply(s, 1);                    // 1 天 ≤ 阈值 3

        StpUtil.login(counselorId);
        leaveApplyService.approve(applyId, approveDto(1, "同意"));

        assertThat(statusOf(applyId)).isEqualTo(LeaveStatus.APPROVED);
        List<LeaveApprove> records = leaveApproveMapper.findByApplyId(applyId);
        assertThat(records).hasSize(1);
        assertThat(records.get(0).getApproveLevel()).isEqualTo(1);
        assertThat(records.get(0).getApproverId()).isEqualTo(counselorId);
        // 消息：学生收到"审批通过"
        StpUtil.login(s.userId());
        PageResult<?> msgs = sysMessageService.myPage(1, 10, null);
        assertThat(msgs.getTotal()).isEqualTo(1);
        assertThat(((com.kk.stumanager.module.system.entity.SysMessage) msgs.getRecords().get(0)).getTitle())
                .isEqualTo("请假审批通过");
    }

    @Test
    @DisplayName("审批-4天病假辅导员同意转书记二级审批")
    void approve_longLeaveByCounselor_shouldGoToSecretary() {
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);
        Long applyId = apply(s, 4);                    // 4 天 > 阈值 3

        StpUtil.login(counselorId);
        leaveApplyService.approve(applyId, approveDto(1, "同意转书记"));

        assertThat(statusOf(applyId)).isEqualTo(LeaveStatus.PENDING_SECRETARY);
        assertThat(leaveApproveMapper.findByApplyId(applyId).get(0).getApproveLevel()).isEqualTo(1);
    }

    @Test
    @DisplayName("审批-书记二级同意后批准，落二级记录")
    void approve_secondLevelBySecretary_shouldApprove() {
        Long counselorId = createAccount("counselor", 1, null);
        Long secretaryId = createAccount("secretary", 1, 1L);   // 归属学院 1
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);
        Long applyId = apply(s, 4);

        StpUtil.login(counselorId);
        leaveApplyService.approve(applyId, approveDto(1, null));     // → 待书记
        StpUtil.login(secretaryId);
        leaveApplyService.approve(applyId, approveDto(1, "同意"));

        assertThat(statusOf(applyId)).isEqualTo(LeaveStatus.APPROVED);
        List<LeaveApprove> records = leaveApproveMapper.findByApplyId(applyId);
        assertThat(records).hasSize(2);
        assertThat(records.get(1).getApproveLevel()).isEqualTo(2);
        assertThat(records.get(1).getApproverId()).isEqualTo(secretaryId);
    }

    @Test
    @DisplayName("审批-驳回后状态已驳回，通知带驳回意见")
    void approve_reject_shouldRejectAndNotifyWithOpinion() {
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);
        Long applyId = apply(s, 1);

        StpUtil.login(counselorId);
        leaveApplyService.approve(applyId, approveDto(0, "材料不全"));

        assertThat(statusOf(applyId)).isEqualTo(LeaveStatus.REJECTED);
        StpUtil.login(s.userId());
        PageResult<?> msgs = sysMessageService.myPage(1, 10, null);
        assertThat(msgs.getRecords().toString()).contains("材料不全");
    }

    @Test
    @DisplayName("审批-待书记状态辅导员再批应 403（级别不匹配）")
    void approve_pendingSecretaryByCounselor_shouldThrow() {
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);
        Long applyId = apply(s, 4);

        StpUtil.login(counselorId);
        leaveApplyService.approve(applyId, approveDto(1, null));     // → 待书记

        BusinessException ex = assertThrows(BusinessException.class,
                () -> leaveApplyService.approve(applyId, approveDto(1, null)));
        assertThat(ex.getMessage()).contains("需书记审批");
    }

    @Test
    @DisplayName("审批-非本班辅导员审批应 403（数据范围）")
    void approve_outOfScopeCounselor_shouldThrow() {
        Long counselor1 = createAccount("counselor", 1, null);
        Long counselor2 = createAccount("counselor", 1, null);   // 不带任何班
        setCounselorOfClass1(counselor1);
        StudentPair s = createStudent(1L);
        Long applyId = apply(s, 1);

        StpUtil.login(counselor2);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> leaveApplyService.approve(applyId, approveDto(1, null)));
        assertThat(ex.getMessage()).contains("无权审批该学生");
    }

    @Test
    @DisplayName("审批-已批准状态再批应 400（状态机拦截）")
    void approve_illegalState_shouldThrow() {
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);
        Long applyId = apply(s, 1);

        StpUtil.login(counselorId);
        leaveApplyService.approve(applyId, approveDto(1, null));     // → 已批准

        BusinessException ex = assertThrows(BusinessException.class,
                () -> leaveApplyService.approve(applyId, approveDto(1, null)));
        assertThat(ex.getMessage()).contains("当前状态不允许审批");
    }

    @Test
    @DisplayName("销假-已批准销假成功回填时间并通知")
    void returnBack_approved_shouldReturnAndNotify() {
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);
        Long applyId = apply(s, 1);

        StpUtil.login(counselorId);
        leaveApplyService.approve(applyId, approveDto(1, null));
        LeaveReturnCreate dto = new LeaveReturnCreate();
        dto.setReturnRemark("按时返校");
        leaveApplyService.returnBack(applyId, dto);

        LeaveApply row = leaveApplyMapper.findById(applyId);
        assertThat(row.getStatus()).isEqualTo(LeaveStatus.RETURNED.getCode());
        assertThat(row.getReturnTime()).isNotNull();
        StpUtil.login(s.userId());
        PageResult<?> msgs = sysMessageService.myPage(1, 10, null);
        assertThat(msgs.getTotal()).isEqualTo(2);   // 审批通过 + 销假两条
    }

    @Test
    @DisplayName("销假-待审批状态销假应 400")
    void returnBack_pending_shouldThrow() {
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);
        Long applyId = apply(s, 1);     // 待辅导员审批

        StpUtil.login(counselorId);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> leaveApplyService.returnBack(applyId, new LeaveReturnCreate()));
        assertThat(ex.getMessage()).contains("只有已批准的申请才能销假");
    }

    @Test
    @DisplayName("审批列表-辅导员只看到本班，书记只看到本院（范围断言，不依赖库内无其他数据）")
    void approvePage_shouldScopeByRole() {
        Long counselorId = createAccount("counselor", 1, null);
        Long secretaryId = createAccount("secretary", 1, 1L);
        setCounselorOfClass1(counselorId);
        StudentPair s1 = createStudent(1L);   // 1 班（学院 1）
        StudentPair s2 = createStudent(2L);   // 2 班（学院 1）
        apply(s1, 1);
        apply(s2, 1);

        // 辅导员视角：能看到自己班（1 班）的申请，绝看不到 2 班的 s2
        // （用范围断言而非"总数==N"：库里有别人提交的真实申请时总数会变，范围才不会变——docs/06 #20）
        StpUtil.login(counselorId);
        LeaveApplyQuery q1 = new LeaveApplyQuery();
        PageResult<LeaveApplyVO> p1 = leaveApplyService.approvePage(q1);
        assertThat(p1.getRecords()).anyMatch(v -> v.getStudentId().equals(s1.studentId()));
        assertThat(p1.getRecords()).noneMatch(v -> v.getStudentId().equals(s2.studentId()));
        assertThat(p1.getRecords()).allMatch(v -> v.getClassName() == null || "2024级软件工程1班".equals(v.getClassName()));

        // 书记视角：本院（学院 1）两个班的申请都能看到；外院（班级 4=英语1班，学院 2）绝看不到
        StpUtil.login(secretaryId);
        LeaveApplyQuery q2 = new LeaveApplyQuery();
        PageResult<LeaveApplyVO> p2 = leaveApplyService.approvePage(q2);
        assertThat(p2.getRecords()).anyMatch(v -> v.getStudentId().equals(s1.studentId()));
        assertThat(p2.getRecords()).anyMatch(v -> v.getStudentId().equals(s2.studentId()));
        assertThat(p2.getRecords()).noneMatch(v -> "2024级英语1班".equals(v.getClassName()));

        // 状态筛选：书记只看"待辅导员"，返回行必须全部是状态 1
        LeaveApplyQuery q3 = new LeaveApplyQuery();
        q3.setStatus(LeaveStatus.PENDING_COUNSELOR.getCode());
        PageResult<LeaveApplyVO> p3 = leaveApplyService.approvePage(q3);
        assertThat(p3.getRecords()).isNotEmpty();
        assertThat(p3.getRecords()).allMatch(v -> v.getStatus().equals(LeaveStatus.PENDING_COUNSELOR.getCode()));
        assertThat(p3.getRecords()).anyMatch(v -> v.getStudentId().equals(s1.studentId()));
    }
}
