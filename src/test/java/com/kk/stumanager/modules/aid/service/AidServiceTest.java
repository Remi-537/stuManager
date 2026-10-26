package com.kk.stumanager.modules.aid.service;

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
import com.kk.stumanager.modules.aid.dto.AidApplicationCreate;
import com.kk.stumanager.modules.aid.dto.AidApplicationQuery;
import com.kk.stumanager.modules.aid.dto.AidAttachmentInput;
import com.kk.stumanager.modules.aid.dto.AidDifficultyApplyCreate;
import com.kk.stumanager.modules.aid.dto.AidDifficultyApplyQuery;
import com.kk.stumanager.modules.aid.dto.AidFundItemCreate;
import com.kk.stumanager.modules.aid.dto.AidReviewCreate;
import com.kk.stumanager.modules.aid.entity.AidApplication;
import com.kk.stumanager.modules.aid.entity.AidApplicationStatus;
import com.kk.stumanager.modules.aid.entity.AidDifficultyApply;
import com.kk.stumanager.modules.aid.entity.AidDifficultyStatus;
import com.kk.stumanager.modules.aid.entity.AidFundItem;
import com.kk.stumanager.modules.aid.entity.AidFundStatus;
import com.kk.stumanager.modules.aid.entity.AidReview;
import com.kk.stumanager.modules.aid.mapper.AidApplicationMapper;
import com.kk.stumanager.modules.aid.mapper.AidDifficultyApplyMapper;
import com.kk.stumanager.modules.aid.mapper.AidFundItemMapper;
import com.kk.stumanager.modules.aid.mapper.AidReviewMapper;
import com.kk.stumanager.modules.aid.vo.AidDifficultyApplyVO;
import com.kk.stumanager.modules.student.dto.EduClassCreate;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.service.EduClassService;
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
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 资助工作服务测试（第 22 课 · 批次 1）。
 *
 * 覆盖第 16~17 课知识点 + 第 21~22 课权限整改语义：
 * ① 项目状态机：草稿 → 报名中 → 评审中 → 已结束（单向线性，转移表是唯一权威）；
 * ② 角色闸：项目 CRUD 仅 dean（admin 不参与业务，secretary 也不行）；
 * ③ 困难认定：学生申请 → 班级评议 → 学院审核（通过回填等级，缺等级 400）；
 * ④ 资格五道校验：项目报名中 / 窗口期 / 困难等级 / 同项目去重 /（快照断言）；
 * ⑤ 单级审核 + 名额校验（第 68 课）：拥有 aid:review:add 的教师一次审定即到终态；
 *    通过数 ≥ 名额时拦截"名额已满"；
 * ⑥ 数据范围（第 22 课新语义）：dean/书记本院、辅导员本班、自定义审核老师本院、学生本人；
 *    dean 功能上兜底放行（任何级别都能评），但数据同样以本院为界。
 */
@SpringBootTest
@Transactional
@DisplayName("资助工作服务测试")
class AidServiceTest {

