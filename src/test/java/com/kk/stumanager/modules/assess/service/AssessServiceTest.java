package com.kk.stumanager.modules.assess.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.modules.activity.entity.ActPuLedger;
import com.kk.stumanager.modules.activity.mapper.ActPuLedgerMapper;
import com.kk.stumanager.modules.assess.dto.AssessScoreQuery;
import com.kk.stumanager.modules.assess.vo.AssessScoreDimensionVO;
import com.kk.stumanager.modules.assess.vo.AssessScorePageVO;
import com.kk.stumanager.modules.assess.vo.AssessScoreVO;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.service.StuStudentService;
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
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 综合素质测评实时计分测试。
 *
 * 守住的口径（docs/24-综合素质评价重构设计.md）：
 * ① A/C/D/E = 基础分 60 + 已到账 PU，PU 不折算、不封顶；B 暂按 0 分计入 40%；
 * ② 只统计本学年、活动来源、已到账（status=1）的流水；待发放/已撤销/非活动/未归类都不计；
 * ③ 总分 = Σ(维度得分 × 官方权重)，五维权重合计 100%；
 * ④ 参评范围为班级内全部在读学生，0 PU 学生也获得 36.00 分；
 * ⑤ 教师查询支持学院/班级/关键字筛选，排名不受筛选影响；
 * ⑥ 学生只能看到本人成绩，本人页与教师页排名一致。
 */
@SpringBootTest
@Transactional
@DisplayName("综合素质测评实时计分测试")
class AssessServiceTest {

    /** 测试库固定种子：班级 1 属于学院 1（信息学院） */
    private static final Long CLASS_ID = 1L;
    private static final Long COLLEGE_ID = 1L;
    private static final long MISSING_ID = 999_999L;
    private static final AtomicInteger SEQ = new AtomicInteger();
    private static final AtomicLong SOURCE_SEQ = new AtomicLong(9_000_000L);

    @Autowired private AssessService assessService;
    @Autowired private ActPuLedgerMapper actPuLedgerMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private SysUserService sysUserService;

    @BeforeEach
    void initSaContext() {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        loginByUsername("admin");
    }

    @AfterEach
    void logoutAndClearContext() {
        StpUtil.logout();
        SaHolder.getContext().clearContext();
    }

    @Test
    @DisplayName("五维计分-只累加本学年已到账活动 PU，B 维待接入按 0 分计")
    void scorePage_shouldComputeFiveDimensionsFromIssuedPuOnly() {
        String academicYear = currentAcademicYear();
        String studentNo = newStudentNo();
        Long studentId = createStudent(studentNo, "综测计分学生");

        insertLedger(studentId, 4, 1, "10", academicYear, 1);
        insertLedger(studentId, 8, 1, "5", academicYear, 1);
        insertLedger(studentId, 2, 1, "8", academicYear, 1);
        insertLedger(studentId, 1, 1, "45", academicYear, 1);
        insertLedger(studentId, 3, 1, "20", academicYear, 1);
        // 以下流水都不该进分：待发放 / 已撤销 / 未归类 / 非活动来源 / 非本学年
        insertLedger(studentId, 4, 1, "100", academicYear, 0);
        insertLedger(studentId, 4, 1, "100", academicYear, 2);
        insertLedger(studentId, 9, 1, "100", academicYear, 1);
        insertLedger(studentId, 5, 2, "50", academicYear, 1);
        insertLedger(studentId, 6, 1, "50", "2000-2001", 1);

        AssessScorePageVO page = assessService.scorePage(queryFor(studentNo));
        assertThat(page.getAcademicYear()).isEqualTo(academicYear);
        assertThat(page.getFormulaText()).contains("A×20%", "B×40%", "E×20%");
        assertThat(page.getCultureNote()).contains("待接入");
        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getAverageScore()).isEqualByComparingTo("48.30");
        assertThat(page.getMaxScore()).isEqualByComparingTo("48.30");
        assertThat(page.getMinScore()).isEqualByComparingTo("48.30");

        AssessScoreVO record = page.getRecords().get(0);
        assertThat(record.getStudentId()).isEqualTo(studentId);
        assertThat(record.getTotalScore()).isEqualByComparingTo("48.30");
        assertThat(record.getPuTotal()).isEqualByComparingTo("88.00");
        assertThat(record.getClassRank()).isNotNull();
        assertThat(record.getCollegeRank()).isNotNull();

