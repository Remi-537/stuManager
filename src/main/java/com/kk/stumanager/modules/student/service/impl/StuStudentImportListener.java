package com.kk.stumanager.modules.student.service.impl;

import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.student.entity.StudentPoliticalStatus;
import com.kk.stumanager.common.exception.MissingClassException;
import com.kk.stumanager.common.utils.NameNormalizer;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.dto.StuStudentImport;
import com.kk.stumanager.modules.student.dto.StuStudentImportResult;
import com.kk.stumanager.modules.student.entity.EduClass;
import com.kk.stumanager.modules.student.entity.EduCollege;
import com.kk.stumanager.modules.student.entity.EduMajor;
import com.kk.stumanager.modules.student.mapper.EduClassMapper;
import com.kk.stumanager.modules.student.mapper.EduCollegeMapper;
import com.kk.stumanager.modules.student.mapper.EduMajorMapper;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysUserService;
import com.kk.stumanager.modules.system.vo.InitialCredentialVO;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 学生导入监听器。
 *
 * 处理流程：
 * 1. 清洗每个单元格的首尾空格/特殊符号；
 * 2. 跳过整行空白；
 * 3. 文件内查重（学号/考生号/证件号/通知书编号）；
 * 4. 班级、院系、专业按"编码或名称"解析并校验一致性；
 * 5. 格式校验（出生日期、手机号、证件号、邮编、成绩、志愿号）；
 * 6. dryRun 只校验不落库；正式导入逐行独立事务建档。
 *
 * 性能：构造时一次性把全部未删除的学院/专业/班级加载到内存 Map，
 * 每行只做 O(1) 查找，避免 N 行 × 3~4 次 DB 查询导致的超时。
 */
@Slf4j
public class StuStudentImportListener extends AnalysisEventListener<StuStudentImport> {

    private final StuStudentService stuStudentService;
    private final SysUserService sysUserService;
    private final EduClassMapper eduClassMapper;
    private final EduCollegeMapper eduCollegeMapper;
    private final EduMajorMapper eduMajorMapper;
    private final boolean dryRun;
    /** 用户确认后的"原班级名称 → 实际班级 ID"映射 */
    private final Map<String, Long> classMappings;

    // 预加载缓存：按名称聚合（同名多条时取 List，由调用方消歧）
    private final Map<String, List<EduClass>> classByName = new HashMap<>();
    private final Map<String, List<EduCollege>> collegeByName = new HashMap<>();
    private final Map<String, List<EduMajor>> majorByName = new HashMap<>();

    private final Set<String> seenStudentNos = new HashSet<>();
    private final Set<String> seenCandidateNos = new HashSet<>();
    private final Set<String> seenIdNumbers = new HashSet<>();
    private final Set<String> seenNoticeNos = new HashSet<>();

    @Getter
    private final StuStudentImportResult result = new StuStudentImportResult();

    public StuStudentImportListener(StuStudentService stuStudentService, SysUserService sysUserService,
                                    EduClassMapper eduClassMapper, EduCollegeMapper eduCollegeMapper,
                                    EduMajorMapper eduMajorMapper, boolean dryRun) {
        this(stuStudentService, sysUserService, eduClassMapper, eduCollegeMapper, eduMajorMapper,
                dryRun, Map.of());
    }

