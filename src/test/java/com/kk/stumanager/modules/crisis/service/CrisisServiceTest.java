package com.kk.stumanager.modules.crisis.service;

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
import com.kk.stumanager.modules.crisis.dto.CrisisActionCreate;
import com.kk.stumanager.modules.crisis.dto.CrisisAttachmentInput;
import com.kk.stumanager.modules.crisis.dto.CrisisFinishCreate;
import com.kk.stumanager.modules.crisis.dto.CrisisIncidentCreate;
import com.kk.stumanager.modules.crisis.dto.CrisisIncidentQuery;
import com.kk.stumanager.modules.crisis.dto.CrisisSummaryCreate;
import com.kk.stumanager.modules.crisis.entity.CrisisLevel;
import com.kk.stumanager.modules.crisis.entity.CrisisStatus;
import com.kk.stumanager.modules.crisis.mapper.CrisisActionMapper;
import com.kk.stumanager.modules.crisis.mapper.CrisisIncidentMapper;
import com.kk.stumanager.modules.crisis.mapper.CrisisSummaryMapper;
import com.kk.stumanager.modules.crisis.vo.CrisisIncidentDetailVO;
import com.kk.stumanager.modules.crisis.vo.CrisisIncidentVO;
import com.kk.stumanager.modules.crisis.vo.CrisisStatsVO;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysMessage;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 危机处理服务测试。
 *
 * 覆盖当前模块核心设计约束：
 * ① 上报即存：无草稿态、自动生成事件编号（CJ+日期+流水）、落库即"待处置"；
 * ② 分级即时通知：等级 ≥ 重大时给书记/管理员发站内消息（等级 < 重大不发）；
 * ③ 状态机：待处置→处置中（添加记录自动推进）→已处置→已复盘；越级流转拦截；
 * ④ 时间线 append-only：已处置后不能再追加记录；详情带出时间线与总结；
 * ⑤ 总结 upsert：同一事件重复提交=覆盖，不产生第二行；
 * ⑥ 数据范围：dean 本院、辅导员本班、未带班辅导员 0 条、学生完全不可见；
 * ⑦ 统计：总数 + 按类型/等级/学院三个维度分组。
 */
@SpringBootTest
@Transactional
@DisplayName("危机处理服务测试")
class CrisisServiceTest {

    @Autowired private CrisisService crisisService;
    @Autowired private CrisisIncidentMapper crisisIncidentMapper;
    @Autowired private CrisisActionMapper crisisActionMapper;
    @Autowired private CrisisSummaryMapper crisisSummaryMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private SysUserService sysUserService;
    @Autowired private SysRoleService sysRoleService;
    @Autowired private SysMessageService sysMessageService;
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
        return "CS" + System.currentTimeMillis() + SEQ.incrementAndGet();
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

    /** 建教师账号（角色 + 身份 + 学院归属），返回 userId */
    private Long createAccount(String roleCode, Integer userType, Long collegeId) {
        loginDean();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername("utc" + uniqueNo());
        reg.setPassword("123456");
        reg.setRealName("危机测试教师");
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
        sc.setName("危机测试学生");
        sc.setGender(1);
        sc.setClassId(classId);
        sc.setEnrollYear("2025");
        return stuStudentService.create(sc);
    }

    /** 上报入参快捷构造 */
    private CrisisIncidentCreate reportDto(String title, int level, Long studentId) {
        CrisisIncidentCreate d = new CrisisIncidentCreate();
        d.setIncidentType(2);
        d.setIncidentLevel(level);
        d.setTitle(title);
        d.setOccurTime(LocalDateTime.now().minusHours(2));
        d.setLocation("测试地点");
        d.setDescription("测试事件描述");
        d.setInvolveStudentIds(studentId == null ? null : String.valueOf(studentId));
        return d;
    }

    private CrisisIncidentQuery pageQuery() {
        CrisisIncidentQuery q = new CrisisIncidentQuery();
        q.setPageNum(1);
        q.setPageSize(50);
        return q;
    }

    // ===== 一、列表与详情 =====

    @Test
    @DisplayName("事件分页-种子可见且文案翻译正确（dean 本院）")
    void incidentPage_shouldTranslateTexts() {
        PageResult<CrisisIncidentVO> page = crisisService.incidentPage(pageQuery());

        assertThat(page.getTotal()).isGreaterThanOrEqualTo(2);   // 种子 2 条（学院 1）
        CrisisIncidentVO first = page.getRecords().get(0);
        assertThat(first.getIncidentTypeText()).isNotBlank();
        assertThat(first.getIncidentLevelText()).isNotBlank();
        assertThat(first.getStatusText()).isNotBlank();
        assertThat(first.getIncidentNo()).startsWith("CJ");
    }