        Map<String, AssessScoreDimensionVO> dimensions = record.getDimensions().stream()
                .collect(Collectors.toMap(AssessScoreDimensionVO::getDimensionCode, Function.identity()));
        assertThat(dimensions).hasSize(5);
        assertDimension(dimensions.get("IDEAL"), "A", "60.00", "15.00", "75.00", "20.00", "15.0000");
        assertDimension(dimensions.get("SUNNY"), "C", "60.00", "8.00", "68.00", "10.00", "6.8000");
        // 45 PU 直接叠加：维度 105 分，证明不封顶
        assertDimension(dimensions.get("TALENT"), "D", "60.00", "45.00", "105.00", "10.00", "10.5000");
        assertDimension(dimensions.get("CAREER"), "E", "60.00", "20.00", "80.00", "20.00", "16.0000");

        AssessScoreDimensionVO culture = dimensions.get("CULTURE");
        assertThat(culture.getLetter()).isEqualTo("B");
        assertThat(culture.getPending()).isTrue();
        assertThat(culture.getRawValue()).isNull();
        assertThat(culture.getScore()).isEqualByComparingTo("0.00");
        assertThat(culture.getWeightedScore()).isEqualByComparingTo("0.0000");

        AssessScoreDimensionVO ideal = dimensions.get("IDEAL");
        assertThat(ideal.getPuDetails()).hasSize(2);
        assertThat(ideal.getPuDetails())
                .extracting(detail -> detail.getPuCategory())
                .containsExactly(4, 8);
        assertThat(ideal.getPuDetails())
                .extracting(detail -> detail.getPuScore())
                .containsExactly(new BigDecimal("10.00"), new BigDecimal("5.00"));
        assertThat(ideal.getPuDetails())
                .allSatisfy(detail -> assertThat(detail.getItemCount()).isEqualTo(1));