    public StuStudentImportListener(StuStudentService stuStudentService, SysUserService sysUserService,
                                    EduClassMapper eduClassMapper, EduCollegeMapper eduCollegeMapper,
                                    EduMajorMapper eduMajorMapper, boolean dryRun,
                                    Map<String, Long> classMappings) {
        this.stuStudentService = stuStudentService;
        this.sysUserService = sysUserService;
        this.eduClassMapper = eduClassMapper;
        this.eduCollegeMapper = eduCollegeMapper;
        this.eduMajorMapper = eduMajorMapper;
        this.dryRun = dryRun;
        this.classMappings = classMappings == null ? Map.of() : classMappings;
        // 一次性预加载全部未删除的院系/专业/班级（全校规模可控，避免每行一次 SQL）
        long start = System.currentTimeMillis();
        for (EduCollege c : eduCollegeMapper.findAllActive()) {
            String key = nameKey(c.getCollegeName());
            if (key != null) collegeByName.computeIfAbsent(key, k -> new ArrayList<>()).add(c);
        }
        for (EduMajor m : eduMajorMapper.findAllActive()) {
            String key = nameKey(m.getMajorName());
            if (key != null) majorByName.computeIfAbsent(key, k -> new ArrayList<>()).add(m);
        }
        for (EduClass c : eduClassMapper.findAllActive()) {
            String key = nameKey(c.getClassName());
            if (key != null) classByName.computeIfAbsent(key, k -> new ArrayList<>()).add(c);
        }
        log.info("导入预加载完成：学院 {} 个、专业 {} 个、班级 {} 个，耗时 {} ms",
                collegeByName.size(), majorByName.size(), classByName.size(),
                System.currentTimeMillis() - start);
    }