    @Test
    @DisplayName("事件详情-带出处置时间线与总结（未复盘时 summary 为 null）")
    void incidentDetail_shouldCarryTimeline() {
        CrisisIncidentDetailVO detail = crisisService.incidentDetail(1L);

        assertThat(detail.getIncidentNo()).isEqualTo("CJ20260901001");
        assertThat(detail.getStudentName()).isNotBlank();
        assertThat(detail.getActions()).hasSizeGreaterThanOrEqualTo(2);   // 种子 2 条处置记录
        assertThat(detail.getActions().get(0).getExecutorName()).isNotBlank();
        assertThat(detail.getSummary()).isNull();                          // 种子事件未复盘
    }

    @Test
    @DisplayName("涉及学生-详情返回姓名/班级/学号；未选学生上报 400")
    void incidentDetail_shouldReturnInvolvedStudents_andRejectEmpty() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        Long studentId = createStudent(1L);
        StpUtil.login(counselorId);

        Long id = crisisService.incidentReport(reportDto("UT涉及学生" + uniqueNo(), 1, studentId));
        CrisisIncidentDetailVO detail = crisisService.incidentDetail(id);
        assertThat(detail.getInvolveStudents()).hasSize(1);
        assertThat(detail.getInvolveStudents().get(0).getName()).isNotBlank();
        assertThat(detail.getInvolveStudents().get(0).getStudentNo()).isNotBlank();
        assertThat(detail.getInvolveStudents().get(0).getClassName()).isNotBlank();

