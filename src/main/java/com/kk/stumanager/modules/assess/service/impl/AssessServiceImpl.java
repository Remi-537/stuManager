package com.kk.stumanager.modules.assess.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.assess.dto.AssessCultureScoreSaveDTO;
import com.kk.stumanager.modules.assess.entity.AssessCultureScore;
import com.kk.stumanager.modules.assess.mapper.AssessCultureScoreMapper;
import com.kk.stumanager.common.utils.AcademicYearUtils;
import com.kk.stumanager.modules.pu.entity.PuCategory;
import com.kk.stumanager.modules.assess.dto.AssessPuAggregateRow;
import com.kk.stumanager.modules.assess.dto.AssessRosterRow;
import com.kk.stumanager.modules.assess.dto.AssessScoreQuery;
import com.kk.stumanager.modules.assess.entity.AssessDimensionCode;
import com.kk.stumanager.modules.assess.entity.AssessMappingVersion;
import com.kk.stumanager.modules.assess.mapper.AssessPuQueryMapper;
import com.kk.stumanager.modules.assess.service.AssessService;
import com.kk.stumanager.modules.assess.vo.AssessScoreDimensionVO;
import com.kk.stumanager.modules.assess.vo.AssessScorePageVO;
import com.kk.stumanager.modules.assess.vo.AssessScorePuDetailVO;
import com.kk.stumanager.modules.assess.vo.AssessScoreVO;
import com.kk.stumanager.modules.assess.vo.AssessYearSummaryVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 综合素质测评：按当前学年已到账 PU 实时计算五维成绩与排名。
 *
 * 计分口径：
 *  - A/C/D/E 维度得分 = 基础分 60 + 已到账 PU（不封顶，负分归零）；
 *  - B 为按学生学年录入的最终成绩，未录入时暂按 0 分计入并标记；
 *  - 总分 = Σ(维度得分 × 权重)，排名按同班/同院全体参评学生计算。
 */
@Slf4j
@Service
public class AssessServiceImpl implements AssessService {

    /** 数据范围为空时的哨兵值（学院/学生 ID 恒为正，-1 永不匹配）。 */
    private static final long EMPTY_SCOPE = -1L;

    private static final String FORMULA_TEXT = "总分 = A×20% + B×40% + C×10% + D×10% + E×20%";
    private static final String CULTURE_NOTE = "博学多才文化素质（B，40%）由授权人员录入最终成绩；未录入暂按 0 分计入，不视为完整最终成绩";

    private final AssessPuQueryMapper assessPuQueryMapper;
    private final AssessCultureScoreMapper cultureScores;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysUserService sysUserService;

    public AssessServiceImpl(AssessPuQueryMapper assessPuQueryMapper,
                             AssessCultureScoreMapper cultureScores,
                             StuStudentService stuStudentService,
                             EduClassService eduClassService,
                             SysUserService sysUserService) {
        this.assessPuQueryMapper = assessPuQueryMapper;
        this.cultureScores = cultureScores;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
    }