    @Override
    public void invoke(StuStudentImport row, AnalysisContext context) {
        int excelRowNum = context.readRowHolder().getRowIndex() + 1;

        // ① 统一清洗；整行空白直接跳过，不参与统计
        cleanRow(row);
        if (isBlankRow(row)) {
            return;
        }
        result.setTotal(result.getTotal() + 1);

        try {
            mergeSchoolHeaders(row);
            // ② 硬前提：学号、姓名、班级（名称或编码）
            String studentNo = required(row.getStudentNo(), "学号");
            String name = required(row.getName(), "姓名");
            if (row.getClassName() == null) {
                throw new BusinessException("班级不能为空");
            }

            // ③ 文件内重复检测
            if (!seenStudentNos.add(studentNo)) {
                throw new BusinessException("文件内学号重复: " + studentNo);
            }
            if (row.getCandidateNo() != null && !seenCandidateNos.add(row.getCandidateNo())) {
                throw new BusinessException("文件内考生号重复: " + row.getCandidateNo());
            }
            String idNumber = normalizeIdNumber(row.getIdNumber(), row.getIdType());
            if (idNumber != null && !seenIdNumbers.add(idNumber)) {
                throw new BusinessException("文件内证件号码重复: " + idNumber);
            }
            if (row.getAdmissionNoticeNo() != null && !seenNoticeNos.add(row.getAdmissionNoticeNo())) {
                throw new BusinessException("文件内录取通知书编号重复: " + row.getAdmissionNoticeNo());
            }

            // ④ 性别 / 学籍状态
            Integer gender = translateGender(row.getGender());
            if (row.getGender() != null && gender == null) {
                throw new BusinessException("性别只能填 男/女/0/1/2");
            }
            // 新生录取数据默认在读；归档等状态由后续业务操作维护

            // ⑤ 班级 / 院系 / 专业解析与一致性校验
            Hierarchy hierarchy = resolveHierarchy(row, excelRowNum);

            // ⑥ 格式校验
            LocalDate birthDate = parseDate(row.getBirthDate(), "出生日期");
            LocalDate enrollmentDate = parseDate(row.getEnrollmentDate(), "入学日期");
            String grade = row.getEnrollYear();
            if (grade != null && !grade.matches("\\d{4}")) {
                throw new BusinessException("年级必须是4位年份");
            }
            if (grade != null && hierarchy.clazz().getGrade() != null
                    && !grade.equals(hierarchy.clazz().getGrade())) {
                throw new BusinessException("年级与所选班级年级不一致");
            }
            String politicalStatus = StudentPoliticalStatus.normalize(row.getPoliticalStatus());
            checkLength(row.getSchoolStudentId(), 100, "学号ID");
            checkLength(row.getCandidateSource(), 100, "考生来源");
            checkLength(row.getExamType(), 100, "考试类型");
            String phone1 = normalizePhone(row.getPhone1(), "手机号码");
            String phone2 = normalizePhone(row.getPhone2(), "联系手机2");
            String postalCode = normalizePostalCode(row.getPostalCode());
            Integer volunteerNo = parseInteger(row.getVolunteerNo(), "志愿号");
            BigDecimal admissionScore = parseDecimal(row.getAdmissionScore(), "投档成绩");
            BigDecimal totalScore = parseDecimal(row.getTotalScore(), "入学总分");
            BigDecimal infoTechScore = parseDecimal(row.getInformationTechnologyScore(), "信息技术");
            BigDecimal bonusScore = parseDecimal(row.getBonusScore(), "照顾分");
            BigDecimal cultureTotalScore = parseDecimal(row.getCultureTotalScore(), "文化总分");
            BigDecimal cultureAdmissionScore = parseDecimal(row.getCultureAdmissionScore(), "文化投档分");
            BigDecimal majorBaseScore = parseDecimal(row.getMajorBaseScore(), "专业基准分");

            // ⑦ dry-run：只校验学号是否被占用
            if (dryRun) {
                sysUserService.assertIdentifiersAvailable(studentNo, studentNo);
                result.setSuccess(result.getSuccess() + 1);
                return;
            }

            // ⑧ 行模型 → 建档 DTO
            StuStudentCreate dto = new StuStudentCreate();
            dto.setStudentNo(studentNo);
            dto.setName(name);
            dto.setGender(gender);
            dto.setBirthDate(birthDate);
            dto.setEnrollmentDate(enrollmentDate);
            dto.setEnrollYear(grade == null ? hierarchy.clazz().getGrade() : grade);
            dto.setEducationLevel(row.getEducationLevel());
            dto.setStudyLength(row.getStudyLength());
            dto.setNativePlace(row.getNativePlace());
            dto.setHomePhone(row.getHomePhone());
            dto.setSchoolStudentId(row.getSchoolStudentId());
            dto.setCandidateSource(row.getCandidateSource());
            dto.setExamType(row.getExamType());
            dto.setClassId(hierarchy.clazz().getId());
            dto.setPhone(phone1);
            dto.setPhone2(phone2);
            dto.setIdCard(idNumber);
            dto.setIdType(row.getIdType());
            dto.setSourceProvince(row.getSourceProvince());
            dto.setHighSchool(row.getHighSchool());
            dto.setHighSchoolCode(row.getHighSchoolCode());
            dto.setCandidateNo(row.getCandidateNo());
            dto.setAdmissionNoticeNo(row.getAdmissionNoticeNo());
            dto.setForeignLanguage(row.getForeignLanguage());
            dto.setSpecialty(row.getSpecialty());
            dto.setVolunteerNo(volunteerNo);
            dto.setAdmissionScore(admissionScore);
            dto.setCandidateType(row.getCandidateType());
            dto.setExamCategory(row.getExamCategory());
            dto.setCandidateCategory(row.getCandidateCategory());
            dto.setGraduationCategory(row.getGraduationCategory());
            dto.setNationality(row.getNationality());
            dto.setNationality1(row.getNationality1());
            dto.setPoliticalStatus(politicalStatus);
            dto.setHouseholdAddress(row.getHouseholdRegistration());
            dto.setContactAddress(firstNonBlank(row.getFamilyAddress(), row.getContactAddress()));
            dto.setPostalCode(postalCode);
            dto.setRecipient(row.getRecipient());
            dto.setRewardsPunishments(row.getRewardsPunishments());
            dto.setTotalScore(totalScore);
            dto.setInformationTechnologyScore(infoTechScore);
            dto.setBonusScore(bonusScore);
            dto.setCultureTotalScore(cultureTotalScore);
            dto.setCultureAdmissionScore(cultureAdmissionScore);
            dto.setMajorBaseScore(majorBaseScore);
            dto.setStatus(0);

            InitialCredentialVO credential = stuStudentService.createWithCredential(dto);
            result.setSuccess(result.getSuccess() + 1);
            result.addCredential(studentNo, name, credential.getInitialPassword());
        } catch (MissingClassException e) {
            result.addMissingClass(e.getMissingClass());
            fail(excelRowNum, row, e.getMessage());
        } catch (BusinessException e) {
            fail(excelRowNum, row, e.getMessage());
        }
    }