        // 未选择任何涉及学生 → 400（学院无法绑定）
        BusinessException empty = assertThrows(BusinessException.class,
                () -> crisisService.incidentReport(reportDto("UT无学生" + uniqueNo(), 1, null)));
        assertThat(empty.getMessage()).contains("至少选择一名涉及学生");
    }

    // ===== 二、上报即存 + 分级即时通知 =====

    @Test
    @DisplayName("上报即存-状态为待处置、编号自动生成、可查回")
    void incidentReport_shouldSaveImmediatelyWithGeneratedNo() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        Long studentId = createStudent(1L);
        StpUtil.login(counselorId);

        Long id = crisisService.incidentReport(reportDto("UT上报即存" + uniqueNo(), 1, studentId));

        var saved = crisisIncidentMapper.findById(id);
        assertThat(saved.getStatus()).isEqualTo(CrisisStatus.PENDING.getCode());
        assertThat(saved.getIncidentNo()).startsWith("CJ");
        assertThat(saved.getIncidentNo()).hasSize(13);          // CJ + 8 位日期 + 3 位流水
        assertThat(saved.getReporterId()).isEqualTo(counselorId);
        assertThat(saved.getReportTime()).isNotNull();
        // 事件所属学院由涉及学生绑定，不再依赖主责学生
        assertThat(saved.getCollegeId()).isEqualTo(1L);
        assertThat(saved.getClassId()).isEqualTo(1L);
        assertThat(saved.getInvolveStudentIds()).isEqualTo(String.valueOf(studentId));
    }

    @Test
    @DisplayName("上报附件-元数据落库并在详情返回；非法地址 400")
    void incidentReport_shouldSaveAttachmentsAndRejectUnsafeUrl() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        Long studentId = createStudent(1L);
        StpUtil.login(counselorId);

        CrisisAttachmentInput attachment = new CrisisAttachmentInput();
        attachment.setName("现场照片.png");
        attachment.setUrl("/api-dev/file/view/2026/10/" + uniqueNo() + ".png");
        attachment.setSize(2048L);
        CrisisIncidentCreate dto = reportDto("UT上报附件" + uniqueNo(), 1, studentId);
        dto.setAttachments(List.of(attachment));

        Long id = crisisService.incidentReport(dto);
        CrisisIncidentDetailVO detail = crisisService.incidentDetail(id);
        assertThat(detail.getAttachments()).hasSize(1);
        assertThat(detail.getAttachments().get(0).getName()).isEqualTo("现场照片.png");
        assertThat(detail.getAttachments().get(0).getUrl()).isEqualTo(attachment.getUrl());
        assertThat(detail.getAttachments().get(0).getSize()).isEqualTo(2048L);

        CrisisAttachmentInput unsafe = new CrisisAttachmentInput();
        unsafe.setName("恶意脚本.js");
        unsafe.setUrl("javascript:alert(1)");
        CrisisIncidentCreate bad = reportDto("UT非法附件" + uniqueNo(), 1, studentId);
        bad.setAttachments(List.of(unsafe));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> crisisService.incidentReport(bad));
        assertThat(ex.getMessage()).contains("附件地址不合法");
    }

    @Test
    @DisplayName("分级通知-重大事件通知管理员；一般事件不通知")
    void incidentReport_shouldNotifyOnlyForMajorLevel() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        Long studentId = createStudent(1L);

        // 一般事件：不通知
        StpUtil.login(counselorId);
        String generalTitle = "UT一般事件" + uniqueNo();
        crisisService.incidentReport(reportDto(generalTitle, 1, studentId));
        loginAdmin();
        assertThat(messagesOfAdmin()).noneMatch(m -> m.getContent() != null && m.getContent().contains(generalTitle));

        // 重大事件：通知管理员
        StpUtil.login(counselorId);
        String majorTitle = "UT重大事件" + uniqueNo();
        crisisService.incidentReport(reportDto(majorTitle, CrisisLevel.MAJOR.getCode(), studentId));
        loginAdmin();
        assertThat(messagesOfAdmin()).anyMatch(m -> m.getContent() != null && m.getContent().contains(majorTitle));
    }

    /** 当前登录人（admin）的消息列表 */
    private List<SysMessage> messagesOfAdmin() {
        return sysMessageService.myPage(1, 100, null).getRecords();
    }

    // ===== 三、状态机与时间线 =====

    @Test
    @DisplayName("状态机-添加处置记录自动转处置中；标记已处置写结论；复盘进终态")
    void stateMachine_shouldFlowThroughFourStates() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        Long studentId = createStudent(1L);
        StpUtil.login(counselorId);
        Long id = crisisService.incidentReport(reportDto("UT状态机" + uniqueNo(), 2, studentId));
        assertThat(crisisIncidentMapper.findById(id).getStatus()).isEqualTo(CrisisStatus.PENDING.getCode());

        // 添加处置记录 → 自动 待处置 → 处置中
        CrisisActionCreate action = new CrisisActionCreate();
        action.setIncidentId(id);
        action.setActionTime(LocalDateTime.now());
        action.setMeasure("第一时间到场处置");
        action.setEffect("现场稳定");
        Long actionId = crisisService.actionAdd(action);
        assertThat(actionId).isNotNull();
        assertThat(crisisIncidentMapper.findById(id).getStatus()).isEqualTo(CrisisStatus.HANDLING.getCode());

        // 标记已处置 → 已处置 + 结论落库
        CrisisFinishCreate finish = new CrisisFinishCreate();
        finish.setConclusion("事件已妥善处置，学生情绪稳定");
        crisisService.incidentFinish(id, finish);
        var handled = crisisIncidentMapper.findById(id);
        assertThat(handled.getStatus()).isEqualTo(CrisisStatus.HANDLED.getCode());
        assertThat(handled.getConclusion()).contains("妥善处置");

        // 已处置后不能再追加处置记录（时间线 append-only 的边界）
        BusinessException closed = assertThrows(BusinessException.class,
                () -> crisisService.actionAdd(action));
        assertThat(closed.getMessage()).contains("不能再追加处置记录");

        // 提交总结 → 已复盘（终态）；总结复盘权限属书记/院长线
        loginDean();
        CrisisSummaryCreate summary = new CrisisSummaryCreate();
        summary.setIncidentId(id);
        summary.setCauseAnalysis("原因分析");
        summary.setHandlingProcess("处置经过");
        summary.setLesson("经验教训");
        summary.setImprovement("改进措施");
        Long summaryId = crisisService.summarySubmit(summary);
        assertThat(summaryId).isNotNull();
        assertThat(crisisIncidentMapper.findById(id).getStatus()).isEqualTo(CrisisStatus.REVIEWED.getCode());

        // 终态不可再流转
        loginDean();
        BusinessException done = assertThrows(BusinessException.class,
                () -> crisisService.incidentFinish(id, finish));
        assertThat(done.getMessage()).contains("只有处置中的事件");
    }

    @Test
    @DisplayName("越级流转-未处置就复盘被拦截")
    void summarySubmit_shouldRejectBeforeHandled() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        Long studentId = createStudent(1L);
        StpUtil.login(counselorId);
        Long id = crisisService.incidentReport(reportDto("UT越级复盘" + uniqueNo(), 2, studentId));

        loginDean();
        CrisisSummaryCreate summary = new CrisisSummaryCreate();
        summary.setIncidentId(id);
        summary.setCauseAnalysis("过早复盘");
        BusinessException ex = assertThrows(BusinessException.class,
                () -> crisisService.summarySubmit(summary));
        assertThat(ex.getMessage()).contains("只有已处置的事件可以复盘");
    }

    @Test
    @DisplayName("总结 upsert-同一事件重复提交只保留一行（覆盖）")
    void summarySubmit_shouldUpsertNotDuplicate() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        Long studentId = createStudent(1L);
        StpUtil.login(counselorId);
        Long id = crisisService.incidentReport(reportDto("UT复盘覆盖" + uniqueNo(), 2, studentId));
        CrisisActionCreate action = new CrisisActionCreate();
        action.setIncidentId(id);
        action.setActionTime(LocalDateTime.now());
        action.setMeasure("先处置");
        crisisService.actionAdd(action);
        CrisisFinishCreate finish = new CrisisFinishCreate();
        finish.setConclusion("已处置");
        crisisService.incidentFinish(id, finish);

        // 第一次复盘
        loginDean();
        CrisisSummaryCreate first = new CrisisSummaryCreate();
        first.setIncidentId(id);
        first.setCauseAnalysis("第一版原因");
        Long sid1 = crisisService.summarySubmit(first);
        // 第二次复盘（覆盖）——事件已复盘，仍允许修改复盘内容
        CrisisSummaryCreate second = new CrisisSummaryCreate();
        second.setIncidentId(id);
        second.setCauseAnalysis("第二版原因");
        Long sid2 = crisisService.summarySubmit(second);

        assertThat(sid2).isEqualTo(sid1);                                    // 同一行
        assertThat(crisisSummaryMapper.findByIncidentId(id).getCauseAnalysis()).isEqualTo("第二版原因");
        assertThat(crisisActionMapper.countByIncidentId(id)).isEqualTo(1);    // 记录数不受影响
    }

    // ===== 四、数据范围与不可见性 =====

    @Test
    @DisplayName("数据范围-未带班辅导员看不到任何事件")
    void incidentPage_shouldReturnEmptyForCounselorWithoutClass() {
        Long counselorId = createAccount("counselor", 1, 1L);   // 不挂班级
        StpUtil.login(counselorId);

        assertThat(crisisService.incidentPage(pageQuery()).getTotal()).isZero();
    }

    @Test
    @DisplayName("数据范围-学生完全不可见（列表 0 条 + 详情 403）")
    void student_shouldHaveNoAccessAtAll() {
        Long studentId = createStudent(1L);
        Long studentUserId = jdbcTemplate.queryForObject(
                "SELECT user_id FROM stu_student WHERE id = ?", Long.class, studentId);
        StpUtil.login(studentUserId);

        assertThat(crisisService.incidentPage(pageQuery()).getTotal()).isZero();
        BusinessException ex = assertThrows(BusinessException.class,
                () -> crisisService.incidentDetail(1L));
        assertThat(ex.getErrorCode()).isEqualTo(com.kk.stumanager.common.result.ErrorCode.NOT_FOUND);
        assertThat(ex.getMessage()).contains("事件不存在");
    }

    @Test
    @DisplayName("数据范围-辅导员只能看本班事件")
    void incidentPage_shouldScopeByCounselorClass() {
        // 种子事件都在班级 1：挂班 1 的辅导员能看，挂班 2 的看不到
        Long counselor1 = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselor1, 1L);
        StpUtil.login(counselor1);
        assertThat(crisisService.incidentPage(pageQuery()).getTotal()).isGreaterThanOrEqualTo(2);

        Long counselor2 = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselor2, 2L);   // 挂到别的班
        StpUtil.login(counselor2);
        assertThat(crisisService.incidentPage(pageQuery()).getTotal()).isZero();
    }

    // ===== 五、统计 =====

    @Test
    @DisplayName("统计-总数与类型/等级/学院三个维度分组")
    void stats_shouldGroupByThreeDimensions() {
        CrisisStatsVO stats = crisisService.stats(pageQuery());

        assertThat(stats.getTotal()).isGreaterThanOrEqualTo(2);
        assertThat(stats.getByType()).isNotEmpty();
        assertThat(stats.getByType()).allSatisfy(item -> {
            assertThat(item.getCode()).isNotBlank();
            assertThat(item.getName()).isNotBlank();
            assertThat(item.getCount()).isPositive();
        });
        assertThat(stats.getByLevel()).isNotEmpty();
        assertThat(stats.getByCollege()).isNotEmpty();
        // 等级分组的 name 应能翻译成中文（1一般 2较大 3重大 4特别重大）
        assertThat(stats.getByLevel()).anyMatch(i -> "较大".equals(i.getName()));
    }
}
