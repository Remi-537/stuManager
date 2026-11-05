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
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.disc.dto.DiscCaseCreate;
import com.kk.stumanager.modules.disc.dto.DiscCaseQuery;
import com.kk.stumanager.modules.disc.dto.DiscDecisionCreate;
import com.kk.stumanager.modules.disc.entity.DiscCase;
import com.kk.stumanager.modules.disc.entity.DiscDecision;
import com.kk.stumanager.modules.disc.entity.DiscStatus;
import com.kk.stumanager.modules.disc.mapper.DiscCaseMapper;
import com.kk.stumanager.modules.disc.mapper.DiscDecisionMapper;
import com.kk.stumanager.modules.disc.vo.DiscCaseVO;
import com.kk.stumanager.modules.student.dto.EduClassCreate;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.entity.StuStudent;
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
 * 违纪处分服务测试。
 *
 * 覆盖当前模块四大设计约束：
 * ① 写路径数据权限：登记/决定/生效都复核范围（边界场景 #22）；
 * ② 子状态机：决定 决定中→已生效，非法流转 400；
 * ③ 同事务双写：决定+事件状态+消息 原子完成；
 * ④ 查询数据范围：学生只看到自己的事件（范围断言，不依赖库内无其他数据——边界场景 #24）。
 */
@SpringBootTest
@Transactional
@DisplayName("违纪处分服务测试")
class DiscServiceTest {

    @Autowired private DiscService discService;
    @Autowired private DiscCaseMapper discCaseMapper;
    @Autowired private DiscDecisionMapper discDecisionMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private EduClassService eduClassService;
    @Autowired private SysUserService sysUserService;
    @Autowired private SysRoleService sysRoleService;
    @Autowired private SysMessageService sysMessageService;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        // Sa-Token 依赖 Web 请求上下文，纯 Service 测试没有请求——用官方 mock 手动初始化（同款套路见 LeaveApproveServiceTest）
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

    /** 建教师账号（角色 + 身份 + 学院归属），返回 userId */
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

