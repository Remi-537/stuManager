package com.kk.stumanager.modules.award.service;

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
import com.kk.stumanager.modules.aid.entity.AidDifficultyApply;
import com.kk.stumanager.modules.aid.mapper.AidDifficultyApplyMapper;
import com.kk.stumanager.modules.award.dto.AwardApplicationCreate;
import com.kk.stumanager.modules.award.dto.AwardApplicationQuery;
import com.kk.stumanager.modules.award.dto.AwardItemCreate;
import com.kk.stumanager.modules.award.dto.AwardItemQuery;
import com.kk.stumanager.modules.award.dto.AwardResultQuery;
import com.kk.stumanager.modules.award.dto.AwardReviewCreate;
import com.kk.stumanager.modules.award.entity.AwardApplicationStatus;
import com.kk.stumanager.modules.award.entity.AwardItemStatus;
import com.kk.stumanager.modules.award.entity.AwardResultStatus;
import com.kk.stumanager.modules.award.mapper.AwardApplicationMapper;
import com.kk.stumanager.modules.award.mapper.AwardItemMapper;
import com.kk.stumanager.modules.award.mapper.AwardResultMapper;
import com.kk.stumanager.modules.award.vo.AwardItemVO;
import com.kk.stumanager.modules.award.vo.AwardResultVO;
import com.kk.stumanager.modules.disc.entity.DiscDecision;
import com.kk.stumanager.modules.disc.entity.DiscStatus;
import com.kk.stumanager.modules.disc.mapper.DiscDecisionMapper;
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
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 评奖评优服务测试（第 25 课 · 批次 2；第 44 课项 9 审核简化为单级）。
 *
 * 覆盖本课核心知识点：
 * ① 奖项状态机：草稿→申报→（开始审核）→复审中→公示→结束；跨级流转拦截；公示后不可取消；
 *   单级审核后 1→3 直跳边生效，旧边（1→2、2→3）仅作历史数据兼容；
 * ② 申请资格自动校验：★跨模块三条线（违纪 disc / 困难认定 aid / 综测排名 assess），
 *   三种"不满足"分别报错；重复申请拦截；学生只能为自己申请；窗口期校验；
 * ③ 单级审核（第 44 课项 9）：书记/院长一次审批定结果——通过→复审通过(3) 进候选池、
 *   驳回→复审驳回(4) 终态；入参 reviewLevel 已无效；重复审批被状态机/CAS 拦下 400；
 *   审核均为 dean/secretary 本院（第 43 课收口，业务最高院级）+ 审核记录 append-only；
 * ④ ★名额竞争：候选池按综测总分降序取前 N，落选者自动置"未获奖"，结果表只记获奖者；
 * ⑤ 结果流转：待公示→公示中（写公示期）→已生效（回填发文号）；学生仅见已公示。
 */
@SpringBootTest
@Transactional
@DisplayName("评奖评优服务测试")
class AwardServiceTest {

    @Autowired private AwardService awardService;
    @Autowired private AwardItemMapper awardItemMapper;
    @Autowired private AwardApplicationMapper awardApplicationMapper;
    @Autowired private AwardResultMapper awardResultMapper;
    @Autowired private DiscDecisionMapper discDecisionMapper;
    @Autowired private AidDifficultyApplyMapper aidDifficultyApplyMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private SysUserService sysUserService;
    @Autowired private SysRoleService sysRoleService;

    private static final AtomicInteger SEQ = new AtomicInteger();

    /** 测试专用综测方案 id：结果表无外键约束，直接造结果行即可（不依赖综测模块整条链路） */
    private static final Long FAKE_SCHEME_ID = 999001L;

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        // Sa-Token 依赖 Web 请求上下文，纯 Service 测试用官方 mock 手动初始化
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

    /** 最小可用的响应 mock（Cookie 写入等操作全部空实现） */
    private static class MockSaResponse implements SaResponse {
        @Override public Object getSource() { return null; }
        @Override public SaResponse setStatus(int sc) { return this; }
        @Override public SaResponse setHeader(String name, String value) { return this; }
        @Override public SaResponse addHeader(String name, String value) { return this; }
        @Override public Object redirect(String url) { return null; }
    }