    /** 清洗一行中的全部文本字段 */
    private void cleanRow(StuStudentImport row) {
        row.setSchoolStudentId(clean(row.getSchoolStudentId()));
        row.setSchoolCollegeName(clean(row.getSchoolCollegeName()));
        row.setSchoolMajorName(clean(row.getSchoolMajorName()));
        row.setSchoolClassName(clean(row.getSchoolClassName()));
        row.setEducationLevel(clean(row.getEducationLevel()));
        row.setEnrollYear(clean(row.getEnrollYear()));
        row.setStudyLength(clean(row.getStudyLength()));
        row.setEnrollmentDate(clean(row.getEnrollmentDate()));
        row.setSchoolSourcePlace(clean(row.getSchoolSourcePlace()));
        row.setSchoolIdType(clean(row.getSchoolIdType()));
        row.setNativePlace(clean(row.getNativePlace()));
        row.setSchoolPhone(clean(row.getSchoolPhone()));
        row.setHomePhone(clean(row.getHomePhone()));
        row.setSchoolTotalScore(clean(row.getSchoolTotalScore()));
        row.setCandidateSource(clean(row.getCandidateSource()));
        row.setExamType(clean(row.getExamType()));
        row.setAdmissionNoticeNo(clean(row.getAdmissionNoticeNo()));
        row.setCandidateNo(clean(row.getCandidateNo()));
        row.setName(clean(row.getName()));
        row.setClassName(clean(row.getClassName()));
        row.setStudentNo(clean(row.getStudentNo()));
        row.setGender(clean(row.getGender()));
        row.setForeignLanguage(clean(row.getForeignLanguage()));
        row.setSourceProvince(clean(row.getSourceProvince()));
        row.setSpecialty(clean(row.getSpecialty()));
        row.setVolunteerNo(clean(row.getVolunteerNo()));
        row.setAdmissionScore(clean(row.getAdmissionScore()));
        row.setCollegeName(clean(row.getCollegeName()));
        row.setMajorName(clean(row.getMajorName()));
        row.setBirthDate(clean(row.getBirthDate()));
        row.setPoliticalStatus(clean(row.getPoliticalStatus()));
        row.setNationality(clean(row.getNationality()));
        row.setCandidateType(clean(row.getCandidateType()));
        row.setExamCategory(clean(row.getExamCategory()));
        row.setCandidateCategory(clean(row.getCandidateCategory()));
        row.setGraduationCategory(clean(row.getGraduationCategory()));
        row.setHighSchoolCode(clean(row.getHighSchoolCode()));
        row.setHighSchool(clean(row.getHighSchool()));
        row.setNationality1(clean(row.getNationality1()));
        row.setHouseholdRegistration(clean(row.getHouseholdRegistration()));
        row.setIdType(clean(row.getIdType()));
        row.setIdNumber(clean(row.getIdNumber()));
        row.setContactAddress(clean(row.getContactAddress()));
        row.setFamilyAddress(clean(row.getFamilyAddress()));
        row.setPostalCode(clean(row.getPostalCode()));
        row.setPhone1(clean(row.getPhone1()));
        row.setPhone2(clean(row.getPhone2()));
        row.setRecipient(clean(row.getRecipient()));
        row.setRewardsPunishments(clean(row.getRewardsPunishments()));
        row.setTotalScore(clean(row.getTotalScore()));
        row.setInformationTechnologyScore(clean(row.getInformationTechnologyScore()));
        row.setBonusScore(clean(row.getBonusScore()));
        row.setCultureTotalScore(clean(row.getCultureTotalScore()));
        row.setCultureAdmissionScore(clean(row.getCultureAdmissionScore()));
        row.setMajorBaseScore(clean(row.getMajorBaseScore()));
    }