    @Autowired private AidService aidService;
    @Autowired private AidFundItemMapper aidFundItemMapper;
    @Autowired private AidDifficultyApplyMapper aidDifficultyApplyMapper;
    @Autowired private AidApplicationMapper aidApplicationMapper;
    @Autowired private AidReviewMapper aidReviewMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private EduClassService eduClassService;
    @Autowired private SysUserService sysUserService;
    @Autowired private SysRoleService sysRoleService;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        // Sa-Token 依赖 Web 请求上下文，纯 Service 测试没有请求——
        // 用官方 mock 手动初始化上下文（同款套路见 LeaveApproveServiceTest）
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        // 默认以院长（dean，计算机学院 1）身份跑——项目 CRUD/三级评审都要他；
        // 角色范围的用例内部自行切换登录态
        loginDean();
    }

    /** 切回院长登录态（dean 种子用户归属计算机学院 1——lesson21） */
    private void loginDean() {
        StpUtil.login(sysUserService.findByUsername("dean").getId());
    }

    @AfterEach
    void logoutAndClearContext() {
        StpUtil.logout();
        SaHolder.getContext().clearContext();
    }

    /** 最小可用的响应 mock（Cookie 写入等操作全部空实现，够 Sa-Token 内部调用即可） */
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

    /** 建档前切回 dean（写路径数据权限=本院），建完切到新学生（默认进种子班级 1=计算机学院） */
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

    /** 按编码找角色 ID */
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

    /** 把种子班级 1（SE2401，计算机学院）的辅导员换成指定用户 */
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

    /** 项目入参快捷构造（窗口默认 当前-5天 ~ 当前+5天） */
    private AidFundItemCreate fundItemDto(String name, int quota, String difficultyLevel, BigDecimal amount) {
        AidFundItemCreate d = new AidFundItemCreate();
        d.setItemName(name);
        d.setFundType("grant_first");
        d.setAcademicYear("2025-2026");
        d.setQuota(quota);
        d.setAmount(amount);
        d.setDifficultyLevel(difficultyLevel);
        d.setStartDate(LocalDate.now().minusDays(5));
        d.setEndDate(LocalDate.now().plusDays(5));
        d.setRemark("测试项目");
        return d;
    }

    /** 评审入参快捷构造（lvl 仅困难认定学院通过时用） */
    private AidReviewCreate reviewDto(String bizType, Long bizId, int level, int result, String lvl) {
        AidReviewCreate d = new AidReviewCreate();
        d.setBizType(bizType);
        d.setBizId(bizId);
        d.setReviewLevel(level);
        d.setResult(result);
        d.setLevel(lvl);
        d.setOpinion("测试意见");
        return d;
    }

    /** 直造一条"已认定"记录（测试资格前置：insert 恒为待评议，再 updateResult 回填） */
    private void seedPassedDifficulty(Long studentId, String level) {
        AidDifficultyApply d = new AidDifficultyApply();
        d.setStudentId(studentId);
        d.setReason("测试认定");
        d.setCreateTime(LocalDateTime.now());
        aidDifficultyApplyMapper.insert(d);
        // 第 36 课：updateResult 现在带 fromStatus 做 CAS（insert 后恒为"待评议"=0）
        aidDifficultyApplyMapper.updateResult(d.getId(), level,
                AidDifficultyStatus.PASSED.getCode(), "测试认定通过",
                AidDifficultyStatus.PENDING_CLASS.getCode());
    }

    // ===== 一、项目状态机 + 角色闸 =====

    @Test
    @DisplayName("项目-dean创建为草稿，字段落库")
    void createFundItem_byDean_shouldCreateDraft() {
        Long id = aidService.createFundItem(fundItemDto("国家助学金一等", 10, null, new BigDecimal("1000.50")));

        assertThat(id).isNotNull();
        AidFundItem item = aidFundItemMapper.findById(id);
        assertThat(item).isNotNull();
        assertThat(item.getStatus()).isEqualTo(AidFundStatus.DRAFT.getCode());   // 新建=草稿
        assertThat(item.getItemName()).isEqualTo("国家助学金一等");
        assertThat(item.getQuota()).isEqualTo(10);
        assertThat(item.getAmount()).isEqualByComparingTo("1000.50");            // 精确金额用 compareTo
    }

    @Test
    @DisplayName("项目-无权限账号创建403；截止早于开始400")
    void createFundItem_byNonDeanOrBadDate_shouldThrow() {
        // 第 68 课起项目创建改为权限闸：学生管理员没有 aid:fund:add → 403
        Long stuadminId = createAccount("student_admin", 1, 1L);
        StpUtil.login(stuadminId);
        BusinessException ex1 = assertThrows(BusinessException.class,
                () -> aidService.createFundItem(fundItemDto("学生管理员建项目", 1, null, new BigDecimal("100"))));
        assertThat(ex1.getMessage()).contains("无创建奖助学金项目权限");

        // dean 建，但日期先后不合法 → 400
        loginDean();
        AidFundItemCreate bad = fundItemDto("日期倒挂", 1, null, new BigDecimal("100"));
        bad.setStartDate(LocalDate.now().plusDays(5));
        bad.setEndDate(LocalDate.now().plusDays(1));
        BusinessException ex2 = assertThrows(BusinessException.class, () -> aidService.createFundItem(bad));
        assertThat(ex2.getMessage()).contains("不能早于开始日期");
    }

    @Test
    @DisplayName("项目-仅草稿可编辑")
    void updateFundItem_onlyDraftEditable() {
        Long id = aidService.createFundItem(fundItemDto("可编辑项目", 5, null, new BigDecimal("500")));
        // 草稿可改
        AidFundItemCreate upd = fundItemDto("改名后的项目", 8, null, new BigDecimal("600"));
        aidService.updateFundItem(id, upd);
        assertThat(aidFundItemMapper.findById(id).getItemName()).isEqualTo("改名后的项目");
        // 发布后不可改（报名中的项目改金额/名额会让已申请学生吃亏）
        aidService.publishFundItem(id);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> aidService.updateFundItem(id, upd));
        assertThat(ex.getMessage()).contains("草稿");
    }

    @Test
    @DisplayName("项目-状态机全链路：草稿→报名中→评审中→已结束")
    void fundLifecycle_publish_startReview_finish() {
        AidFundItemCreate dto = fundItemDto("全链路项目", 3, null, new BigDecimal("300"));
        dto.setStartDate(LocalDate.now().minusDays(10));
        dto.setEndDate(LocalDate.now().minusDays(1));   // 截止日已过才能开始评审
        Long id = aidService.createFundItem(dto);

        aidService.publishFundItem(id);     // 草稿 → 报名中
        assertThat(aidFundItemMapper.findById(id).getStatus()).isEqualTo(AidFundStatus.OPEN.getCode());
        aidService.startReview(id);         // 报名中 → 评审中
        assertThat(aidFundItemMapper.findById(id).getStatus()).isEqualTo(AidFundStatus.REVIEWING.getCode());
        aidService.finishFundItem(id);      // 评审中 → 已结束
        assertThat(aidFundItemMapper.findById(id).getStatus()).isEqualTo(AidFundStatus.FINISHED.getCode());
    }

    @Test
    @DisplayName("项目-截止日未到不能开始评审")
    void startReview_beforeDeadline_shouldThrow() {
        Long id = aidService.createFundItem(fundItemDto("未截止项目", 3, null, new BigDecimal("300")));
        aidService.publishFundItem(id);
        BusinessException ex = assertThrows(BusinessException.class, () -> aidService.startReview(id));
        assertThat(ex.getMessage()).contains("尚未截止");
    }

    @Test
    @DisplayName("项目-有人申请过禁止删除（引用保护）")
    void deleteFundItem_referencedByApplication_shouldThrow() {
        // 无引用的草稿可删（软删，findById 即不可见）
        Long draftId = aidService.createFundItem(fundItemDto("空项目", 3, null, new BigDecimal("300")));
        aidService.deleteFundItem(draftId);
        assertThat(aidFundItemMapper.findById(draftId)).isNull();

        // 有人申请过的项目删除 → 400（防孤儿申请）
        Long id = aidService.createFundItem(fundItemDto("被申请项目", 3, null, new BigDecimal("300")));
        aidService.publishFundItem(id);
        StudentPair s = createStudent(1L);
        AidApplicationCreate app = new AidApplicationCreate();
        app.setFundItemId(id);
        app.setReason("测试申请");
        aidService.applyAid(app);

        loginDean();
        BusinessException ex = assertThrows(BusinessException.class, () -> aidService.deleteFundItem(id));
        assertThat(ex.getMessage()).contains("禁止删除");
    }

    // ===== 二、困难认定（申请 + 两级评审） =====

    @Test
    @DisplayName("认定-学生提交成功；进行中重复提400；非学生403")
    void applyDifficulty_byStudent_duplicateAndNonStudent() {
        StudentPair s = createStudent(1L);
        AidDifficultyApplyCreate dto = new AidDifficultyApplyCreate();
        dto.setReason("家庭困难");

        Long id = aidService.applyDifficulty(dto);
        assertThat(id).isNotNull();
        assertThat(aidDifficultyApplyMapper.findById(id).getStatus())
                .isEqualTo(AidDifficultyStatus.PENDING_CLASS.getCode());   // 初始=待评议

        // 有进行中的（0待评议/1待学院）再提 → 400
        BusinessException dup = assertThrows(BusinessException.class,
                () -> aidService.applyDifficulty(dto));
        assertThat(dup.getMessage()).contains("进行中");

        // dean 无学生档案 → 403（第 22 课新语义：院长业务权限最大但也不能替学生申请）
        loginDean();
        BusinessException notStudent = assertThrows(BusinessException.class,
                () -> aidService.applyDifficulty(dto));
        assertThat(notStudent.getMessage()).contains("仅学生");
    }

    @Test
    @DisplayName("评审-级别匹配：书记不能做一级班级评议")
    void review_levelMismatch_shouldThrow403() {
        StudentPair s = createStudent(1L);
        AidDifficultyApplyCreate dto = new AidDifficultyApplyCreate();
        dto.setReason("家庭困难");
        Long applyId = aidService.applyDifficulty(dto);

        Long secretaryId = createAccount("secretary", 1, 1L);
        StpUtil.login(secretaryId);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> aidService.review(reviewDto("difficulty", applyId, 1, 1, null)));   // 一级=辅导员
        assertThat(ex.getMessage()).contains("辅导员");
    }

    @Test
    @DisplayName("认定-两级通过：等级回填+评审留痕2行")
    void reviewDifficulty_twoLevelsPass() {
        StudentPair s = createStudent(1L);
        AidDifficultyApplyCreate dto = new AidDifficultyApplyCreate();
        dto.setReason("家庭困难");
        Long applyId = aidService.applyDifficulty(dto);

        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        Long secretaryId = createAccount("secretary", 1, 1L);

        // 一级班级评议（辅导员）→ 待学院审核
        StpUtil.login(counselorId);
        aidService.review(reviewDto("difficulty", applyId, 1, 1, null));
        assertThat(aidDifficultyApplyMapper.findById(applyId).getStatus())
                .isEqualTo(AidDifficultyStatus.PENDING_COLLEGE.getCode());

        // 二级学院审核（书记，带等级）→ 已认定 + 等级回填
        StpUtil.login(secretaryId);
        aidService.review(reviewDto("difficulty", applyId, 2, 1, "general"));
        AidDifficultyApply passed = aidDifficultyApplyMapper.findById(applyId);
        assertThat(passed.getStatus()).isEqualTo(AidDifficultyStatus.PASSED.getCode());
        assertThat(passed.getLevel()).isEqualTo("general");
        assertThat(passed.getRemark()).isEqualTo("测试意见");

        // 评审留痕：只增不改，两级各一行
        List<AidReview> reviews = aidReviewMapper.findByBiz("difficulty", applyId);
        assertThat(reviews).hasSize(2);
        assertThat(reviews.get(0).getReviewerId()).isEqualTo(counselorId);
        assertThat(reviews.get(1).getReviewerId()).isEqualTo(secretaryId);
    }

    @Test
    @DisplayName("认定-学院通过必须指定等级")
    void reviewDifficulty_collegePassWithoutLevel_shouldThrow() {
        StudentPair s = createStudent(1L);
        AidDifficultyApplyCreate dto = new AidDifficultyApplyCreate();
        dto.setReason("家庭困难");
        Long applyId = aidService.applyDifficulty(dto);

        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        Long secretaryId = createAccount("secretary", 1, 1L);

        StpUtil.login(counselorId);
        aidService.review(reviewDto("difficulty", applyId, 1, 1, null));
        StpUtil.login(secretaryId);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> aidService.review(reviewDto("difficulty", applyId, 2, 1, null)));   // 不带等级
        assertThat(ex.getMessage()).contains("必须指定困难等级");
        // 状态未变——仍待学院审核
        assertThat(aidDifficultyApplyMapper.findById(applyId).getStatus())
                .isEqualTo(AidDifficultyStatus.PENDING_COLLEGE.getCode());
    }

    @Test
    @DisplayName("评审-dean功能兜底：可直接做任意级别（数据范围仍限本院）")
    void review_deanFallbackAnyLevel() {
        StudentPair s = createStudent(1L);
        AidDifficultyApplyCreate dto = new AidDifficultyApplyCreate();
        dto.setReason("家庭困难");
        Long applyId = aidService.applyDifficulty(dto);

        // 院长直接做一级班级评议——requireRole 对 dean 恒放行
        loginDean();
        aidService.review(reviewDto("difficulty", applyId, 1, 1, null));
        assertThat(aidDifficultyApplyMapper.findById(applyId).getStatus())
                .isEqualTo(AidDifficultyStatus.PENDING_COLLEGE.getCode());
    }

    // ===== 三、资助申请（资格五道校验 + 快照） =====

    @Test
    @DisplayName("申请-成功带快照；草稿项目400；同项目重复400")
    void applyAid_successWithSnapshot_draftRejected_duplicateRejected() {
        StudentPair s = createStudent(1L);
        seedPassedDifficulty(s.studentId(), "special");

        // 项目创建/发布是 dean 的活——先切回 dean，再切回学生申请
        loginDean();
        Long itemId = aidService.createFundItem(
                fundItemDto("要求特别困难的项目", 5, "special", new BigDecimal("1000.50")));
        aidService.publishFundItem(itemId);
        StpUtil.login(s.userId());

        AidApplicationCreate app = new AidApplicationCreate();
        app.setFundItemId(itemId);
        app.setReason("申请资助");
        Long appId = aidService.applyAid(app);

        // 两个快照：金额与困难等级提交时定格，不随源数据漂移
        AidApplication row = aidApplicationMapper.findById(appId);
        assertThat(row.getAmount()).isEqualByComparingTo("1000.50");
        assertThat(row.getDifficultyLevel()).isEqualTo("special");
        assertThat(row.getStatus()).isEqualTo(AidApplicationStatus.PENDING_CLASS.getCode());

        // 同项目重复申请 → 400
        BusinessException dup = assertThrows(BusinessException.class, () -> aidService.applyAid(app));
        assertThat(dup.getMessage()).contains("重复申请");

        // 草稿项目（未发布）→ 400
        loginDean();
        Long draftId = aidService.createFundItem(fundItemDto("草稿", 5, null, new BigDecimal("100")));
        createStudent(1L);   // 重新以学生身份
        AidApplicationCreate toDraft = new AidApplicationCreate();
        toDraft.setFundItemId(draftId);
        toDraft.setReason("申请草稿项目");
        BusinessException notOpen = assertThrows(BusinessException.class, () -> aidService.applyAid(toDraft));
        assertThat(notOpen.getMessage()).contains("不在报名中");
    }

    @Test
    @DisplayName("申请-附件入库并在分页中回显；非法附件地址400")
    void applyAid_attachments_roundTrip_andInvalidUrl() {
        StudentPair s = createStudent(1L);
        loginDean();
        Long itemId = aidService.createFundItem(fundItemDto("带附件项目", 5, null, new BigDecimal("500")));
        aidService.publishFundItem(itemId);
        StpUtil.login(s.userId());

        AidAttachmentInput file = new AidAttachmentInput();
        file.setName("家庭困难证明.pdf");
        file.setUrl("https://example.com/proof.pdf");
        file.setSize(2048L);
        AidApplicationCreate app = new AidApplicationCreate();
        app.setFundItemId(itemId);
        app.setReason("附材料申请");
        app.setAttachments(List.of(file));
        Long appId = aidService.applyAid(app);

        // 入库 JSON 含文件名；分页 VO 回显附件（老师详情页的数据来源）
        assertThat(aidApplicationMapper.findById(appId).getAttachmentJson()).contains("家庭困难证明.pdf");
        AidApplicationQuery q = new AidApplicationQuery();
        q.setPageNum(1);
        q.setPageSize(100);
        PageResult<com.kk.stumanager.modules.aid.vo.AidApplicationVO> page = aidService.aidPage(q);
        assertThat(page.getRecords()).anyMatch(vo -> vo.getId().equals(appId)
                && vo.getAttachments() != null
                && vo.getAttachments().size() == 1
                && "https://example.com/proof.pdf".equals(vo.getAttachments().get(0).getUrl()));

        // 非上传接口产出的地址（javascript:）一律 400
        StudentPair s2 = createStudent(1L);
        AidAttachmentInput bad = new AidAttachmentInput();
        bad.setName("x");
        bad.setUrl("javascript:alert(1)");
        AidApplicationCreate badApp = new AidApplicationCreate();
        badApp.setFundItemId(itemId);
        badApp.setReason("非法附件");
        badApp.setAttachments(List.of(bad));
        BusinessException ex = assertThrows(BusinessException.class, () -> aidService.applyAid(badApp));
        assertThat(ex.getMessage()).contains("附件地址不合法");
    }

    @Test
    @DisplayName("申请-等级不满足400；窗口未开始400")
    void applyAid_levelNotEnough_notStarted() {
        // 等级不够：认定 general < 项目要求 special → 400
        StudentPair s1 = createStudent(1L);
        seedPassedDifficulty(s1.studentId(), "general");
        loginDean();
        Long itemId = aidService.createFundItem(
                fundItemDto("高门槛项目", 5, "special", new BigDecimal("800")));
        aidService.publishFundItem(itemId);
        StpUtil.login(s1.userId());
        AidApplicationCreate app = new AidApplicationCreate();
        app.setFundItemId(itemId);
        app.setReason("申请");
        BusinessException level = assertThrows(BusinessException.class, () -> aidService.applyAid(app));
        assertThat(level.getMessage()).contains("困难等级不满足");

        // 窗口未开始：开始日期在未来 → 400（建项目同样要先切回 dean）
        loginDean();
        AidFundItemCreate future = fundItemDto("未来项目", 5, null, new BigDecimal("800"));
        future.setStartDate(LocalDate.now().plusDays(2));
        future.setEndDate(LocalDate.now().plusDays(9));
        Long futureId = aidService.createFundItem(future);
        aidService.publishFundItem(futureId);
        createStudent(1L);
        AidApplicationCreate app2 = new AidApplicationCreate();
        app2.setFundItemId(futureId);
        app2.setReason("申请未来项目");
        BusinessException notStarted = assertThrows(BusinessException.class, () -> aidService.applyAid(app2));
        assertThat(notStarted.getMessage()).contains("尚未开始");
    }

    // ===== 四、单级审核 + 名额校验（第 68 课） =====

    @Test
    @DisplayName("评审-报名中即可审核（无需等截止）；单级审核到已通过；名额满时拦截")
    void reviewAid_singleLevel_andQuotaExceeded() {
        // 第 68 课：项目保持"报名中"（尚未开始评审）也应能直接审核学生。
        AidFundItemCreate fundDto = fundItemDto("名额1个", 1, null, new BigDecimal("500"));
        fundDto.setEndDate(LocalDate.now());
        Long itemId = aidService.createFundItem(fundDto);
        aidService.publishFundItem(itemId);

        // 辅导员拥有 aid:review:add（菜单 55），单级审核即可审定
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);

        StudentPair a = createStudent(1L);
        AidApplicationCreate appA = new AidApplicationCreate();
        appA.setFundItemId(itemId);
        appA.setReason("学生A申请");
        Long appIdA = aidService.applyAid(appA);
        StudentPair b = createStudent(1L);
        AidApplicationCreate appB = new AidApplicationCreate();
        appB.setFundItemId(itemId);
        appB.setReason("学生B申请");
        Long appIdB = aidService.applyAid(appB);

        // 单级审核：辅导员一次通过 → 已通过（不再经过学院审核/复审）
        StpUtil.login(counselorId);
        aidService.review(reviewDto("aid", appIdA, 1, 1, null));
        assertThat(aidApplicationMapper.findById(appIdA).getStatus())
                .isEqualTo(AidApplicationStatus.APPROVED.getCode());
        // 留痕只增：单级审核一行
        assertThat(aidReviewMapper.findByBiz("aid", appIdA)).hasSize(1);
        // 项目仍处于报名中：审核不改变项目状态
        assertThat(aidFundItemMapper.findById(itemId).getStatus()).isEqualTo(AidFundStatus.OPEN.getCode());

        // B 审核通过时名额已满（quota=1，A 已占）→ 400，状态不变
        BusinessException quota = assertThrows(BusinessException.class,
                () -> aidService.review(reviewDto("aid", appIdB, 1, 1, null)));
        assertThat(quota.getMessage()).contains("名额已满");
        assertThat(aidApplicationMapper.findById(appIdB).getStatus())
                .isEqualTo(AidApplicationStatus.PENDING_CLASS.getCode());
    }

    // ===== 五、数据范围（第 22 课新语义） =====

    @Test
    @DisplayName("数据范围-认定分页：学生只看自己；院长只看本院")
    void difficultyPage_scope() {
        // 本院学生 A（班级 1）申请认定
        StudentPair a = createStudent(1L);
        AidDifficultyApplyCreate dto = new AidDifficultyApplyCreate();
        dto.setReason("本院学生的申请");
        Long applyA = aidService.applyDifficulty(dto);

        // 外院学生 B（班级 4=外国语学院）：由外院书记创建（第 22 课起写范围=本院）
        Long secretary2Id = createAccount("secretary", 1, 2L);
        StpUtil.login(secretary2Id);
        String noB = uniqueNo();
        StuStudentCreate scB = new StuStudentCreate();
        scB.setStudentNo(noB);
        scB.setName("外院学生");
        scB.setGender(2);
        scB.setClassId(4L);
        scB.setEnrollYear("2025");
        stuStudentService.create(scB);
        StpUtil.login(sysUserService.findByUsername(noB).getId());
        dto.setReason("外院学生的申请");
        aidService.applyDifficulty(dto);

        // 学生 A 视角：只有自己的（范围断言，踩坑 #24）
        StpUtil.login(a.userId());
        AidDifficultyApplyQuery q1 = new AidDifficultyApplyQuery();
        q1.setPageNum(1);
        q1.setPageSize(100);
        PageResult<AidDifficultyApplyVO> pageA = aidService.difficultyPage(q1);
        assertThat(pageA.getRecords()).isNotEmpty();
        assertThat(pageA.getRecords()).allMatch(vo -> vo.getStudentId().equals(a.studentId()));

        // 院长（计算机学院 1）视角：本院可见、外院不可见
        loginDean();
        AidDifficultyApplyQuery q2 = new AidDifficultyApplyQuery();
        q2.setPageNum(1);
        q2.setPageSize(100);
        PageResult<AidDifficultyApplyVO> pageDean = aidService.difficultyPage(q2);
        assertThat(pageDean.getRecords())
                .anyMatch(vo -> vo.getStudentId().equals(a.studentId()))
                .noneMatch(vo -> "外院学生".equals(vo.getStudentName()));

        // 本院申请详情仍可读（写路径复核的同源逻辑）
        assertThat(aidDifficultyApplyMapper.findById(applyA)).isNotNull();
    }
}