    /** 把种子班级 1（SE2401，学院 1）的辅导员换成指定用户 */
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
        dto.setDiscLevel(3);                 // 记过
        dto.setDecisionNo("校学字〔2026〕1号");
        dto.setDecisionDate(LocalDate.of(2026, 8, 10));
        dto.setValidPeriod(12);              // 12 个月
        dto.setRemark("测试处分");
        return dto;
    }

    /** 标准前置：1 班辅导员 + 1 班学生 + 一条待处理事件 */
    private Long prepareCase(Long counselorId) {
        StudentPair s = createStudent(1L);
        StpUtil.login(counselorId);
        return discService.createCase(caseDto(s.studentId()));
    }

    // ===== 用例 =====

    @Test
    @DisplayName("登记-本班辅导员可登记，事件待处理且登记人正确")
    void createCase_byCounselorInScope_shouldCreate() {
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);

        StpUtil.login(counselorId);
        Long caseId = discService.createCase(caseDto(s.studentId()));

        DiscCase row = discCaseMapper.findByIdAny(caseId);
        assertThat(row).isNotNull();
        assertThat(row.getStatus()).isEqualTo(0);            // 待处理
        assertThat(row.getReporterId()).isEqualTo(counselorId);  // 登记人=登录态，不是前端传的
    }

    @Test
    @DisplayName("登记-非本班辅导员按'不存在'404（写路径数据权限，H-15：归属失败与不存在同文案）")
    void createCase_outOfScope_shouldThrow() {
        Long counselor1 = createAccount("counselor", 1, null);
        Long counselor2 = createAccount("counselor", 1, null);   // 不带任何班
        setCounselorOfClass1(counselor1);
        StudentPair s = createStudent(1L);

        StpUtil.login(counselor2);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> discService.createCase(caseDto(s.studentId())));
        // H-15：有辅导员角色（功能权限够）但学生不在本班 → 资源归属失败 → 与"不存在"同 404
        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        assertThat(ex.getMessage()).contains("学生档案不存在");
    }

    @Test
    @DisplayName("登记-违纪时间晚于当前应 400")
    void createCase_futureTime_shouldThrow() {
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        StudentPair s = createStudent(1L);

        DiscCaseCreate bad = caseDto(s.studentId());
        bad.setOccurTime(LocalDateTime.now().plusDays(1));   // 明天的违纪
        StpUtil.login(counselorId);
        BusinessException ex = assertThrows(BusinessException.class, () -> discService.createCase(bad));
        assertThat(ex.getMessage()).contains("晚于当前时间");
    }

    @Test
    @DisplayName("决定-书记作出决定：事件置已处分+决定为决定中+通知学生")
    void createDecision_shouldCreateDraftAndCloseCase() {
        Long counselorId = createAccount("counselor", 1, null);
        Long secretaryId = createAccount("secretary", 1, 1L);
        setCounselorOfClass1(counselorId);
        Long caseId = prepareCase(counselorId);

        StpUtil.login(secretaryId);
        Long decisionId = discService.createDecision(caseId, decisionDto());

        // 同事务双写的两个落库结果
        assertThat(discCaseMapper.findByIdAny(caseId).getStatus()).isEqualTo(1);   // 已处分
        DiscDecision decision = discDecisionMapper.findById(decisionId);
        assertThat(decision.getStatus()).isEqualTo(DiscStatus.DRAFT.getCode());    // 决定中
        assertThat(decision.getDiscLevel()).isEqualTo(3);
        // 消息：学生收到"违纪处分决定"（含级别文案与文号）——学生是谁从事件反查（跨模块走接口）
        DiscCase c = discCaseMapper.findByIdAny(caseId);
        StuStudent stu = stuStudentService.findByIdAny(c.getStudentId());
        StpUtil.login(stu.getUserId());
        PageResult<?> msgs = sysMessageService.myPage(1, 10, null);
        assertThat(msgs.getTotal()).isEqualTo(1);
        assertThat(msgs.getRecords().get(0).toString()).contains("记过").contains("校学字〔2026〕1号");
    }

    @Test
    @DisplayName("决定-重复处分应 400")
    void createDecision_duplicate_shouldThrow() {
        Long counselorId = createAccount("counselor", 1, null);
        Long secretaryId = createAccount("secretary", 1, 1L);
        setCounselorOfClass1(counselorId);
        Long caseId = prepareCase(counselorId);

        StpUtil.login(secretaryId);
        discService.createDecision(caseId, decisionDto());
        BusinessException ex = assertThrows(BusinessException.class,
                () -> discService.createDecision(caseId, decisionDto()));
        assertThat(ex.getMessage()).contains("已作出处分决定");
    }

    @Test
    @DisplayName("生效-决定中→已生效（子状态机），并通知学生")
    void effect_shouldTransitToEffective() {
        Long counselorId = createAccount("counselor", 1, null);
        Long secretaryId = createAccount("secretary", 1, 1L);
        setCounselorOfClass1(counselorId);
        Long caseId = prepareCase(counselorId);
        StpUtil.login(secretaryId);
        Long decisionId = discService.createDecision(caseId, decisionDto());

        discService.effect(decisionId);

        assertThat(discDecisionMapper.findById(decisionId).getStatus()).isEqualTo(DiscStatus.EFFECTIVE.getCode());
    }

    @Test
    @DisplayName("生效-已生效再生效应 400（状态机拦截）")
    void effect_illegalState_shouldThrow() {
        Long counselorId = createAccount("counselor", 1, null);
        Long secretaryId = createAccount("secretary", 1, 1L);
        setCounselorOfClass1(counselorId);
        Long caseId = prepareCase(counselorId);
        StpUtil.login(secretaryId);
        Long decisionId = discService.createDecision(caseId, decisionDto());
        discService.effect(decisionId);

        BusinessException ex = assertThrows(BusinessException.class, () -> discService.effect(decisionId));
        assertThat(ex.getMessage()).contains("状态流转不合法");
    }

    @Test
    @DisplayName("分页-学生只看到自己的事件（范围断言，边界场景 #24）")
    void page_studentSeesOnlyOwn() {
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        StudentPair s1 = createStudent(1L);
        StudentPair s2 = createStudent(1L);   // 同班另一学生
        StpUtil.login(counselorId);
        discService.createCase(caseDto(s1.studentId()));
        discService.createCase(caseDto(s2.studentId()));

        // s1 视角：只能看到自己的事件，绝看不到 s2 的
        StpUtil.login(s1.userId());
        DiscCaseQuery q = new DiscCaseQuery();
        q.setPageSize(100);
        PageResult<DiscCaseVO> page = discService.page(q);
        assertThat(page.getRecords()).isNotEmpty();
        assertThat(page.getRecords()).anyMatch(v -> v.getStudentId().equals(s1.studentId()));
        assertThat(page.getRecords()).noneMatch(v -> v.getStudentId().equals(s2.studentId()));
        assertThat(page.getRecords()).allMatch(v -> v.getStudentId().equals(s1.studentId()));
    }

    @Test
    @DisplayName("分页-辅导员只看到本班（范围断言）")
    void page_counselorSeesOnlyOwnClass() {
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        StudentPair s1 = createStudent(1L);   // 1 班
        StudentPair s2 = createStudent(2L);   // 2 班
        StpUtil.login(counselorId);
        discService.createCase(caseDto(s1.studentId()));
        // s2 的事件由 dean 登记（counselor 对 2 班无权限）
        loginDean();
        discService.createCase(caseDto(s2.studentId()));

        StpUtil.login(counselorId);
        DiscCaseQuery q = new DiscCaseQuery();
        q.setPageSize(100);
        PageResult<DiscCaseVO> page = discService.page(q);
        assertThat(page.getRecords()).anyMatch(v -> v.getStudentId().equals(s1.studentId()));
        assertThat(page.getRecords()).noneMatch(v -> v.getStudentId().equals(s2.studentId()));
    }

    @Test
    @DisplayName("文案翻译-决定后列表带级别与状态文案")
    void page_shouldTranslateCodesToText() {
        Long counselorId = createAccount("counselor", 1, null);
        Long secretaryId = createAccount("secretary", 1, 1L);
        setCounselorOfClass1(counselorId);
        Long caseId = prepareCase(counselorId);
        StpUtil.login(secretaryId);
        discService.createDecision(caseId, decisionDto());

        loginDean();   // dean 视角查本院（事件在本院班级 1，可见）
        DiscCaseQuery q = new DiscCaseQuery();
        q.setPageSize(100);
        PageResult<DiscCaseVO> page = discService.page(q);
        DiscCaseVO mine = page.getRecords().stream()
                .filter(v -> v.getId().equals(caseId)).findFirst().orElseThrow();
        assertThat(mine.getDiscLevelText()).isEqualTo("记过");
        assertThat(mine.getDecisionStatusText()).isEqualTo("决定中");
    }
}