    @Override
    public AssessScorePageVO scorePage(AssessScoreQuery query) {
        applyScope(query);
        boolean allYears = isAllYears(query.getAcademicYear());
        String requestedYear = normalizeYear(query.getAcademicYear());
        if (query.getClassIds() != null && query.getClassIds().isEmpty()) {
            return emptyScorePage(query, allYears, requestedYear);
        }
        List<String> years = allYears ? availableYears(query) : List.of(requestedYear);
        List<AssessRosterRow> roster = assessPuQueryMapper.findRosterByScope(
                query.getCollegeId(), query.getClassIds(), query.getUserId());

        List<LiveScoreRow> rows = new ArrayList<>();
        for (String year : years) {
            List<LiveScoreRow> yearRows = buildLiveScoreRows(roster, year,
                    query.getCollegeId(), query.getClassIds(), query.getUserId());
            rankLiveRows(yearRows);
            yearRows.forEach(row -> row.academicYear = year);
            rows.addAll(yearRows);
        }

        String keyword = query.getKeyword() == null
                ? "" : query.getKeyword().trim().toLowerCase(Locale.ROOT);
        List<LiveScoreRow> filtered = rows.stream()
                .filter(row -> query.getFilterCollegeId() == null
                        || query.getFilterCollegeId().equals(row.student.getCollegeId()))
                .filter(row -> query.getFilterClassId() == null
                        || query.getFilterClassId().equals(row.student.getClassId()))
                .filter(row -> keyword.isEmpty()
                        || containsIgnoreCase(row.student.getStudentName(), keyword)
                        || containsIgnoreCase(row.student.getStudentNo(), keyword))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        if (allYears) {
            filtered.sort(Comparator.comparing((LiveScoreRow row) -> row.academicYear,
                            Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(row -> row.collegeRank, Comparator.nullsLast(Integer::compareTo)));
        }

        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1
                ? 10 : Math.min(query.getPageSize(), 100);
        int from = Math.min((pageNum - 1) * pageSize, filtered.size());
        int to = Math.min(from + pageSize, filtered.size());

        AssessScorePageVO page = new AssessScorePageVO();
        page.setAcademicYear(allYears ? "全部学年" : requestedYear);
        page.setFormulaText(FORMULA_TEXT);
        page.setCultureNote(CULTURE_NOTE);
        page.setTotal(filtered.size());
        page.setAvailableYears(availableYears(query));
        page.setYearSummaries(yearSummaries(filtered));
        fillScoreSummary(page, filtered);
        page.setRecords(filtered.subList(from, to).stream()
                .map(this::toScoreVO)
                .toList());
        return page;
    }

    @Override
    public void saveCultureScore(AssessCultureScoreSaveDTO dto) {
        StpUtil.checkPermission("assess:culture:edit");
        String year = AcademicYearUtils.normalize(dto.getAcademicYear());
        BigDecimal score = dto.getScore();
        if (score == null || score.signum() < 0 || score.scale() > 2
                || score.compareTo(new BigDecimal("99999999.99")) > 0)
            throw new BusinessException("B 维度成绩须为非负数，最多八位整数、两位小数");
        AssessScoreQuery scope = new AssessScoreQuery();
        applyScope(scope);
        if (scope.getClassIds() != null && scope.getClassIds().isEmpty())
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在或不在可编辑范围内");
        boolean visible = assessPuQueryMapper.findRosterByScope(scope.getCollegeId(), scope.getClassIds(), scope.getUserId())
                .stream().anyMatch(row -> row.getStudentId().equals(dto.getStudentId()));
        if (!visible) throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在或不在可编辑范围内");
        AssessCultureScore value = new AssessCultureScore();
        value.setStudentId(dto.getStudentId());
        value.setAcademicYear(year);
        value.setScore(score.setScale(2, RoundingMode.UNNECESSARY));
        value.setUpdatedBy(StpUtil.getLoginIdAsLong());
        cultureScores.upsert(value);
        log.info("B维度成绩已保存: studentId={} year={} operator={}", dto.getStudentId(), year, value.getUpdatedBy());
    }

    @Override
    public AssessScoreVO myScore(String academicYear) {
        StuStudent student = currentStudent();
        if (student == null) {
            return null;
        }
        return scoreOf(student, normalizeYear(academicYear));
    }

    @Override
    public List<AssessScoreVO> myHistory() {
        StuStudent student = currentStudent();
        if (student == null) {
            return List.of();
        }
        List<String> years = new ArrayList<>(assessPuQueryMapper.findAcademicYearsByScope(
                null, null, student.getUserId()));
        String current = AcademicYearUtils.current();
        if (!years.contains(current)) {
            years.add(current);
        }
        years.sort(Comparator.reverseOrder());
        List<AssessScoreVO> records = new ArrayList<>(years.size());
        for (String year : years) {
            AssessScoreVO vo = scoreOf(student, year);
            if (vo != null) {
                records.add(vo);
            }
        }
        return records;
    }

    @Override
    public AssessScoreVO scoreOf(Long studentId, String academicYear) {
        StuStudent student = studentId == null ? null : stuStudentService.findByIdAny(studentId);
        if (student == null || student.getClassId() == null) {
            return null;
        }
        return scoreOf(student, normalizeYear(academicYear));
    }

    /** 学生本人档案（无档案返回 null）。 */
    private StuStudent currentStudent() {
        StuStudent student = stuStudentService.findByUserId(StpUtil.getLoginIdAsLong());
        return student == null || student.getClassId() == null ? null : student;
    }

    /** 计算某学生某学年的成绩（名次在同班/同院全体在册学生中计算）。 */
    private AssessScoreVO scoreOf(StuStudent student, String academicYear) {
        EduClassVO clazz;
        try {
            clazz = eduClassService.findById(student.getClassId());
        } catch (BusinessException e) {
            return null;
        }
        if (clazz == null) {
            return null;
        }
        Long collegeId = clazz.getCollegeId();
        List<AssessRosterRow> roster = collegeId == null
                ? assessPuQueryMapper.findRosterByScope(null, null, student.getUserId())
                : assessPuQueryMapper.findRosterByScope(collegeId, null, null);
        List<LiveScoreRow> rows = buildLiveScoreRows(roster, academicYear, collegeId, null,
                collegeId == null ? student.getUserId() : null);
        if (collegeId != null) {
            rankLiveRows(rows);
        }
        return rows.stream()
                .filter(row -> student.getId().equals(row.student.getStudentId()))
                .findFirst()
                .map(row -> {
                    row.academicYear = academicYear;
                    return toScoreVO(row);
                })
                .orElse(null);
    }

    private AssessScorePageVO emptyScorePage(AssessScoreQuery query, boolean allYears, String requestedYear) {
        AssessScorePageVO page = new AssessScorePageVO();
        page.setAcademicYear(allYears ? "全部学年" : requestedYear);
        page.setFormulaText(FORMULA_TEXT);
        page.setCultureNote(CULTURE_NOTE);
        page.setTotal(0);
        page.setAvailableYears(List.of(AcademicYearUtils.current()));
        page.setYearSummaries(List.of());
        page.setRecords(List.of());
        return page;
    }

    /** “全部学年”与具体学年的可选学年列表（倒序；当前学年恒在）。 */
    private List<String> availableYears(AssessScoreQuery query) {
        List<String> years = new ArrayList<>(assessPuQueryMapper.findAcademicYearsByScope(
                query.getCollegeId(), query.getClassIds(), query.getUserId()));
        String current = AcademicYearUtils.current();
        if (!years.contains(current)) {
            years.add(current);
        }
        years.sort(Comparator.reverseOrder());
        return years;
    }

    private boolean isAllYears(String academicYear) {
        return academicYear != null && "all".equalsIgnoreCase(academicYear.trim());
    }

    /** 空 → 当前学年；all → 当前学年（仅用于缺省占位）；其他必须是合法学年。 */
    private String normalizeYear(String academicYear) {
        if (academicYear == null || academicYear.isBlank()
                || "all".equalsIgnoreCase(academicYear.trim())) {
            return AcademicYearUtils.current();
        }
        return AcademicYearUtils.normalize(academicYear);
    }

    private List<AssessYearSummaryVO> yearSummaries(List<LiveScoreRow> rows) {
        Map<String, List<LiveScoreRow>> byYear = new java.util.LinkedHashMap<>();
        for (LiveScoreRow row : rows) {
            byYear.computeIfAbsent(row.academicYear, key -> new ArrayList<>()).add(row);
        }
        List<AssessYearSummaryVO> summaries = new ArrayList<>(byYear.size());
        byYear.forEach((year, list) -> {
            AssessYearSummaryVO summary = new AssessYearSummaryVO();
            summary.setAcademicYear(year);
            summary.setStudentCount(list.size());
            BigDecimal sum = BigDecimal.ZERO;
            BigDecimal max = null;
            BigDecimal min = null;
            for (LiveScoreRow row : list) {
                sum = sum.add(row.total);
                max = max == null || row.total.compareTo(max) > 0 ? row.total : max;
                min = min == null || row.total.compareTo(min) < 0 ? row.total : min;
            }
            summary.setAverageScore(sum.divide(BigDecimal.valueOf(list.size()), 2, RoundingMode.HALF_UP));
            summary.setMaxScore(max);
            summary.setMinScore(min);
            summaries.add(summary);
        });
        summaries.sort(Comparator.comparing(AssessYearSummaryVO::getAcademicYear).reversed());
        return summaries;
    }

    private List<LiveScoreRow> buildLiveScoreRows(List<AssessRosterRow> roster, String academicYear,
                                                  Long collegeId, List<Long> classIds, Long userId) {
        if (roster.isEmpty()) {
            return List.of();
        }
        Map<Long, BigDecimal> cultureByStudent = new HashMap<>();
        for (AssessCultureScore culture : cultureScores.findByStudents(academicYear,
                roster.stream().map(AssessRosterRow::getStudentId).toList()))
            cultureByStudent.put(culture.getStudentId(), culture.getScore());
        Map<Long, Map<String, List<AssessPuAggregateRow>>> puByStudentDim = new HashMap<>();
        for (AssessPuAggregateRow aggregate : assessPuQueryMapper.findIssuedAggregatesByScope(
                academicYear, AssessMappingVersion.CURRENT, collegeId, classIds, userId)) {
            puByStudentDim.computeIfAbsent(aggregate.getStudentId(), key -> new HashMap<>())
                    .computeIfAbsent(aggregate.getDimensionCode(), key -> new ArrayList<>())
                    .add(aggregate);
        }

        List<LiveScoreRow> rows = new ArrayList<>(roster.size());
        for (AssessRosterRow student : roster) {
            Map<String, List<AssessPuAggregateRow>> byDimension =
                    puByStudentDim.getOrDefault(student.getStudentId(), Map.of());
            BigDecimal total = BigDecimal.ZERO;
            BigDecimal puTotal = BigDecimal.ZERO;
            List<AssessScoreDimensionVO> dimensions = new ArrayList<>(AssessDimensionCode.values().length);
            for (AssessDimensionCode code : AssessDimensionCode.ordered()) {
                BigDecimal weight = code.getDefaultWeight();
                BigDecimal base = code.getBaseScore();
                boolean manual = !code.isPuDimension();
                boolean pending = manual && !cultureByStudent.containsKey(student.getStudentId());
                BigDecimal raw = null;
                BigDecimal score;
                List<AssessScorePuDetailVO> puDetails = new ArrayList<>();
                if (manual) {
                    raw = cultureByStudent.get(student.getStudentId());
                    score = nullToZero(raw).setScale(2, RoundingMode.HALF_UP);
                } else {
                    BigDecimal rawSum = BigDecimal.ZERO;
                    for (AssessPuAggregateRow aggregate : byDimension.getOrDefault(code.getCode(), List.of())) {
                        BigDecimal value = nullToZero(aggregate.getPuScore());
                        rawSum = rawSum.add(value);
                        AssessScorePuDetailVO detail = new AssessScorePuDetailVO();
                        detail.setPuCategory(aggregate.getPuCategory());
                        detail.setCategoryName(PuCategory.textOf(aggregate.getPuCategory()));
                        detail.setPuScore(value.setScale(2, RoundingMode.HALF_UP));
                        detail.setItemCount(aggregate.getItemCount() == null ? 0 : aggregate.getItemCount());
                        puDetails.add(detail);
                    }
                    puDetails.sort(Comparator.comparing(AssessScorePuDetailVO::getPuCategory,
                            Comparator.nullsLast(Integer::compareTo)));
                    if (rawSum.compareTo(BigDecimal.ZERO) < 0) {
                        rawSum = BigDecimal.ZERO;
                    }
                    raw = rawSum.setScale(2, RoundingMode.HALF_UP);
                    score = nullToZero(base).add(raw).setScale(2, RoundingMode.HALF_UP);
                    puTotal = puTotal.add(raw);
                }
                BigDecimal weighted = score.multiply(nullToZero(weight))
                        .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
                total = total.add(weighted);

                AssessScoreDimensionVO dimension = new AssessScoreDimensionVO();
                dimension.setDimensionCode(code.getCode());
                dimension.setDimensionName(code.getName());
                dimension.setLetter(code.getLetter());
                dimension.setRawValue(raw);
                dimension.setBaseScore(base);
                dimension.setScore(score);
                dimension.setWeight(weight);
                dimension.setWeightedScore(weighted);
                dimension.setStatus(pending ? 1 : 0);
                dimension.setStatusText(pending ? "未录入（暂按 0 分计入）" : manual ? "已录入" : "PU 自动计分");
                dimension.setPending(pending);
                dimension.setScoreSourceText(manual
                        ? pending ? "B 维度最终成绩未录入，暂按 0 分计入" : "授权人员录入的最终 B 维度成绩"
                        : "PU 自动计分（基础分 " + base.stripTrailingZeros().toPlainString() + "）");
                dimension.setPuDetails(puDetails);
                dimensions.add(dimension);
            }
            LiveScoreRow row = new LiveScoreRow();
            row.student = student;
            row.total = total.setScale(2, RoundingMode.HALF_UP);
            row.puTotal = puTotal.setScale(2, RoundingMode.HALF_UP);
            row.dimensions = dimensions;
            rows.add(row);
        }
        return rows;
    }

    private void rankLiveRows(List<LiveScoreRow> rows) {
        Map<Long, List<LiveScoreRow>> byClass = new HashMap<>();
        Map<Long, List<LiveScoreRow>> byCollege = new HashMap<>();
        for (LiveScoreRow row : rows) {
            if (row.student.getClassId() != null) {
                byClass.computeIfAbsent(row.student.getClassId(), key -> new ArrayList<>()).add(row);
            }
            if (row.student.getCollegeId() != null) {
                byCollege.computeIfAbsent(row.student.getCollegeId(), key -> new ArrayList<>()).add(row);
            }
        }
        rankLiveGroup(byClass, true);
        rankLiveGroup(byCollege, false);
    }

    private void rankLiveGroup(Map<Long, List<LiveScoreRow>> groups, boolean byClass) {
        for (List<LiveScoreRow> group : groups.values()) {
            group.sort(Comparator.comparing((LiveScoreRow row) -> row.total).reversed());
            int rank = 0;
            BigDecimal prev = null;
            for (int i = 0; i < group.size(); i++) {
                LiveScoreRow row = group.get(i);
                if (prev == null || row.total.compareTo(prev) != 0) {
                    rank = i + 1;
                }
                if (byClass) {
                    row.classRank = rank;
                } else {
                    row.collegeRank = rank;
                }
                prev = row.total;
            }
        }
    }

    private void fillScoreSummary(AssessScorePageVO page, List<LiveScoreRow> rows) {
        if (rows.isEmpty()) {
            return;
        }
        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal max = null;
        BigDecimal min = null;
        for (LiveScoreRow row : rows) {
            sum = sum.add(row.total);
            max = max == null || row.total.compareTo(max) > 0 ? row.total : max;
            min = min == null || row.total.compareTo(min) < 0 ? row.total : min;
        }
        page.setAverageScore(sum.divide(BigDecimal.valueOf(rows.size()), 2, RoundingMode.HALF_UP));
        page.setMaxScore(max);
        page.setMinScore(min);
    }

    private AssessScoreVO toScoreVO(LiveScoreRow row) {
        AssessScoreVO vo = new AssessScoreVO();
        vo.setStudentId(row.student.getStudentId());
        vo.setStudentNo(row.student.getStudentNo());
        vo.setStudentName(row.student.getStudentName());
        vo.setClassId(row.student.getClassId());
        vo.setClassName(row.student.getClassName());
        vo.setCollegeId(row.student.getCollegeId());
        vo.setCollegeName(row.student.getCollegeName());
        vo.setAcademicYear(row.academicYear);
        vo.setTotalScore(row.total);
        vo.setPuTotal(row.puTotal);
        vo.setClassRank(row.classRank);
        vo.setCollegeRank(row.collegeRank);
        vo.setDimensions(row.dimensions);
        return vo;
    }

    /** 读路径数据范围：admin 全量 / 院长书记本院 / 辅导员本班 / 学生本人。 */
    private void applyScope(AssessScoreQuery query) {
        // 内部范围字段不接受前端传参，避免请求参数混入数据范围
        query.setCollegeId(null);
        query.setClassIds(null);
        query.setUserId(null);
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) {
            return;
        }
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            query.setCollegeId(me != null && me.getCollegeId() != null ? me.getCollegeId() : EMPTY_SCOPE);
            return;
        }
        if (roles.contains("counselor")) {
            query.setClassIds(eduClassService.findClassIdsOrNone(userId));
            return;
        }
        StuStudent student = stuStudentService.findByUserId(userId);
        if (StpUtil.hasPermission("assess:culture:edit")) {
            query.setClassIds(student != null && student.getClassId() != null
                    ? List.of(student.getClassId()) : List.of());
            return;
        }
        // 花名册按 sys_user.id 过滤，不能用学生主键
        query.setUserId(student != null && student.getUserId() != null ? student.getUserId() : EMPTY_SCOPE);
    }

    private static boolean containsIgnoreCase(String value, String lowerKeyword) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(lowerKeyword);
    }

    private static BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 学年口径：9/1 ~ 次年 8/31，与 PU 截图批次的 academic_year 保持一致。 */
    private static class LiveScoreRow {
        AssessRosterRow student;
        String academicYear;
        BigDecimal total;
        BigDecimal puTotal;
        Integer classRank;
        Integer collegeRank;
        List<AssessScoreDimensionVO> dimensions;
    }
}