        // 排除的流水若被计入，PU 合计会明显不同
        assertThat(record.getPuTotal()).isNotEqualByComparingTo("238.00");
    }

    @Test
    @DisplayName("查询筛选-学院/班级/关键字只影响展示，排名仍按全量花名册")
    void scorePage_shouldFilterByCollegeAndClassWithoutChangingRanks() {
        String studentNo = newStudentNo();
        Long studentId = createStudent(studentNo, "筛选测试学生");
        insertLedger(studentId, 4, 1, "12", currentAcademicYear(), 1);

        AssessScoreVO listed = findRecord(assessService.scorePage(queryFor(studentNo)), studentId);
        assertThat(listed).isNotNull();

        AssessScoreQuery filters = new AssessScoreQuery();
        filters.setKeyword(studentNo);
        filters.setFilterCollegeId(COLLEGE_ID);
        filters.setFilterClassId(CLASS_ID);
        filters.setPageSize(100);
        AssessScorePageVO matched = assessService.scorePage(filters);
        assertThat(matched.getTotal()).isEqualTo(1);
        // 筛选后的排名必须与未筛选时一致：排名在筛选前按全班/全院计算
        assertThat(matched.getRecords().get(0).getClassRank()).isEqualTo(listed.getClassRank());
        assertThat(matched.getRecords().get(0).getCollegeRank()).isEqualTo(listed.getCollegeRank());

        AssessScoreQuery wrongCollege = new AssessScoreQuery();
        wrongCollege.setKeyword(studentNo);
        wrongCollege.setFilterCollegeId(MISSING_ID);
        assertThat(assessService.scorePage(wrongCollege).getTotal()).isZero();

        AssessScoreQuery wrongClass = new AssessScoreQuery();
        wrongClass.setKeyword(studentNo);
        wrongClass.setFilterClassId(MISSING_ID);
        assertThat(assessService.scorePage(wrongClass).getTotal()).isZero();
    }

    @Test
    @DisplayName("数据范围-学生只能看到本人，本人页与教师页排名一致")
    void myScore_shouldReturnOnlySelfWithConsistentRanks() {
        String studentNo = newStudentNo();
        Long studentId = createStudent(studentNo, "学生自查");
        insertLedger(studentId, 4, 1, "10", currentAcademicYear(), 1);

        loginStudent(studentId);
        AssessScoreVO me = assessService.myScore(null);
        assertThat(me).isNotNull();
        assertThat(me.getStudentId()).isEqualTo(studentId);
        // 36.00 基础总分 + 10 PU × A 维 20% = 38.00
        assertThat(me.getTotalScore()).isEqualByComparingTo("38.00");
        assertThat(me.getPuTotal()).isEqualByComparingTo("10.00");
        assertThat(me.getClassRank()).isNotNull();
        assertThat(me.getCollegeRank()).isNotNull();

        // 学生调分页接口时，服务端强制收敛为本人
        AssessScorePageVO selfPage = assessService.scorePage(new AssessScoreQuery());
        assertThat(selfPage.getTotal()).isEqualTo(1);
        assertThat(selfPage.getRecords().get(0).getStudentId()).isEqualTo(studentId);

        loginByUsername("admin");
        AssessScoreVO teacherView = findRecord(
                assessService.scorePage(queryFor(studentNo)), studentId);
        assertThat(teacherView).isNotNull();
        assertThat(me.getClassRank()).isEqualTo(teacherView.getClassRank());
        assertThat(me.getCollegeRank()).isEqualTo(teacherView.getCollegeRank());
    }

    // ==================== 断言 / 数据构造 ====================

    private void assertDimension(AssessScoreDimensionVO dimension, String letter, String base,
                                 String raw, String score, String weight, String weighted) {
        assertThat(dimension).isNotNull();
        assertThat(dimension.getLetter()).isEqualTo(letter);
        assertThat(dimension.getPending()).isFalse();
        assertThat(dimension.getBaseScore()).isEqualByComparingTo(base);
        assertThat(dimension.getRawValue()).isEqualByComparingTo(raw);
        assertThat(dimension.getScore()).isEqualByComparingTo(score);
        assertThat(dimension.getWeight()).isEqualByComparingTo(weight);
        assertThat(dimension.getWeightedScore()).isEqualByComparingTo(weighted);
    }

    private AssessScoreVO findRecord(AssessScorePageVO page, Long studentId) {
        return page.getRecords().stream()
                .filter(record -> studentId.equals(record.getStudentId()))
                .findFirst()
                .orElse(null);
    }

    private AssessScoreQuery queryFor(String keyword) {
        AssessScoreQuery query = new AssessScoreQuery();
        query.setKeyword(keyword);
        query.setPageSize(100);
        return query;
    }

    private String newStudentNo() {
        return "ASM" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    /** 以 admin 身份建档（会顺带建登录账号），返回学生 ID */
    private Long createStudent(String studentNo, String name) {
        StuStudentCreate dto = new StuStudentCreate();
        dto.setStudentNo(studentNo);
        dto.setName(name);
        dto.setGender(1);
        dto.setClassId(CLASS_ID);
        dto.setEnrollYear("2025");
        return stuStudentService.create(dto);
    }

    /**
     * 直接写 PU 流水：类别/维度快照按 V2 映射填写，但计分以 categorize 映射表为准。
     *
     * @param status 0 待发放 / 1 已到账 / 2 已撤销
     */
    private void insertLedger(Long studentId, int puCategory, int sourceType, String puScore,
                              String academicYear, int status) {
        ActPuLedger ledger = new ActPuLedger();
        ledger.setStudentId(studentId);
        ledger.setSourceType(sourceType);
        ledger.setSourceId(SOURCE_SEQ.incrementAndGet());
        ledger.setPuScore(new BigDecimal(puScore));
        ledger.setStatus(status);
        ledger.setOccurDate(LocalDate.now());
        ledger.setAcademicYear(academicYear);
        ledger.setPuCategory(puCategory);
        ledger.setMappingVersion("V2");
        ledger.setMappingStatus(status == 1 ? 1 : 0);
        ledger.setSnapshotTime(LocalDateTime.now());
        ledger.setCreateTime(LocalDateTime.now());
        actPuLedgerMapper.insert(ledger);
    }

    private void loginByUsername(String username) {
        StpUtil.login(sysUserService.findByUsername(username).getId());
    }

    private void loginStudent(Long studentId) {
        StpUtil.login(stuStudentService.findById(studentId).getUserId());
    }

    /** 与 AssessServiceImpl 保持同一口径：9/1 ~ 次年 8/31 */
    private static String currentAcademicYear() {
        LocalDate today = LocalDate.now();
        int year = today.getYear();
        return today.getMonthValue() >= 9 ? year + "-" + (year + 1) : (year - 1) + "-" + year;
    }

    /** 最小可用的响应 mock（Cookie 等操作为空实现，够 Sa-Token 内部调用即可） */
    private static class MockSaResponse implements SaResponse {
        @Override public Object getSource() { return null; }
        @Override public SaResponse setStatus(int sc) { return this; }
        @Override public SaResponse setHeader(String name, String value) { return this; }
        @Override public SaResponse addHeader(String name, String value) { return this; }
        @Override public Object redirect(String url) { return null; }
    }
}
