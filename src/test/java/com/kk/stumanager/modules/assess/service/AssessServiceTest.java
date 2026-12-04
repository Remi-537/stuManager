package com.kk.stumanager.modules.assess.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.modules.pu.entity.PuImport;
import com.kk.stumanager.modules.pu.entity.PuImportCategory;
import com.kk.stumanager.modules.pu.entity.PuCategory;
import com.kk.stumanager.modules.pu.mapper.PuImportCategoryMapper;
import com.kk.stumanager.modules.pu.mapper.PuImportMapper;
import com.kk.stumanager.modules.pu.service.PuImportService;
import org.springframework.jdbc.core.JdbcTemplate;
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
import java.util.ArrayList;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 综合素质测评实时计分测试。
 *
 * 守住的口径（docs/24-综合素质评价重构设计.md）：
 * ① A/C/D/E = 基础分 60 + 已生效截图 PU，PU 不折算、不封顶；B 暂按 0 分计入 40%；
 * ② 只统计本学年已生效（status=3）的截图分类；待审核、驳回、失败、替换与其它类别不进五维；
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

    @Autowired private AssessService assessService;
    @Autowired private PuImportMapper imports;
    @Autowired private PuImportCategoryMapper categories;
    @Autowired private PuImportService puImportService;
    @Autowired private JdbcTemplate jdbc;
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
    @DisplayName("五维计分-只累加本学年已生效截图 PU，B 维按 0 分计")
    void scorePage_shouldComputeFiveDimensionsFromApprovedScreenshotsOnly() {
        String academicYear = currentAcademicYear();
        String studentNo = newStudentNo();
        Long studentId = createStudent(studentNo, "综测计分学生");

        insertScreenshot(studentId, academicYear, 3,
                Map.of(4, "10", 8, "5", 2, "8", 1, "45", 3, "20", 9, "100"));
        // 未生效与非本学年的识别分值均不得进入综测。
        for (int status : List.of(2, 4, 5, 6)) {
            insertScreenshot(studentId, academicYear, status, Map.of(4, "100"));
        }
        insertScreenshot(studentId, "2000-2001", 3, Map.of(6, "50"));

        AssessScorePageVO page = assessService.scorePage(queryFor(studentNo));
        assertThat(page.getAcademicYear()).isEqualTo(academicYear);
        assertThat(page.getFormulaText()).contains("A×20%", "B×40%", "E×20%");
        assertThat(page.getCultureNote()).contains("未录入", "最终成绩");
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

        // 其它类别与未生效记录不得计入综测PU合计
        assertThat(record.getPuTotal()).isNotEqualByComparingTo("238.00");
    }

    @Test
    @DisplayName("查询筛选-学院/班级/关键字只影响展示，排名仍按全量花名册")
    void scorePage_shouldFilterByCollegeAndClassWithoutChangingRanks() {
        String studentNo = newStudentNo();
        Long studentId = createStudent(studentNo, "筛选测试学生");
        insertScreenshot(studentId, currentAcademicYear(), 3, Map.of(4, "12"));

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
        insertScreenshot(studentId, currentAcademicYear(), 3, Map.of(4, "10"));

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

    /** 构造真实的九类识别结果；生效记录必须经过待审核到通过的状态更新。 */
    private Long insertScreenshot(Long studentId, String year, int status, Map<Integer, String> scores) {
        PuImport item = new PuImport();
        item.setStudentId(studentId);
        item.setUserId(stuStudentService.findById(studentId).getUserId());
        item.setAcademicYear(year);
        item.setFileUrl("/api-dev/file/view/test/pu.png");
        item.setFileName("pu.png");
        item.setFileSize(100);
        item.setStatus(status == 3 ? 2 : status);
        imports.insert(item);
        List<PuImportCategory> rows = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int category = 1; category <= 9; category++) {
            BigDecimal score = new BigDecimal(scores.getOrDefault(category, "0"));
            PuImportCategory row = new PuImportCategory();
            row.setImportId(item.getId());
            row.setPuCategory(category);
            row.setCategoryName(PuCategory.textOf(category));
            row.setPuScore(score);
            row.setMappingVersion("V2");
            row.setDimensionCode(jdbc.queryForObject(
                    "SELECT dimension_code FROM assess_pu_category_mapping WHERE mapping_version='V2' AND pu_category=?",
                    String.class, category));
            rows.add(row);
            total = total.add(score);
        }
        categories.insertBatch(rows);
        jdbc.update("UPDATE pu_import SET total_pu=?, identity_status=1 WHERE id=?", total, item.getId());
        if (status == 3) {
            puImportService.approve(item.getId(), "测试审核通过");
            assertThat(imports.findById(item.getId()).getStatus()).isEqualTo(3);
        }
        return item.getId();
    }

    @Test
    @DisplayName("无截图记录时仅获得基础分36分")
    void noScreenshot_shouldHaveBaseScoreOnly() {
        String no = newStudentNo();
        Long student = createStudent(no, "无截图学生");
        AssessScoreVO score = findRecord(assessService.scorePage(queryFor(no)), student);
        assertThat(score.getTotalScore()).isEqualByComparingTo("36.00");
        assertThat(score.getPuTotal()).isZero();
    }

    @Test
    @DisplayName("旧截图替换后仅新生效记录参与计分")
    void replacedScreenshot_shouldNotDoubleCount() {
        String no = newStudentNo();
        Long student = createStudent(no, "截图替换学生");
        String year = currentAcademicYear();
        Long previous = insertScreenshot(student, year, 3, Map.of(4, "100"));
        insertScreenshot(student, year, 3, Map.of(4, "10"));
        assertThat(imports.findById(previous).getStatus()).isEqualTo(6);
        AssessScoreVO score = findRecord(assessService.scorePage(queryFor(no)), student);
        assertThat(score.getTotalScore()).isEqualByComparingTo("38.00");
        assertThat(score.getPuTotal()).isEqualByComparingTo("10.00");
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