    /** 新旧同义列同时存在时拒绝冲突值，不静默吞掉学校字段。 */
    private void mergeSchoolHeaders(StuStudentImport row) {
        row.setCollegeName(alias(row.getSchoolCollegeName(), row.getCollegeName(), "学院名称"));
        row.setMajorName(alias(row.getSchoolMajorName(), row.getMajorName(), "专业名称"));
        row.setClassName(alias(row.getSchoolClassName(), row.getClassName(), "班级名称"));
        row.setSourceProvince(alias(row.getSchoolSourcePlace(), row.getSourceProvince(), "生源地"));
        row.setIdType(alias(row.getSchoolIdType(), row.getIdType(), "证件类型"));
        row.setPhone1(alias(row.getSchoolPhone(), row.getPhone1(), "手机号码"));
        row.setTotalScore(alias(row.getSchoolTotalScore(), row.getTotalScore(), "入学总分"));
    }

    private String alias(String school, String legacy, String label) {
        if (school != null && legacy != null && !school.equals(legacy)) {
            throw new BusinessException(label + "的新旧表头值不一致，请保留一列或修正内容");
        }
        return school == null ? legacy : school;
    }

    private void checkLength(String value, int max, String label) {
        if (value != null && value.length() > max) throw new BusinessException(label + "不能超过" + max + "个字符");
    }

