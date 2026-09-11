package com.kk.stumanager.modules.assess.service;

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
import com.kk.stumanager.modules.assess.dto.AssessIndicatorCreate;
import com.kk.stumanager.modules.assess.dto.AssessRecordCreate;
import com.kk.stumanager.modules.assess.dto.AssessResultQuery;
import com.kk.stumanager.modules.assess.dto.AssessSchemeCreate;
import com.kk.stumanager.modules.assess.entity.AssessSchemeStatus;
import com.kk.stumanager.modules.assess.entity.AssessScorerType;
import com.kk.stumanager.modules.assess.entity.AssessRecord;
import com.kk.stumanager.modules.assess.entity.AssessResult;
import com.kk.stumanager.modules.assess.entity.AssessResultStatus;
import com.kk.stumanager.modules.assess.mapper.AssessIndicatorMapper;
import com.kk.stumanager.modules.assess.mapper.AssessRecordMapper;
import com.kk.stumanager.modules.assess.mapper.AssessResultMapper;
import com.kk.stumanager.modules.assess.mapper.AssessSchemeIndicatorMapper;
import com.kk.stumanager.modules.assess.mapper.AssessSchemeMapper;
import com.kk.stumanager.modules.assess.vo.AssessIndicatorVO;
import com.kk.stumanager.modules.assess.vo.AssessResultVO;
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
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 综合素质测评服务测试（第 23 课 · 批次 2）。
 *
 * 覆盖本课核心知识点：
 * ① 方案状态机：草稿→启用→锁定单向；仅草稿可编辑；权重和=100 才能启用；
 * ② 打分 upsert：窗口期内重评=改分（不插新行）；学生只能自评；超指标满分 400；
 * ③ calculate：BigDecimal 加权（三类平均×权重/100）+ 班/院排名同分并列（1,1,3 式）；
 * ④ 结果流转：未发布学生不可见；发布/公示方案级批量推进；
 * ⑤ 数据范围：dean/书记本院、辅导员本班、学生本人（publishedOnly）；
 * ⑥（第 43 课"方案院级化"）建方案自动落本院、外院学生给本院方案打分 400、
 *    方案写动作跨院按 404 防探测（admin=系统兜底全量）。
 */
@SpringBootTest
@Transactional
@DisplayName("综合素质测评服务测试")
class AssessServiceTest {

    @Autowired private AssessService assessService;
    @Autowired private AssessSchemeMapper assessSchemeMapper;
    @Autowired private AssessSchemeIndicatorMapper assessSchemeIndicatorMapper;
    @Autowired private AssessIndicatorMapper assessIndicatorMapper;
    @Autowired private AssessRecordMapper assessRecordMapper;
    @Autowired private AssessResultMapper assessResultMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private SysUserService sysUserService;
    @Autowired private SysRoleService sysRoleService;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        // Sa-Token 依赖 Web 请求上下文，纯 Service 测试没有请求——
        // 用官方 mock（SaRequestForMock/SaStorageForMock）手动初始化上下文，再模拟登录
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        // 默认以院长（dean，计算机学院 1）身份跑——方案/指标/计算都是他的活；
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

    /**
     * 方案入参快捷构造：全部 9 个叶子指标均分权重（100/9≈11.11...凑整后和≠100 的坑在
     * enableWeightSum 校验用例单独测）——这里手动配 3 个指标凑整 100，权重好算。
     */
    private AssessSchemeCreate schemeDto(String name, LocalDate start, LocalDate end) {
        AssessSchemeCreate d = new AssessSchemeCreate();
        d.setName(name);
        d.setAcademicYear("2025-2026");
        d.setTerm(1);
        d.setStartDate(start);
        d.setEndDate(end);
        d.setIndicators(List.of(
                iw(11L, "10.00"),    // 政治表现 10%
                iw(21L, "45.00"),    // 课程成绩 45%
                iw(41L, "45.00")     // 社会实践 45%
        ));
        return d;
    }