    // ===== 工具方法 =====

    private String uniqueNo() {
        return "AW" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    private void loginDean() {
        StpUtil.login(sysUserService.findByUsername("dean").getId());
    }

    private void loginAdmin() {
        StpUtil.login(sysUserService.findByUsername("admin").getId());
    }

    private record StudentPair(Long userId, Long studentId) {
    }

    /** 建档（dean 建，默认进种子班级 1=计算机学院），返回 (userId, studentId) */
    private StudentPair createStudent(Long classId) {
        loginDean();
        String no = uniqueNo();
        StuStudentCreate sc = new StuStudentCreate();
        sc.setStudentNo(no);
        sc.setName("评奖测试学生");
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

    /** 建教师账号（角色 + 身份 + 学院归属） */
    private Long createAccount(String roleCode, Integer userType, Long collegeId) {
        loginDean();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername("uta" + uniqueNo());
        reg.setPassword("123456");
        reg.setRealName("评奖测试教师");
        Long uid = sysUserService.register(reg);
        SysUserUpdate upd = new SysUserUpdate();
        upd.setUserType(userType);
        if (collegeId != null) upd.setCollegeId(collegeId);
        sysUserService.update(uid, upd);
        if (roleCode != null) sysUserService.assignRoles(uid, List.of(roleId(roleCode)));
        return uid;
    }

    /** 奖项入参快捷构造：默认不要求处分/困难认定，便于单独测试某一条资格线 */
    private AwardItemCreate itemDto(String name, int quota) {
        AwardItemCreate d = new AwardItemCreate();
        d.setItemName(name);
        d.setItemType(1);
        d.setAwardLevel(3);
        d.setAmount(new BigDecimal("1000.00"));
        d.setQuota(quota);
        d.setAcademicYear("2025-2026");
        d.setApplyStart(LocalDate.now().minusDays(1));
        d.setApplyEnd(LocalDate.now().plusDays(10));
        d.setRequireNoDiscipline(0);
        d.setRequireDifficulty(0);
        d.setRemark("测试奖项");
        return d;
    }

    /** 建奖项（dean） */
    private Long createItem(String name, int quota) {
        loginDean();
        return awardService.itemSave(itemDto(name, quota));
    }

    /** 发布奖项（草稿→申报中） */
    private void publishItem(Long itemId) {
        loginDean();
        awardService.itemPublish(itemId);
    }

    /** 申报结束 → 审核阶段（第 44 课项 9 单级：申报中(1) 直达复审中(3)） */
    private void startReview(Long itemId) {
        loginDean();
        awardService.itemStartReview(itemId);
    }

    /** 学生自荐，返回申请 id */
    private Long applySelf(StudentPair student, Long itemId) {
        StpUtil.login(student.userId());
        AwardApplicationCreate d = new AwardApplicationCreate();
        d.setItemId(itemId);
        d.setStudentId(student.studentId());
        d.setApplyType(1);
        d.setReason("测试申请理由");
        return awardService.apply(d);
    }

    /** 单级审批（dean，本院）：一次定结果，不再传 reviewLevel（字段已无效） */
    private void reviewDean(Long applicationId, boolean pass) {
        loginDean();
        doReview(applicationId, pass);
    }

    /** 单级审批（admin 兜底视角） */
    private void reviewAdmin(Long applicationId, boolean pass) {
        loginAdmin();
        doReview(applicationId, pass);
    }

    private void doReview(Long applicationId, boolean pass) {
        AwardReviewCreate d = new AwardReviewCreate();
        d.setApplicationId(applicationId);
        d.setResult(pass ? 1 : 2);
        d.setOpinion("院长/书记审批意见");
        awardService.review(d);
    }

    /** 造一条综测结果（status 显式指定：0 草稿 / 1 已发布） */
    private void insertAssessResult(Long studentId, String total, Integer classRank, Integer collegeRank, int status) {
        // 直接 JDBC 写：Mapper 的 insertBatch 把 status 写死 0，测试需要精确控制发布状态
        jdbcTemplate.update("INSERT INTO assess_result (scheme_id, student_id, total_score, class_rank,"
                        + " college_rank, status, deleted, create_time) VALUES (?,?,?,?,?,?,0,NOW())",
                FAKE_SCHEME_ID, studentId, new BigDecimal(total), classRank, collegeRank, status);
    }

    /** 造一条"未解除且已生效"的处分（status=1；H-01 修正后只有已生效才拦评奖，"决定中"不拦） */
    private void insertActiveDiscipline(Long studentId) {
        DiscDecision d = new DiscDecision();
        d.setCaseId(0L);
        d.setStudentId(studentId);
        d.setDiscLevel(1);
        d.setDecisionNo("UT处分字〔2026〕1号");
        d.setDecisionDate(LocalDate.now().minusDays(3));
        d.setValidPeriod(6);
        d.setRemark("测试处分");
        d.setCreateTime(LocalDateTime.now());
        discDecisionMapper.insert(d);
        // insert 把初始状态写死 0（决定中）；H-01 口径是"未解除且已生效"，这里显式推进到已生效(1)
        discDecisionMapper.updateStatus(d.getId(), DiscStatus.EFFECTIVE.getCode());
    }

    /** 造一条"已认定"的困难认定（status=2） */
    private void insertApprovedDifficulty(Long studentId) {
        AidDifficultyApply a = new AidDifficultyApply();
        a.setStudentId(studentId);
        a.setReason("测试家庭情况");
        a.setCreateTime(LocalDateTime.now());
        aidDifficultyApplyMapper.insert(a);
        // 第 36 课：updateResult 带 fromStatus 做 CAS（insert 后恒为"待评议"=0）
        aidDifficultyApplyMapper.updateResult(a.getId(), "A", 2, "测试认定通过", 0);
    }

    // ===== 一、奖项分页与维护 =====

    @Test
    @DisplayName("奖项分页-文案翻译与已申请人数子查询")
    void itemPage_shouldTranslateTextsAndCountApplications() {
        String name = "UT分页奖项" + uniqueNo();
        createItem(name, 3);

        AwardItemQuery q = new AwardItemQuery();
        q.setPageNum(1);
        q.setPageSize(10);
        q.setKeyword(name);
        PageResult<AwardItemVO> page = awardService.itemPage(q);

        assertThat(page.getTotal()).isEqualTo(1);
        AwardItemVO vo = page.getRecords().get(0);
        assertThat(vo.getItemTypeText()).isEqualTo("奖学金");
        assertThat(vo.getAwardLevelText()).isEqualTo("校级");
        assertThat(vo.getStatusText()).isEqualTo("草稿");
        assertThat(vo.getAppliedCount()).isZero();
    }

    @Test
    @DisplayName("奖项-新建为草稿；日期倒挂 400；配排名要求却没方案 400；仅草稿可编辑")
    void itemSave_shouldValidateAndOnlyDraftEditable() {
        // 新建 = 草稿
        String name = "UT校验奖项" + uniqueNo();
        Long itemId = createItem(name, 2);
        assertThat(awardItemMapper.findById(itemId).getStatus())
                .isEqualTo(AwardItemStatus.DRAFT.getCode());

        // 日期倒挂 → 400
        AwardItemCreate bad = itemDto("UT日期倒挂" + uniqueNo(), 1);
        bad.setApplyStart(LocalDate.now().plusDays(5));
        bad.setApplyEnd(LocalDate.now());
        BusinessException dateEx = assertThrows(BusinessException.class,
                () -> awardService.itemSave(bad));
        assertThat(dateEx.getMessage()).contains("不能早于");

        // 配了排名要求但没指定综测方案 → 400（条件自洽性）
        AwardItemCreate rankOnly = itemDto("UT排名无方案" + uniqueNo(), 1);
        rankOnly.setMaxClassRank(10);
        BusinessException rankEx = assertThrows(BusinessException.class,
                () -> awardService.itemSave(rankOnly));
        assertThat(rankEx.getMessage()).contains("必须指定综测方案");

        // 草稿可编辑
        AwardItemCreate edit = itemDto(name, 5);
        edit.setId(itemId);
        awardService.itemSave(edit);
        assertThat(awardItemMapper.findById(itemId).getQuota()).isEqualTo(5);

        // 发布后再编辑 → 400
        publishItem(itemId);
        AwardItemCreate edit2 = itemDto(name, 9);
        edit2.setId(itemId);
        BusinessException lockedEx = assertThrows(BusinessException.class,
                () -> awardService.itemSave(edit2));
        assertThat(lockedEx.getMessage()).contains("只有草稿状态");
    }

    @Test
    @DisplayName("奖项状态机-单级审核直跳复审中；跨级拦截；公示后不可取消")
    void itemStateMachine_shouldRejectSkipAndCancelAfterPublicity() {
        Long itemId = createItem("UT状态机" + uniqueNo(), 1);

        // 草稿直接开始审核 → 拦截（须先发布进入申报中）
        BusinessException skip = assertThrows(BusinessException.class,
                () -> awardService.itemStartReview(itemId));
        assertThat(skip.getMessage()).contains("不能流转为");

        // 主干：申报中 → 复审中（一个动作，第 44 课项 9 单级审核）
        awardService.itemPublish(itemId);
        assertThat(awardItemMapper.findById(itemId).getStatus())
                .isEqualTo(AwardItemStatus.APPLYING.getCode());
        startReview(itemId);
        assertThat(awardItemMapper.findById(itemId).getStatus())
                .isEqualTo(AwardItemStatus.FINAL_REVIEW.getCode());

        // 学院复审中可取消
        awardService.itemCancel(itemId);
        assertThat(awardItemMapper.findById(itemId).getStatus())
                .isEqualTo(AwardItemStatus.CANCELED.getCode());
        // 已取消是终态，不能再发布
        assertThrows(BusinessException.class, () -> awardService.itemPublish(itemId));
    }

    @Test
    @DisplayName("奖项状态机-历史初审中(2)的奖项仍可用开始审核推进到复审中(3)（旧边保留兼容）")
    void itemStateMachine_legacyFirstReviewStillAdvances() {
        Long itemId = createItem("UT历史初审态" + uniqueNo(), 1);
        publishItem(itemId);
        // 直接造出停在"学院初审中(2)"的历史奖项（新流程已不产生该态）
        awardItemMapper.updateStatus(itemId, AwardItemStatus.FIRST_REVIEW.getCode());
        // 转移表旧边保留：申报中→初审中、初审中→复审中都还在
        assertThat(AwardItemStatus.APPLYING.canTransitTo(AwardItemStatus.FIRST_REVIEW)).isTrue();
        assertThat(AwardItemStatus.FIRST_REVIEW.canTransitTo(AwardItemStatus.FINAL_REVIEW)).isTrue();

        // "开始审核"这个动作对停在初审中的奖项同样成立（2→3）
        startReview(itemId);
        assertThat(awardItemMapper.findById(itemId).getStatus())
                .isEqualTo(AwardItemStatus.FINAL_REVIEW.getCode());
    }

    @Test
    @DisplayName("奖项删除-有申请禁止删；申报中状态阀拦截；无申请草稿可软删")
    void itemDelete_shouldProtectReferencedItem() {
        Long itemId = createItem("UT删除保护" + uniqueNo(), 2);
        publishItem(itemId);
        StudentPair student = createStudent(1L);
        applySelf(student, itemId);

        // 申报中（非草稿/已取消）→ 状态阀拦截
        loginDean();
        BusinessException statusEx = assertThrows(BusinessException.class,
                () -> awardService.itemDelete(itemId));
        assertThat(statusEx.getMessage()).contains("只有草稿或已取消");

        // 取消后仍有申请 → 引用阀拦截
        awardService.itemCancel(itemId);
        BusinessException refEx = assertThrows(BusinessException.class,
                () -> awardService.itemDelete(itemId));
        assertThat(refEx.getMessage()).contains("已有申请记录");

        // 另一个无申请草稿 → 可软删
        Long draftId = createItem("UT可删奖项" + uniqueNo(), 1);
        awardService.itemDelete(draftId);
        assertThat(awardItemMapper.findById(draftId)).isNull();   // 软删后查不到
    }

    // ===== 二、★跨模块资格自动校验 =====

    @Test
    @DisplayName("资格校验-有未解除处分被拦截（跨模块 disc）")
    void apply_shouldRejectWhenActiveDiscipline() {
        AwardItemCreate dto = itemDto("UT处分线" + uniqueNo(), 2);
        dto.setRequireNoDiscipline(1);
        loginDean();
        Long itemId = awardService.itemSave(dto);
        publishItem(itemId);

        StudentPair student = createStudent(1L);
        insertActiveDiscipline(student.studentId());

        StpUtil.login(student.userId());
        AwardApplicationCreate apply = new AwardApplicationCreate();
        apply.setItemId(itemId);
        apply.setStudentId(student.studentId());
        apply.setApplyType(1);
        apply.setReason("测试");
        BusinessException ex = assertThrows(BusinessException.class,
                () -> awardService.apply(apply));
        assertThat(ex.getMessage()).contains("未解除的处分");
    }

    @Test
    @DisplayName("资格校验-要求困难认定：未认定拦截、认定后可申请（跨模块 aid）")
    void apply_shouldCheckDifficultyApproval() {
        AwardItemCreate dto = itemDto("UT困难线" + uniqueNo(), 2);
        dto.setRequireDifficulty(1);
        loginDean();
        Long itemId = awardService.itemSave(dto);
        publishItem(itemId);

        StudentPair student = createStudent(1L);

        StpUtil.login(student.userId());
        AwardApplicationCreate apply = new AwardApplicationCreate();
        apply.setItemId(itemId);
        apply.setStudentId(student.studentId());
        apply.setApplyType(1);
        apply.setReason("测试");
        BusinessException ex = assertThrows(BusinessException.class,
                () -> awardService.apply(apply));
        assertThat(ex.getMessage()).contains("未通过困难认定");

        // 补一条已认定记录 → 再申请成功
        insertApprovedDifficulty(student.studentId());
        StpUtil.login(student.userId());
        Long appId = awardService.apply(apply);
        assertThat(appId).isNotNull();
    }

    @Test
    @DisplayName("资格校验-综测排名三种失败分别报错 + 达标通过（跨模块 assess）")
    void apply_shouldCheckAssessRankWithDistinctMessages() {
        AwardItemCreate dto = itemDto("UT综测线" + uniqueNo(), 3);
        dto.setAssessSchemeId(FAKE_SCHEME_ID);
        dto.setMaxClassRank(1);
        loginDean();
        Long itemId = awardService.itemSave(dto);
        publishItem(itemId);

        // ① 无综测结果
        StudentPair noResult = createStudent(1L);
        BusinessException ex1 = assertThrows(BusinessException.class,
                () -> applySelf(noResult, itemId));
        assertThat(ex1.getMessage()).contains("无综测结果");

        // ② 结果未发布（status=0）
        StudentPair unpublished = createStudent(1L);
        insertAssessResult(unpublished.studentId(), "90.00", 1, 1, 0);
        BusinessException ex2 = assertThrows(BusinessException.class,
                () -> applySelf(unpublished, itemId));
        assertThat(ex2.getMessage()).contains("尚未发布");

        // ③ 排名未达要求（班排 5 > 要求前 1）
        StudentPair lowRank = createStudent(1L);
        insertAssessResult(lowRank.studentId(), "80.00", 5, 8, 1);
        BusinessException ex3 = assertThrows(BusinessException.class,
                () -> applySelf(lowRank, itemId));
        assertThat(ex3.getMessage()).contains("班级排名未达要求");

        // ④ 达标（班排 1）→ 通过
        StudentPair ok = createStudent(1L);
        insertAssessResult(ok.studentId(), "95.00", 1, 1, 1);
        Long appId = applySelf(ok, itemId);
        assertThat(appId).isNotNull();
    }

    @Test
    @DisplayName("申请-重复申请拦截；学生不能替他人申请；窗口期外拦截")
    void apply_shouldRejectDuplicateAndOthersAndClosedWindow() {
        Long itemId = createItem("UT申请规则" + uniqueNo(), 3);
        publishItem(itemId);

        StudentPair a = createStudent(1L);
        applySelf(a, itemId);
        // 重复申请 → 400
        BusinessException dup = assertThrows(BusinessException.class, () -> applySelf(a, itemId));
        assertThat(dup.getMessage()).contains("不能重复申请");

        // 学生替别人申请 → 写路径数据范围复核拦截（无权操作该学生）
        StudentPair b = createStudent(1L);
        StpUtil.login(a.userId());
        AwardApplicationCreate other = new AwardApplicationCreate();
        other.setItemId(itemId);
        other.setStudentId(b.studentId());
        other.setApplyType(1);
        other.setReason("替他人申请");
        BusinessException forbidden = assertThrows(BusinessException.class,
                () -> awardService.apply(other));
        assertThat(forbidden.getMessage()).contains("无权操作该学生");

        // 窗口期外（把截止日改到昨天）→ 400
        Long closedItem = createItem("UT窗口期" + uniqueNo(), 1);
        publishItem(closedItem);
        // 直接用 Mapper 造一个已过期的奖项（绕过发布时的日期校验）
        var item = awardItemMapper.findById(closedItem);
        item.setApplyStart(LocalDate.now().minusDays(10));
        item.setApplyEnd(LocalDate.now().minusDays(1));
        item.setStatus(AwardItemStatus.APPLYING.getCode());
        awardItemMapper.update(item);
        awardItemMapper.updateStatus(closedItem, AwardItemStatus.APPLYING.getCode());
        StudentPair c = createStudent(1L);
        BusinessException expired = assertThrows(BusinessException.class, () -> applySelf(c, closedItem));
        assertThat(expired.getMessage()).contains("已截止");
    }

    // ===== 三、单级审核（第 44 课项 9：一次审批定结果） =====

    @Test
    @DisplayName("审核-一次审批定结果：通过→复审通过(候选池)、驳回→复审驳回(终态)；重复审批 400")
    void review_singleStagePassAndReject() {
        Long itemId = createItem("UT单级审核" + uniqueNo(), 2);
        publishItem(itemId);
        StudentPair ok = createStudent(1L);
        Long appIdOk = applySelf(ok, itemId);
        StudentPair bad = createStudent(1L);
        Long appIdBad = applySelf(bad, itemId);

        // 奖项还在申报期就审批 → 拦截（申请状态与奖项阶段是两条独立的线）
        AwardReviewCreate early = new AwardReviewCreate();
        early.setApplicationId(appIdOk);
        early.setResult(1);
        early.setOpinion("奖项未开审");
        loginDean();
        BusinessException stageEx = assertThrows(BusinessException.class,
                () -> awardService.review(early));
        assertThat(stageEx.getMessage()).contains("奖项不在审核阶段");

        // 申报结束 → 开始审核（1→3，一步到位）
        startReview(itemId);
        assertThat(awardItemMapper.findById(itemId).getStatus())
                .isEqualTo(AwardItemStatus.FINAL_REVIEW.getCode());

        // 辅导员审批 → 403（业务最高院级，仅院长/书记）
        Long counselorId = createAccount("counselor", 1, 1L);
        StpUtil.login(counselorId);
        AwardReviewCreate byCounselor = new AwardReviewCreate();
        byCounselor.setApplicationId(appIdOk);
        byCounselor.setResult(1);
        byCounselor.setOpinion("辅导员越权");
        BusinessException forbidden = assertThrows(BusinessException.class,
                () -> awardService.review(byCounselor));
        assertThat(forbidden.getMessage()).contains("评奖审核由院长/书记操作");

        // dean 一次审批：通过 → 复审通过(3，进候选池)
        reviewDean(appIdOk, true);
        assertThat(awardApplicationMapper.findById(appIdOk).getStatus())
                .isEqualTo(AwardApplicationStatus.FINAL_PASS.getCode());

        // 重复审批 → 400（状态机先拦；并发同刻由 CAS updateStatusIf 兜底，同为 400）
        BusinessException dup = assertThrows(BusinessException.class, () -> reviewDean(appIdOk, true));
        assertThat(dup.getMessage()).contains("不允许审核");

        // 驳回 → 复审驳回(4) 终态：改判通过也不行，要重新申请
        reviewDean(appIdBad, false);
        assertThat(awardApplicationMapper.findById(appIdBad).getStatus())
                .isEqualTo(AwardApplicationStatus.FINAL_REJECT.getCode());
        assertThrows(BusinessException.class, () -> reviewDean(appIdBad, true));
    }

    @Test
    @DisplayName("审核-历史'学院通过(1)'的申请可被一次审批收尾（旧边 1→3 兼容）")
    void review_shouldFinishLegacyCollegePassed() {
        Long itemId = createItem("UT历史学院通过" + uniqueNo(), 2);
        publishItem(itemId);
        StudentPair student = createStudent(1L);
        Long appId = applySelf(student, itemId);
        startReview(itemId);

        // 造历史中间态：旧流程初审已点头（0→1）；新流程不再产生
        assertThat(awardApplicationMapper.updateStatusIf(appId,
                AwardApplicationStatus.PENDING.getCode(),
                AwardApplicationStatus.FIRST_PASS.getCode())).isEqualTo(1);

        // 一次审批（admin 视角，验证兜底角色同样只审一次）：1→3 进候选池
        reviewAdmin(appId, true);
        assertThat(awardApplicationMapper.findById(appId).getStatus())
                .isEqualTo(AwardApplicationStatus.FINAL_PASS.getCode());
    }

    // ===== 四、★名额竞争 =====

    @Test
    @DisplayName("定名单-名额竞争：综测总分高者获奖，落选者自动置未获奖")
    void itemStartPublicity_shouldCompeteByAssessScore() {
        AwardItemCreate dto = itemDto("UT名额竞争" + uniqueNo(), 1);   // 名额只有 1 个
        dto.setAssessSchemeId(FAKE_SCHEME_ID);
        loginDean();
        Long itemId = awardService.itemSave(dto);
        publishItem(itemId);

        // 两个候选人都先提交申请（申报期内），再推进奖项阶段
        StudentPair low = createStudent(1L);
        insertAssessResult(low.studentId(), "80.00", 2, 3, 1);
        Long appLow = applySelf(low, itemId);

        StudentPair high = createStudent(1L);
        insertAssessResult(high.studentId(), "95.00", 1, 1, 1);
        Long appHigh = applySelf(high, itemId);

        // 申报结束 → 开始审核 → 两人各一次审批通过（单级）
        startReview(itemId);
        reviewDean(appLow, true);
        reviewDean(appHigh, true);

        // 定名单（dean）
        loginDean();
        awardService.itemStartPublicity(itemId);

        // 结果表只有 1 行 = 高分者，名次 1
        assertThat(awardResultMapper.countByItemId(itemId)).isEqualTo(1);
        List<AwardResultVO> results = resultVOsOfItem(itemId);
        assertThat(results).hasSize(1);
        assertThat(results.get(0).getStudentId()).isEqualTo(high.studentId());
        assertThat(results.get(0).getRankNo()).isEqualTo(1);

        // 申请状态：高分者已获奖、低分者未获奖
        assertThat(awardApplicationMapper.findById(appHigh).getStatus())
                .isEqualTo(AwardApplicationStatus.AWARDED.getCode());
        assertThat(awardApplicationMapper.findById(appLow).getStatus())
                .isEqualTo(AwardApplicationStatus.NOT_AWARDED.getCode());

        // 奖项进入公示中
        assertThat(awardItemMapper.findById(itemId).getStatus())
                .isEqualTo(AwardItemStatus.PUBLICITY.getCode());
    }

    /** 取某奖项结果列表（admin 全量范围，避免数据权限干扰断言） */
    private List<AwardResultVO> resultVOsOfItem(Long itemId) {
        loginAdmin();
        AwardResultQuery q = new AwardResultQuery();
        q.setItemId(itemId);
        q.setPageNum(1);
        q.setPageSize(50);
        return awardService.resultPage(q).getRecords();
    }

    // ===== 五、结果流转与可见性 =====

    @Test
    @DisplayName("结果流转-公示写公示期、发文写发文号；学生仅见已公示")
    void resultFlow_publicizeThenFinishAndStudentVisibility() {
        AwardItemCreate dto = itemDto("UT结果流转" + uniqueNo(), 1);
        loginDean();
        Long itemId = awardService.itemSave(dto);
        publishItem(itemId);
        StudentPair student = createStudent(1L);
        Long appId = applySelf(student, itemId);
        startReview(itemId);
        reviewDean(appId, true);
        loginDean();
        awardService.itemStartPublicity(itemId);

        // 尚未公示（结果 0 待公示）→ 学生查不到
        StpUtil.login(student.userId());
        AwardResultQuery q = new AwardResultQuery();
        q.setItemId(itemId);
        q.setPageNum(1);
        q.setPageSize(10);
        assertThat(awardService.resultPage(q).getTotal()).isZero();

        // 开始公示 → 结果 1 公示中 + 公示期已写
        loginDean();
        awardService.resultPublicize(itemId);
        List<AwardResultVO> publicized = resultVOsOfItem(itemId);
        assertThat(publicized).hasSize(1);
        assertThat(publicized.get(0).getStatus()).isEqualTo(AwardResultStatus.PUBLICITY.getCode());
        assertThat(publicized.get(0).getPublicizeStart()).isEqualTo(LocalDate.now());
        assertThat(publicized.get(0).getPublicizeEnd()).isEqualTo(LocalDate.now().plusDays(7));

        // 重复公示 → 400
        BusinessException again = assertThrows(BusinessException.class,
                () -> awardService.resultPublicize(itemId));
        assertThat(again.getMessage()).contains("没有待公示的名单");

        // 学生此时可见
        StpUtil.login(student.userId());
        assertThat(awardService.resultPage(q).getTotal()).isEqualTo(1);
        assertThat(awardService.resultPage(q).getRecords().get(0).getStatusText()).isEqualTo("公示中");

        // 发文结束 → 结果已生效 + 发文号；奖项已结束
        loginDean();
        awardService.itemFinish(itemId, "UT学字〔2026〕1号");
        assertThat(awardItemMapper.findById(itemId).getStatus())
                .isEqualTo(AwardItemStatus.FINISHED.getCode());
        List<AwardResultVO> effective = resultVOsOfItem(itemId);
        assertThat(effective.get(0).getStatus()).isEqualTo(AwardResultStatus.EFFECTIVE.getCode());
        assertThat(effective.get(0).getDocNo()).isEqualTo("UT学字〔2026〕1号");
    }

    @Test
    @DisplayName("数据范围-辅导员只见本班申请，跨班不可见")
    void applicationPage_shouldScopeByCounselorClass() {
        Long itemId = createItem("UT数据范围" + uniqueNo(), 5);
        publishItem(itemId);
        StudentPair mine = createStudent(1L);
        Long appId = applySelf(mine, itemId);

        // 建一个辅导员账号（本班 = 种子班级 1）
        Long counselorId = createAccount("counselor", 1, 1L);
        // 把班级 1 挂到该辅导员名下（带班关系表）
        assignCounselorClass(counselorId, 1L);

        StpUtil.login(counselorId);
        AwardApplicationQuery q = new AwardApplicationQuery();
        q.setItemId(itemId);
        q.setPageNum(1);
        q.setPageSize(50);
        PageResult<?> page = awardService.applicationPage(q);
        assertThat(page.getTotal()).isGreaterThanOrEqualTo(1);
        assertThat(page.getRecords()).isNotEmpty();

        // 未带班的辅导员 → 空范围（绝不放行为全部）
        Long otherCounselor = createAccount("counselor", 1, 1L);
        StpUtil.login(otherCounselor);
        assertThat(awardService.applicationPage(q).getTotal()).isZero();

        // 申请确实存在（admin 可见）
        loginAdmin();
        assertThat(awardApplicationMapper.findById(appId)).isNotNull();
    }

    /** 给辅导员挂一个班级（本项目的"带班关系"存在 edu_class.counselor_id 上） */
    private void assignCounselorClass(Long counselorId, Long classId) {
        jdbcTemplate.update("UPDATE edu_class SET counselor_id = ? WHERE id = ?", counselorId, classId);
    }

    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;
}