    /** 从班级名称前缀猜年级：23软件... → 2023；无法判断则返回空串 */
    private static String gradeSuggestion(String className) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d{2})").matcher(className);
        return m.find() ? "20" + m.group(1) : "";
    }

    /** 全空行（EasyExcel 对尾部空行也会回调） */
    private static boolean isBlankRow(StuStudentImport row) {
        return row.getName() == null && row.getStudentNo() == null
                && row.getClassName() == null && row.getSchoolClassName() == null && row.getSchoolStudentId() == null
                && row.getCandidateNo() == null && row.getIdNumber() == null
                && row.getPhone1() == null && row.getAdmissionNoticeNo() == null;
    }

    /** 解析班级/院系/专业名称，并做一致性校验 */
    private Hierarchy resolveHierarchy(StuStudentImport row, int rowNum) {
        EduClass clazz = resolveClass(row, rowNum);
        EduCollege college = resolveCollege(row);
        EduMajor major = resolveMajor(row, college, clazz);

        if (college != null && !college.getId().equals(clazz.getCollegeId())) {
            throw new BusinessException("班级 " + clazz.getClassName() + " 不属于院系 " + college.getCollegeName());
        }
        if (major != null && !major.getId().equals(clazz.getMajorId())) {
            throw new BusinessException("班级 " + clazz.getClassName() + " 不属于专业 " + major.getMajorName());
        }
        if (college != null && major != null && !major.getCollegeId().equals(college.getId())) {
            throw new BusinessException("专业 " + major.getMajorName() + " 不属于院系 " + college.getCollegeName());
        }
        return new Hierarchy(clazz, college, major);
    }

    private EduClass resolveClass(StuStudentImport row, int rowNum) {
        // 1) 优先走用户映射
        Long mappedId = classMappings.get(row.getClassName());
        if (mappedId != null) {
            // 映射出来的班级可能是用户刚刚新建的（预加载缓存里没有），这里单独查一次 DB
            EduClass mapped = eduClassMapper.findByIdAny(mappedId);
            if (mapped == null || (mapped.getDeleted() != null && mapped.getDeleted() == 1)) {
                throw new BusinessException("所选班级不存在或已删除: classId=" + mappedId);
            }
            return mapped;
        }

        // 2) 内存查找（构造时预加载，按名称归一化后匹配）
        List<EduClass> classes = classByName.getOrDefault(nameKey(row.getClassName()), List.of());
        if (classes.isEmpty()) {
            // 班级不存在：把院系/专业信息带回，前端据此选择已有班级或确认新建
            EduCollege college = resolveCollege(row);
            EduMajor major = resolveMajor(row, college, null);
            StuStudentImportResult.MissingClass missing = new StuStudentImportResult.MissingClass();
            missing.setClassName(row.getClassName());
            missing.setCollegeName(row.getCollegeName());
            missing.setMajorName(row.getMajorName());
            missing.setCollegeId(college == null ? null : college.getId());
            missing.setMajorId(major == null ? null : major.getId());
            missing.setGradeSuggestion(row.getEnrollYear() == null ? gradeSuggestion(row.getClassName()) : row.getEnrollYear());
            missing.getRowNumbers().add(rowNum);
            throw new MissingClassException(missing);
        }
        if (classes.size() == 1) return classes.get(0);

        // 3) 同名班级：用院系/专业消歧
        EduCollege college = resolveCollege(row);
        Long collegeId = college == null ? null : college.getId();
        Long majorId = null;
        if (row.getMajorName() != null) {
            List<EduMajor> majors = majorByName.getOrDefault(nameKey(row.getMajorName()), List.of());
            if (majors.size() == 1) majorId = majors.get(0).getId();
        }
        EduClass matched = null;
        for (EduClass c : classes) {
            if (collegeId != null && !collegeId.equals(c.getCollegeId())) continue;
            if (majorId != null && !majorId.equals(c.getMajorId())) continue;
            if (matched != null) {
                throw new BusinessException("班级名称不唯一，请补充院系/专业名称");
            }
            matched = c;
        }
        if (matched == null) {
            throw new BusinessException("班级名称不唯一，请补充院系/专业名称");
        }
        return matched;
    }

    private EduCollege resolveCollege(StuStudentImport row) {
        if (row.getCollegeName() == null) return null;
        List<EduCollege> colleges = collegeByName.getOrDefault(nameKey(row.getCollegeName()), List.of());
        if (colleges.isEmpty()) throw new BusinessException("学院不存在: " + row.getCollegeName());
        if (colleges.size() > 1) throw new BusinessException("学院名称不唯一，请联系管理员: " + row.getCollegeName());
        return colleges.get(0);
    }

    private EduMajor resolveMajor(StuStudentImport row, EduCollege college, EduClass clazz) {
        if (row.getMajorName() == null) return null;
        List<EduMajor> majors = new ArrayList<>(majorByName.getOrDefault(nameKey(row.getMajorName()), List.of()));
        if (college != null) {
            majors.removeIf(m -> !m.getCollegeId().equals(college.getId()));
        }
        if (majors.isEmpty()) throw new BusinessException("专业不存在: " + row.getMajorName());
        if (majors.size() > 1 && clazz != null) {
            majors.removeIf(m -> !m.getId().equals(clazz.getMajorId()));
        }
        if (majors.size() > 1) throw new BusinessException("专业名称不唯一，请填写专业编码: " + row.getMajorName());
        if (majors.isEmpty()) throw new BusinessException("专业不存在: " + row.getMajorName());
        return majors.get(0);
    }

    private record Hierarchy(EduClass clazz, EduCollege college, EduMajor major) {
    }

    private void fail(int rowNum, StuStudentImport row, String reason) {
        result.setFail(result.getFail() + 1);
        result.addError(rowNum, row.getStudentNo(), reason);
    }

    /**
     * 名称匹配用的归一化键：全角转半角、去掉全部空白、统一大写。
     *
     * 只消除排版差异，例如“软件工程技术（本科）”与“软件工程技术(本科)”视为同一个名称；
     * 不做模糊匹配，避免把不同专业误绑到一起。
     */
    private static String nameKey(String raw) {
        return NameNormalizer.key(raw);
    }

    /** 去首尾空白/零宽/BOM/全角空格，去首尾包装标点；纯标点视为空 */
    private static String clean(String raw) {
        if (raw == null) return null;
        String s = raw.replace("\uFEFF", "")
                .replace("\u00A0", " ")
                .replace("\u200B", "")
                .replace("\u3000", " ")
                .trim()
                .replaceAll("\\s+", " ");
        String wraps = ",，;；、*#'\"“”";
        while (!s.isEmpty() && wraps.indexOf(s.charAt(0)) >= 0) s = s.substring(1).trim();
        while (!s.isEmpty() && wraps.indexOf(s.charAt(s.length() - 1)) >= 0) s = s.substring(0, s.length() - 1).trim();
        if (s.isEmpty() || s.chars().allMatch(c -> wraps.indexOf(c) >= 0)) return null;
        return s;
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(field + "不能为空");
        }
        return value;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) return value;
        }
        return null;
    }

    private static Integer translateGender(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return switch (raw.trim()) {
            case "男", "1" -> 1;
            case "女", "2" -> 2;
            case "0" -> 0;
            default -> null;
        };
    }

    private static LocalDate parseDate(String raw, String field) {
        if (raw == null) return null;
        if (raw.matches("\\d{5}(\\.0+)?")) {
            double serial = Double.parseDouble(raw);
            if (serial > 0 && serial < 2958466) {
                return org.apache.poi.ss.usermodel.DateUtil.getLocalDateTime(serial).toLocalDate();
            }
        }
        String[] patterns = {"yyyy/M/d", "yyyy-M-d", "yyyy.M.d", "yyyyMMdd", "yyyy/MM/dd", "yyyy-MM-dd"};
        for (String pattern : patterns) {
            try {
                return LocalDate.parse(raw, DateTimeFormatter.ofPattern(pattern));
            } catch (DateTimeParseException ignored) {
                // 继续尝试下一种格式
            }
        }
        throw new BusinessException(field + "格式不正确: " + raw);
    }

    private static String normalizePhone(String raw, String field) {
        if (raw == null) return null;
        String digits = raw.replaceAll("\\D", "");
        if (digits.isEmpty()) return null;
        if (digits.length() != 11) {
            throw new BusinessException(field + "必须是 11 位手机号: " + raw);
        }
        return digits;
    }

    private static String normalizePostalCode(String raw) {
        if (raw == null) return null;
        String digits = raw.replaceAll("\\D", "");
        if (digits.isEmpty()) return null;
        if (digits.length() != 6) throw new BusinessException("邮政编码必须是 6 位数字: " + raw);
        return digits;
    }

    private static String normalizeIdNumber(String raw, String idType) {
        if (raw == null) return null;
        String s = raw.replaceAll("\\s", "").toUpperCase();
        if (idType != null && !idType.contains("身份证")) {
            if (s.length() > 50 || !s.matches("[A-Z0-9()-]+")) {
                throw new BusinessException("证件号码格式不正确");
            }
            return s;
        }
        // 只做格式校验（18 位身份证或 15 位旧证），不做校验位判定，避免误杀脱敏/测试数据
        if (!s.matches("\\d{17}[0-9X]") && !s.matches("\\d{15}")) {
            throw new BusinessException("证件号码格式不正确: " + raw);
        }
        return s;
    }

    private static Integer parseInteger(String raw, String field) {
        if (raw == null) return null;
        try {
            return Integer.valueOf(raw);
        } catch (NumberFormatException e) {
            throw new BusinessException(field + "必须是整数: " + raw);
        }
    }

    private static BigDecimal parseDecimal(String raw, String field) {
        if (raw == null) return null;
        try {
            return new BigDecimal(raw.replace(",", "").replace("，", ""));
        } catch (NumberFormatException e) {
            throw new BusinessException(field + "必须是数字: " + raw);
        }
    }

    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        log.info("导入完成：共 {} 行，成功 {} 行，失败 {} 行", result.getTotal(), result.getSuccess(), result.getFail());
    }
}