    /** 权重行快捷构造 */
    private AssessSchemeCreate.IndicatorWeight iw(Long indicatorId, String weight) {
        AssessSchemeCreate.IndicatorWeight w = new AssessSchemeCreate.IndicatorWeight();
        w.setIndicatorId(indicatorId);
        w.setWeight(new BigDecimal(weight));
        return w;
    }

    /** 打分入参快捷构造 */
    private AssessRecordCreate recordDto(Long schemeId, Long studentId, Long indicatorId, int scorerType, String score) {
        AssessRecordCreate d = new AssessRecordCreate();
        d.setSchemeId(schemeId);
        d.setStudentId(studentId);
        d.setIndicatorId(indicatorId);
        d.setScorerType(scorerType);
        d.setScore(new BigDecimal(score));
        d.setRemark("测试打分");
        return d;
    }

    // ===== 一、指标库 =====

    @Test
    @DisplayName("指标树-两级结构：4 维度、维度含叶子、叶子无 children")
    void indicatorTree_shouldReturnTwoLevels() {
        List<AssessIndicatorVO> tree = assessService.indicatorTree();

        assertThat(tree).hasSize(4);                            // 4 个一级维度（种子）
        assertThat(tree).allSatisfy(dim -> {
            assertThat(dim.getLevel()).isEqualTo(1);
            assertThat(dim.getChildren()).isNotEmpty();         // 每个维度都有叶子
            assertThat(dim.getChildren()).allSatisfy(leaf ->
                    assertThat(leaf.getLevel()).isEqualTo(2));
        });
        // 按名字找思想品德维度，验证组树挂对了位置（不算数量——范围断言）
        AssessIndicatorVO ideo = tree.stream()
                .filter(d -> "思想品德".equals(d.getName())).findFirst().orElseThrow();
        assertThat(ideo.getChildren())
                .anyMatch(leaf -> "政治表现".equals(leaf.getName()))
                .anyMatch(leaf -> "道德修养".equals(leaf.getName()));
    }

    @Test
    @DisplayName("指标-新建二级推导 level；三级拦截；引用保护禁删")
    void indicatorSave_levelByParent_andDeleteProtection() {
        // 新建叶子（挂维度 1 下）→ level 由 parentId 推导为 2
        AssessIndicatorCreate leaf = new AssessIndicatorCreate();
        leaf.setParentId(1L);
        leaf.setName("测试叶子");
        leaf.setCode("UT-" + SEQ.incrementAndGet());
        leaf.setMaxScore(new BigDecimal("100"));
        leaf.setSort(99);
        Long leafId = assessService.indicatorSave(leaf);
        assertThat(assessIndicatorMapper.findById(leafId).getLevel()).isEqualTo(2);

        // 挂在叶子下（想造三级）→ 拦截"最多两级"
        AssessIndicatorCreate third = new AssessIndicatorCreate();
        third.setParentId(leafId);
        third.setName("三级尝试");
        third.setCode("UT-3-" + SEQ.incrementAndGet());
        third.setMaxScore(new BigDecimal("100"));
        BusinessException ex = assertThrows(BusinessException.class,
                () -> assessService.indicatorSave(third));
        assertThat(ex.getMessage()).contains("最多两级");

        // 引用保护：配进方案的指标禁删（防权重悬空）
        AssessSchemeCreate dto = schemeDto("引用保护方案",
                LocalDate.now().minusDays(5), LocalDate.now().plusDays(5));
        Long schemeId = assessService.schemeCreate(dto);
        assertThat(schemeId).isNotNull();
        BusinessException ref = assertThrows(BusinessException.class,
                () -> assessService.indicatorDelete(11L));   // 11 已被方案引用
        assertThat(ref.getMessage()).contains("禁止删除");

        // 未引用的叶子可删（软删）
        assessService.indicatorDelete(leafId);
        assertThat(assessIndicatorMapper.findById(leafId)).isNull();
    }

    // ===== 二、方案状态机 =====

    @Test
    @DisplayName("方案-建为草稿带权重；仅草稿可编辑")
    void scheme_createDraft_thenUpdateOnlyInDraft() {
        Long schemeId = assessService.schemeCreate(schemeDto("草稿方案",
                LocalDate.now().minusDays(5), LocalDate.now().plusDays(5)));

        // 初始=草稿 + 权重已批量落库（3 行）
        assertThat(assessSchemeMapper.findById(schemeId).getStatus())
                .isEqualTo(AssessSchemeStatus.DRAFT.getCode());
        assertThat(assessSchemeIndicatorMapper.findBySchemeId(schemeId)).hasSize(3);

        // 草稿可编辑：改名字 + 换权重（清旧重建：2 行）
        AssessSchemeCreate upd = schemeDto("改名方案",
                LocalDate.now().minusDays(5), LocalDate.now().plusDays(5));
        upd.setIndicators(List.of(iw(11L, "50.00"), iw(21L, "50.00")));
        assessService.schemeUpdate(schemeId, upd);
        assertThat(assessSchemeMapper.findById(schemeId).getName()).isEqualTo("改名方案");
        assertThat(assessSchemeIndicatorMapper.findBySchemeId(schemeId)).hasSize(2);
        assertThat(assessSchemeIndicatorMapper.sumWeightBySchemeId(schemeId))
                .isEqualByComparingTo("100");

        // 启用后编辑 → 400（动权重 = 偷改规则，对已打分学生不公平）
        assessService.schemeEnable(schemeId);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> assessService.schemeUpdate(schemeId, upd));
        assertThat(ex.getMessage()).contains("草稿");
    }

    @Test
    @DisplayName("方案-权重和≠100 不能启用；截止日已过不能启用")
    void schemeEnable_weightSumAndDeadlineChecks() {
        // 权重和 = 50 ≠ 100 → 400
        Long schemeId = assessService.schemeCreate(schemeDto("权重不足",
                LocalDate.now().minusDays(5), LocalDate.now().plusDays(5)));
        AssessSchemeCreate bad = schemeDto("改坏权重",
                LocalDate.now().minusDays(5), LocalDate.now().plusDays(5));
        bad.setIndicators(List.of(iw(11L, "30.00"), iw(21L, "20.00")));   // 和=50
        assessService.schemeUpdate(schemeId, bad);
        BusinessException sum = assertThrows(BusinessException.class,
                () -> assessService.schemeEnable(schemeId));
        assertThat(sum.getMessage()).contains("权重之和必须等于 100");

        // 截止日早于今天 → 400（状态机闭环：过去截止日的方案无法启用；
        // "已截止待计算"的方案 = 截止日为今天时启用，第二天即可计算）
        AssessSchemeCreate past = schemeDto("过期方案",
                LocalDate.now().minusDays(30), LocalDate.now().minusDays(1));
        Long pastId = assessService.schemeCreate(past);
        BusinessException expired = assertThrows(BusinessException.class,
                () -> assessService.schemeEnable(pastId));
        assertThat(expired.getMessage()).contains("不能启用");
    }

    // ===== 三、打分 upsert =====

    @Test
    @DisplayName("打分-窗口期内重评改分不插行；学生只能自评；超满分400")
    void scoreSubmit_upsert_selfOnly_overMax() {
        // 建启用中的方案（窗口 = 昨天 ~ 明天）
        Long schemeId = assessService.schemeCreate(schemeDto("打分方案",
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(1)));
        assessService.schemeEnable(schemeId);

        StudentPair s = createStudent(1L);

        // 学生自评 80 → 首次插入
        assessService.scoreSubmit(recordDto(schemeId, s.studentId(), 11L,
                AssessScorerType.SELF.getCode(), "80"));
        List<AssessRecord> panel = assessService.recordPanel(schemeId, s.studentId());
        assertThat(panel).hasSize(1);
        assertThat(panel.get(0).getScore()).isEqualByComparingTo("80");

        // 重评 90 → upsert 改分，仍 1 行
        assessService.scoreSubmit(recordDto(schemeId, s.studentId(), 11L,
                AssessScorerType.SELF.getCode(), "90"));
        assertThat(assessService.recordPanel(schemeId, s.studentId())).hasSize(1);
        assertThat(assessRecordMapper.findByUnique(schemeId, s.studentId(), 11L,
                AssessScorerType.SELF.getCode()).getScore()).isEqualByComparingTo("90");

        // 学生提交班评（scorerType=2）→ 403"学生只能提交自评"
        BusinessException notSelf = assertThrows(BusinessException.class,
                () -> assessService.scoreSubmit(recordDto(schemeId, s.studentId(), 11L,
                        AssessScorerType.CLASS.getCode(), "85")));
        assertThat(notSelf.getMessage()).contains("自评");

        // 超指标满分（100）→ 400
        BusinessException over = assertThrows(BusinessException.class,
                () -> assessService.scoreSubmit(recordDto(schemeId, s.studentId(), 11L,
                        AssessScorerType.SELF.getCode(), "101")));
        assertThat(over.getMessage()).contains("满分");
    }

    @Test
    @DisplayName("打分-方案未启用或不在窗口期 400")
    void scoreSubmit_windowChecks() {
        // 建方案是 dean 的活——先建好再切学生（建完学生登录态）
        loginDean();
        Long draftId = assessService.schemeCreate(schemeDto("草稿打分",
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(1)));
        Long futureId = assessService.schemeCreate(schemeDto("未来方案",
                LocalDate.now().plusDays(2), LocalDate.now().plusDays(9)));
        assessService.schemeEnable(futureId);

        StudentPair s = createStudent(1L);

        // 草稿方案 → 400（不在打分开放期）
        BusinessException draft = assertThrows(BusinessException.class,
                () -> assessService.scoreSubmit(recordDto(draftId, s.studentId(), 11L,
                        AssessScorerType.SELF.getCode(), "80")));
        assertThat(draft.getMessage()).contains("开放期");

        // 启用但窗口未开始 → 400
        BusinessException notStart = assertThrows(BusinessException.class,
                () -> assessService.scoreSubmit(recordDto(futureId, s.studentId(), 11L,
                        AssessScorerType.SELF.getCode(), "80")));
        assertThat(notStart.getMessage()).contains("尚未开始");
    }

    // ===== 四、计算与排名（本课核心） =====

    @Test
    @DisplayName("计算-加权+平均+同分并列；截止前不能算")
    void calculate_weightedAverage_andTieRank() {
        // 打分窗口 = 昨天 ~ 今天；今天还能打（当天>截止日才禁打），且已可计算（>=截止日）
        Long schemeId = assessService.schemeCreate(schemeDto("计算方案",
                LocalDate.now().minusDays(1), LocalDate.now()));
        assessService.schemeEnable(schemeId);

        // 反证"未截止不能算"：另建截止日在明天的方案
        Long runningId = assessService.schemeCreate(schemeDto("进行中方案",
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(1)));
        assessService.schemeEnable(runningId);
        BusinessException early = assertThrows(BusinessException.class,
                () -> assessService.schemeCalculate(runningId));
        assertThat(early.getMessage()).contains("尚未截止");

        // 三名学生（同班 1）：A/B 同分，C 低分——验证加权 + 同分并列
        loginDean();
        StudentPair a = createStudent(1L);
        StudentPair b = createStudent(1L);
        StudentPair c = createStudent(1L);
        // 全部打分由 dean 以"辅导员评"口径录入（dean 兜底 + 数据范围本院放行）——
        // A/B/C 建完后是学生登录态，直接给 B/C 打分会撞数据范围 403，先切回 dean
        loginDean();
        // 打分（三指标权重 10/45/45）：
        // A：三类评分齐全——政治 80/85/90 → 平均 85；课程 90/90/90 → 90；实践 80/80/80 → 80
        for (long indicator : new long[]{11L, 21L, 41L}) {
            String pol = indicator == 11L ? "85" : indicator == 21L ? "90" : "80";
            assessService.scoreSubmit(recordDto(schemeId, a.studentId(), indicator, 1, pol));
            assessService.scoreSubmit(recordDto(schemeId, a.studentId(), indicator, 2, pol));
            assessService.scoreSubmit(recordDto(schemeId, a.studentId(), indicator, 3, pol));
        }
        // B：仅自评（缺的角色不计入平均）——分数刻意与 A 的总分相同：
        //   政治 85、课程 90、实践 80（单人平均=自身）→ 总分与 A 完全一致
        for (long indicator : new long[]{11L, 21L, 41L}) {
            String pol = indicator == 11L ? "85" : indicator == 21L ? "90" : "80";
            assessService.scoreSubmit(recordDto(schemeId, b.studentId(), indicator, 1, pol));
        }
        // C：全 60
        for (long indicator : new long[]{11L, 21L, 41L}) {
            assessService.scoreSubmit(recordDto(schemeId, c.studentId(), indicator, 1, "60"));
        }

        // 计算 → 总分：A/B = 85×10% + 90×45% + 80×45% = 8.5+40.5+36 = 85.00
        assessService.schemeCalculate(schemeId);
        AssessResult resultA = assessResultMapper.findBySchemeAndStudent(schemeId, a.studentId());
        assertThat(resultA.getTotalScore()).isEqualByComparingTo("85.00");   // BigDecimal 精确断言

        // 同分并列：A/B 班级并列第 1，C 第 3（1,1,3 式）
        AssessResult resultB = assessResultMapper.findBySchemeAndStudent(schemeId, b.studentId());
        AssessResult resultC = assessResultMapper.findBySchemeAndStudent(schemeId, c.studentId());
        assertThat(resultA.getClassRank()).isEqualTo(1);
        assertThat(resultB.getClassRank()).isEqualTo(1);
        assertThat(resultC.getClassRank()).isEqualTo(3);
        // 学院排名同样并列（三人都在计算机学院）
        assertThat(resultA.getCollegeRank()).isEqualTo(1);
        assertThat(resultB.getCollegeRank()).isEqualTo(1);
        assertThat(resultC.getCollegeRank()).isEqualTo(3);
        // 结果初始=草稿
        assertThat(resultA.getStatus()).isEqualTo(AssessResultStatus.DRAFT.getCode());

        // 幂等：再算一次不报错、行数不翻倍（清旧重算）
        assessService.schemeCalculate(schemeId);
        assertThat(assessResultMapper.countBySchemeId(schemeId)).isEqualTo(3);
    }

    @Test
    @DisplayName("锁定-须已计算；锁定后禁打分；未计算锁400")
    void schemeLock_afterCalculate_only() {
        // 未计算就锁 → 400（截止日=今天的方案，可计算）
        Long schemeId = assessService.schemeCreate(schemeDto("锁定方案",
                LocalDate.now().minusDays(1), LocalDate.now()));
        assessService.schemeEnable(schemeId);
        BusinessException noResult = assertThrows(BusinessException.class,
                () -> assessService.schemeLock(schemeId));
        assertThat(noResult.getMessage()).contains("尚未计算");

        // 有人打分 → 计算 → 可锁
        StudentPair a = createStudent(1L);
        assessService.scoreSubmit(recordDto(schemeId, a.studentId(), 11L, 1, "80"));
        loginDean();
        assessService.schemeCalculate(schemeId);
        assessService.schemeLock(schemeId);
        assertThat(assessSchemeMapper.findById(schemeId).getStatus())
                .isEqualTo(AssessSchemeStatus.LOCKED.getCode());

        // 锁定后打分 → 400（收卷）
        BusinessException locked = assertThrows(BusinessException.class,
                () -> assessService.scoreSubmit(recordDto(schemeId, a.studentId(), 21L, 1, "90")));
        assertThat(locked.getMessage()).contains("开放期");
    }

    // ===== 五、结果发布与数据范围 =====

    @Test
    @DisplayName("结果-未发布学生不可见；发布后可见；公示终态")
    void resultPublish_visibilityFlow() {
        // 造一条已计算的结果（截止日=今天，可计算）
        Long schemeId = assessService.schemeCreate(schemeDto("发布方案",
                LocalDate.now().minusDays(1), LocalDate.now()));
        assessService.schemeEnable(schemeId);
        StudentPair a = createStudent(1L);
        assessService.scoreSubmit(recordDto(schemeId, a.studentId(), 11L, 1, "80"));
        loginDean();
        assessService.schemeCalculate(schemeId);

        // 学生视角：草稿结果不可见（publishedOnly 生效）→ 0 行
        StpUtil.login(a.userId());
        AssessResultQuery q = new AssessResultQuery();
        q.setSchemeId(schemeId);
        q.setPageNum(1);
        q.setPageSize(10);
        PageResult<AssessResultVO> before = assessService.resultPage(q);
        assertThat(before.getTotal()).isZero();

        // 书记发布 → 学生可见
        Long secretaryId = createAccount("secretary", 1, 1L);
        StpUtil.login(secretaryId);
        assessService.resultPublish(schemeId);
        StpUtil.login(a.userId());
        PageResult<AssessResultVO> after = assessService.resultPage(q);
        assertThat(after.getTotal()).isEqualTo(1);
        assertThat(after.getRecords().get(0).getStatusText()).isEqualTo("已发布");

        // 公示 → 终态文案
        StpUtil.login(secretaryId);
        assessService.resultPublicize(schemeId);
        StpUtil.login(a.userId());
        PageResult<AssessResultVO> publicized = assessService.resultPage(q);
        assertThat(publicized.getRecords().get(0).getStatusText()).isEqualTo("已公示");

        // 再公示 → 400（没有待公示的行了）
        StpUtil.login(secretaryId);
        BusinessException again = assertThrows(BusinessException.class,
                () -> assessService.resultPublicize(schemeId));
        assertThat(again.getMessage()).contains("没有待公示");
    }

    @Test
    @DisplayName("结果-方案院级化：外院学生打分400；院长看本院跨班")
    void resultPage_deanOwnCollegeOnly() {
        // 【第 43 课改写】原用例让"外院学生 B 给本院方案打分"再断言院长看不到——
        // 方案院级化后那个打分动作本身就不再合法。改造成两段式：
        //   ① 反例：外院学生（班级 4=外国语学院）给本院方案打分 → 400「该生不在本方案的学院范围内」；
        //   ② 原"院长只见本院结果"的范围断言保留，打分学生换成本院跨班（班级 1 + 班级 2），
        //      证明"本院"含全部本院班级、外院学生双保险不可见（结果集没有他的行 + 学院过滤）。
        // 先都打分再一次性计算+发布（发布后禁重算——第 35 课终态守卫的回归断言一并保留）。
        Long schemeId = assessService.schemeCreate(schemeDto("范围方案",
                LocalDate.now().minusDays(1), LocalDate.now()));
        assessService.schemeEnable(schemeId);
        // 建方案自动本院：dean 账号归属计算机学院 1，方案 college_id 必须=1（不信任入参）
        assertThat(assessSchemeMapper.findById(schemeId).getCollegeId()).isEqualTo(1L);

        // 本院学生 A（班级 1，计算机学院）：自评成功
        StudentPair a = createStudent(1L);
        assessService.scoreSubmit(recordDto(schemeId, a.studentId(), 11L, 1, "80"));

        // 外院学生 B（班级 4=外国语学院，由外院书记建档）：给本院方案打分 → 400 反例
        Long secretary2Id = createAccount("secretary", 1, 2L);
        StpUtil.login(secretary2Id);
        String noB = uniqueNo();
        StuStudentCreate scB = new StuStudentCreate();
        scB.setStudentNo(noB);
        scB.setName("外院学生");
        scB.setGender(2);
        scB.setClassId(4L);
        scB.setEnrollYear("2025");
        Long sidB = stuStudentService.create(scB);
        StpUtil.login(sysUserService.findByUsername(noB).getId());
        BusinessException cross = assertThrows(BusinessException.class,
                () -> assessService.scoreSubmit(recordDto(schemeId, sidB, 11L, 1, "70")));
        assertThat(cross.getMessage()).contains("不在本方案的学院范围内");

        // 本院外班学生 C（班级 2=软件工程2班，仍是计算机学院）：正常打分（"本院"≠"本班"）
        loginDean();
        StudentPair c = createStudent(2L);
        assessService.scoreSubmit(recordDto(schemeId, c.studentId(), 11L, 1, "75"));

        // 计算（方案=本院口径）→ 发布
        loginDean();
        assessService.schemeCalculate(schemeId);
        assessService.resultPublish(schemeId);

        // 发布后再重算 → 400（第 35 课守卫的回归断言）
        loginDean();
        BusinessException recalc = assertThrows(BusinessException.class,
                () -> assessService.schemeCalculate(schemeId));
        assertThat(recalc.getMessage()).contains("禁止重新计算");

        // 院长（计算机学院 1）视角：本院两个班都可见、外院学生不可见（范围断言，踩坑 #24）
        AssessResultQuery q = new AssessResultQuery();
        q.setSchemeId(schemeId);
        q.setPageNum(1);
        q.setPageSize(10);
        PageResult<AssessResultVO> page = assessService.resultPage(q);
        assertThat(page.getRecords())
                .anyMatch(vo -> vo.getStudentId().equals(a.studentId()))
                .anyMatch(vo -> vo.getStudentId().equals(c.studentId()))
                .noneMatch(vo -> "外院学生".equals(vo.getStudentName()));
    }

    @Test
    @DisplayName("模板导入-按学号+指标编码 upsert；坏行只记错误不影响好行（第29课整改22）")
    void importRecords_shouldUpsertAndReportBadRows() throws Exception {
        // Arrange：启用中的方案 + 一名学生
        Long schemeId = assessService.schemeCreate(schemeDto("导入方案",
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(10)));
        assessService.schemeEnable(schemeId);
        StudentPair s = createStudent(1L);
        String studentNo = sysUserService.findById(s.userId()).getUsername();

        // 两行：一行合法（指标编码 IDEO-11），一行指标编码不存在
        com.kk.stumanager.modules.assess.dto.AssessRecordImport ok =
                new com.kk.stumanager.modules.assess.dto.AssessRecordImport();
        ok.setStudentNo(studentNo);
        ok.setIndicatorCode("IDEO-11");
        // 第 36 课：导入不再支持"自评"（教师侧不能用一张 Excel 伪造全班自评），合法行改用"辅导员评"
        ok.setScorerTypeText("辅导员评");
        ok.setScore(new BigDecimal("90"));
        ok.setRemark("导入-合法行");

        com.kk.stumanager.modules.assess.dto.AssessRecordImport bad =
                new com.kk.stumanager.modules.assess.dto.AssessRecordImport();
        bad.setStudentNo(studentNo);
        bad.setIndicatorCode("NOT-EXIST");
        bad.setScorerTypeText("辅导员评");
        bad.setScore(new BigDecimal("80"));

        // 第 36 课新增反例：自评行必须被拒（防伪造自评成绩）
        com.kk.stumanager.modules.assess.dto.AssessRecordImport selfRow =
                new com.kk.stumanager.modules.assess.dto.AssessRecordImport();
        selfRow.setStudentNo(studentNo);
        selfRow.setIndicatorCode("IDEO-11");
        selfRow.setScorerTypeText("自评");
        selfRow.setScore(new BigDecimal("95"));

        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        com.alibaba.excel.EasyExcel.write(out,
                com.kk.stumanager.modules.assess.dto.AssessRecordImport.class).sheet().doWrite(List.of(ok, bad, selfRow));

        // Act：切到院长（dean 恒放行；辅导员/学生管理员为正式授权角色）
        loginDean();
        var result = assessService.importRecords(schemeId,
                new java.io.ByteArrayInputStream(out.toByteArray()));

        // Assert：1 成功 2 失败（指标不存在 + 自评被拒），错误信息定位到行号与原因；合法行已落库
        assertThat(result.getTotal()).isEqualTo(3);
        assertThat(result.getSuccess()).isEqualTo(1);
        assertThat(result.getFail()).isEqualTo(2);
        assertThat(result.getErrors()).hasSize(2);
        assertThat(result.getErrors().get(0)).contains("第 3 行").contains("指标编码不存在");
        assertThat(result.getErrors().get(1)).contains("第 4 行").contains("自评");
        assertThat(assessRecordMapper.findBySchemeAndStudent(schemeId, s.studentId())).hasSize(1);
    }
}
