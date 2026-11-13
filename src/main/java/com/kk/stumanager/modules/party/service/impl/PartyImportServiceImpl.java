package com.kk.stumanager.modules.party.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.utils.NameNormalizer;
import com.kk.stumanager.modules.party.dto.PartyImportIssue;
import com.kk.stumanager.modules.party.dto.PartyImportMode;
import com.kk.stumanager.modules.party.dto.PartyImportPreviewRow;
import com.kk.stumanager.modules.party.dto.PartyImportPreviewVO;
import com.kk.stumanager.modules.party.dto.PartyImportResultVO;
import com.kk.stumanager.modules.party.dto.PartyImportRow;
import com.kk.stumanager.modules.party.dto.PartyProfileCreate;
import com.kk.stumanager.modules.party.entity.PartyDerivedIdentity;
import com.kk.stumanager.modules.party.entity.PartyProcess;
import com.kk.stumanager.modules.party.entity.PartyProfile;
import com.kk.stumanager.modules.party.entity.PartyProfileType;
import com.kk.stumanager.modules.party.entity.PartyStage;
import com.kk.stumanager.modules.party.entity.PartyStageStatus;
import com.kk.stumanager.modules.party.mapper.PartyProcessMapper;
import com.kk.stumanager.modules.party.mapper.PartyProfileMapper;
import com.kk.stumanager.modules.party.service.PartyImportService;
import com.kk.stumanager.modules.party.service.PartyService;
import com.kk.stumanager.modules.student.entity.EduCollege;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.EduCollegeService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 党员档案批量导入实现。
 *
 * <p>解析（EasyExcel）→ 逐行校验（人员匹配 + 姓名核对 + 数据范围 + 档案判重）→
 * 预览只读 / 提交整批事务。历史阶段按“已通过”补录，保证导入后的流程时间线完整。</p>
 */
@Slf4j
@Service
public class PartyImportServiceImpl implements PartyImportService {

    private static final String SHEET_ARCHIVE = "党员档案";

    /** 单次导入上限：防止超大文件长时间占用事务与内存。 */
    private static final int MAX_ROWS = 2000;

    private static final String ACTION_CREATE = "CREATE";
    private static final String ACTION_SKIP = "SKIP";

    private static final String BACKFILL_OPINION = "批量导入补录";

    private static final DateTimeFormatter[] DATE_FORMATS = {
            DateTimeFormatter.ofPattern("yyyy-M-d"),
            DateTimeFormatter.ofPattern("yyyy/M/d"),
            DateTimeFormatter.ofPattern("yyyy.M.d"),
            DateTimeFormatter.ofPattern("yyyyMMdd"),
            DateTimeFormatter.ofPattern("yyyy年M月d日")
    };

    private final PartyService partyService;
    private final PartyProfileMapper partyProfileMapper;
    private final PartyProcessMapper partyProcessMapper;
    private final StuStudentService stuStudentService;
    private final SysUserService sysUserService;
    private final EduClassService eduClassService;
    private final EduCollegeService eduCollegeService;

    public PartyImportServiceImpl(PartyService partyService,
                                  PartyProfileMapper partyProfileMapper,
                                  PartyProcessMapper partyProcessMapper,
                                  StuStudentService stuStudentService,
                                  SysUserService sysUserService,
                                  EduClassService eduClassService,
                                  EduCollegeService eduCollegeService) {
        this.partyService = partyService;
        this.partyProfileMapper = partyProfileMapper;
        this.partyProcessMapper = partyProcessMapper;
        this.stuStudentService = stuStudentService;
        this.sysUserService = sysUserService;
        this.eduClassService = eduClassService;
        this.eduCollegeService = eduCollegeService;
    }

    @Override
    public PartyImportPreviewVO preview(InputStream inputStream, PartyImportMode mode) {
        partyService.requireCreateRole();
        return validate(read(inputStream), mode).preview;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PartyImportResultVO commit(InputStream inputStream, PartyImportMode mode) {
        partyService.requireCreateRole();
        Validation validation = validate(read(inputStream), mode);

        PartyImportResultVO result = new PartyImportResultVO();
        result.setIssues(validation.preview.getIssues());
        if (!validation.preview.isCanCommit()) {
            result.setCommitted(false);
            return result;
        }

        long start = System.currentTimeMillis();
        Long operatorId = StpUtil.getLoginIdAsLong();
        LocalDateTime now = LocalDateTime.now();
        for (RowPlan plan : validation.plans) {
            if (!ACTION_CREATE.equals(plan.action)) {
                result.setSkipped(result.getSkipped() + 1);
                continue;
            }
            PartyProfileCreate dto = new PartyProfileCreate();
            dto.setPersonType(plan.personType);
            dto.setProfileType(PartyProfileType.MEMBER.getCode());
            dto.setCurrentStage(plan.stage);
            dto.setBranchName(plan.branchName);
            dto.setJoinDate(plan.joinDate);
            dto.setRemark(plan.remark);
            if (plan.personType == 1) {
                dto.setUserId(plan.user.getId());
            } else {
                dto.setStudentId(plan.student.getId());
                backfillHistory(plan, operatorId, now);
            }
            try {
                partyService.createProfile(dto);
            } catch (BusinessException e) {
                throw new BusinessException(e.getErrorCode(),
                        "第 " + plan.rowNum + " 行（" + plan.name + "）：" + e.getMessage());
            }
            result.setCreated(result.getCreated() + 1);
        }
        result.setCommitted(true);
        result.setDurationMs(System.currentTimeMillis() - start);
        log.info("党员档案导入完成：新增 {}，跳过 {}，操作人 {}",
                result.getCreated(), result.getSkipped(), operatorId);
        return result;
    }

    /**
     * 补录当前阶段之前的阶段行：状态置“已通过已推进”，意见标注批量导入，
     * 让详情矩阵不再把历史阶段显示为“未到”；阶段 6 没有活跃行，补录 1~5 即推导为正式党员。
     */
    private void backfillHistory(RowPlan plan, Long operatorId, LocalDateTime now) {
        for (int stage = PartyStage.APPLICANT.getCode(); stage < plan.stage; stage++) {
            PartyProcess process = new PartyProcess();
            process.setStudentId(plan.student.getId());
            process.setStage(stage);
            process.setStageStatus(PartyStageStatus.ADVANCED.getCode());
            process.setEnterDate(plan.joinDate);
            process.setCompleteDate(plan.joinDate);
            process.setApproverId(operatorId);
            process.setOpinion(BACKFILL_OPINION);
            process.setCreateTime(now);
            partyProcessMapper.insert(process);
        }
    }

    // ---------------------------------------------------------------------
    // 读取与校验
    // ---------------------------------------------------------------------

    private record SourceRow(int rowNum, PartyImportRow row) {
    }

    private static final class RowPlan {
        int rowNum;
        String personTypeText;
        String userNo;
        String name;
        String unitName;
        int personType = 2;
        StuStudent student;
        SysUser user;
        Integer stage;
        String stageText;
        String identityText;
        String branchName;
        String remark;
        LocalDate joinDate;
        String action;
        String reason;
    }

    private static final class Validation {
        final PartyImportPreviewVO preview = new PartyImportPreviewVO();
        final List<RowPlan> plans = new ArrayList<>();
    }

    private List<SourceRow> read(InputStream inputStream) {
        List<SourceRow> rows = new ArrayList<>();
        AnalysisEventListener<PartyImportRow> listener = new AnalysisEventListener<>() {
            @Override
            public void invoke(PartyImportRow data, AnalysisContext context) {
                if (isBlankRow(data)) {
                    return;
                }
                if (rows.size() >= MAX_ROWS) {
                    throw new BusinessException("单次最多导入 " + MAX_ROWS + " 行，请拆分文件后重试");
                }
                rows.add(new SourceRow(context.readRowHolder().getRowIndex() + 1, data));
            }

            @Override
            public void doAfterAllAnalysed(AnalysisContext context) {
            }
        };
        try {
            EasyExcel.read(inputStream, PartyImportRow.class, listener)
                    .sheet(SHEET_ARCHIVE)
                    .doRead();
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("党员档案导入 Excel 读取失败", e);
            throw new BusinessException("Excel 读取失败，请确认使用最新模板且保留“党员档案”Sheet");
        }
        if (rows.isEmpty()) {
            throw new BusinessException("Excel 中没有可导入的数据行");
        }
        return rows;
    }

    private Validation validate(List<SourceRow> rows, PartyImportMode mode) {
        Validation validation = new Validation();
        validation.preview.setMode(mode.name());
        Map<String, Integer> seen = new HashMap<>();
        Caches caches = new Caches();
        for (SourceRow source : rows) {
            RowPlan plan = validateRow(source, mode, caches, seen, validation.preview.getIssues());
            validation.plans.add(plan);
            validation.preview.getRows().add(toPreviewRow(plan));
        }

        int errors = 0;
        int warnings = 0;
        int create = 0;
        int skip = 0;
        for (PartyImportIssue issue : validation.preview.getIssues()) {
            if ("ERROR".equals(issue.getLevel())) {
                errors++;
            } else {
                warnings++;
            }
        }
        for (RowPlan plan : validation.plans) {
            if (ACTION_CREATE.equals(plan.action)) {
                create++;
            } else if (ACTION_SKIP.equals(plan.action)) {
                skip++;
            }
        }
        validation.preview.setTotalRows(rows.size());
        validation.preview.setErrorCount(errors);
        validation.preview.setWarningCount(warnings);
        validation.preview.setCreateCount(create);
        validation.preview.setSkipCount(skip);
        validation.preview.setCanCommit(errors == 0 && !rows.isEmpty());
        return validation;
    }

    private RowPlan validateRow(SourceRow source, PartyImportMode mode, Caches caches,
                                Map<String, Integer> seen, List<PartyImportIssue> issues) {
        PartyImportRow raw = source.row();
        RowPlan plan = new RowPlan();
        plan.rowNum = source.rowNum();
        plan.userNo = clean(raw.getUserNo());
        plan.name = clean(raw.getName());
        plan.branchName = clean(raw.getBranchName());
        plan.remark = clean(raw.getRemark());
        plan.stageText = clean(raw.getStageText());

        boolean bad = false;
        Integer personType = parsePersonType(raw.getPersonTypeText());
        if (personType == null) {
            addError(plan, issues, "人员类型无法识别，请填写 学生/教师（或 2/1）");
            personType = 2;
            bad = true;
        }
        plan.personType = personType;
        plan.personTypeText = personType == 1 ? "教师" : "学生";

        if (plan.userNo == null) {
            addError(plan, issues, "学号/工号不能为空");
            bad = true;
        }
        if (plan.name == null) {
            addError(plan, issues, "姓名不能为空");
            bad = true;
        }
        if (plan.stageText == null) {
            addError(plan, issues, "当前阶段不能为空");
            bad = true;
        } else {
            Integer stage = parseStage(plan.stageText);
            if (stage == null) {
                addError(plan, issues, "当前阶段无法识别，请填写阶段名称或 1~6 阶段码");
                bad = true;
            } else if (stage < 0) {
                addError(plan, issues, "团员档案不在党员导入范围，请使用团员管理维护");
                bad = true;
            } else {
                plan.stage = stage;
                plan.stageText = PartyStage.textOf(stage);
                plan.identityText = PartyDerivedIdentity.fromStage(stage).getText();
            }
        }
        if (plan.branchName != null && plan.branchName.length() > 100) {
            addError(plan, issues, "支部名称最长 100 个字符");
            bad = true;
        }
        if (plan.remark != null && plan.remark.length() > 500) {
            addError(plan, issues, "备注最长 500 个字符");
            bad = true;
        }
        String joinDateText = clean(raw.getJoinDateText());
        if (joinDateText != null) {
            plan.joinDate = parseJoinDate(joinDateText);
            if (plan.joinDate == null) {
                addError(plan, issues, "入党日期无法识别，请使用 yyyy-MM-dd（如 2024-06-01）");
                bad = true;
            }
        }
        if (bad) {
            return plan;
        }

        if (plan.personType == 1) {
            validateTeacherRow(plan, mode, caches, seen, issues);
        } else {
            validateStudentRow(plan, mode, caches, seen, issues);
        }
        return plan;
    }

    private void validateStudentRow(RowPlan plan, PartyImportMode mode, Caches caches,
                                    Map<String, Integer> seen, List<PartyImportIssue> issues) {
        StuStudent student = caches.studentByNo(plan.userNo);
        if (student == null) {
            addError(plan, issues, "未找到学号为 " + plan.userNo + " 的学生档案，请先在学生管理中建档");
            return;
        }
        if (!nameMatches(plan.name, student.getName())) {
            addError(plan, issues, "姓名与学号不匹配（系统记录：" + student.getName() + "），请核对后再导入");
            return;
        }
        try {
            partyService.assertCreateScope(2, student.getClassId(), null);
        } catch (BusinessException e) {
            addError(plan, issues, e.getMessage());
            return;
        }
        plan.student = student;
        plan.unitName = classUnitName(student.getClassId());

        if (!markSeen(plan, student.getId(), seen, issues)) {
            return;
        }
        PartyProfile existing = caches.studentProfile(student.getId());
        applyExistingProfile(plan, existing, "该学生", mode, issues);
    }

    private void validateTeacherRow(RowPlan plan, PartyImportMode mode, Caches caches,
                                    Map<String, Integer> seen, List<PartyImportIssue> issues) {
        SysUser user = caches.teacherByNo(plan.userNo);
        if (user == null) {
            addError(plan, issues, "未找到工号为 " + plan.userNo + " 的教师账号");
            return;
        }
        if (!Integer.valueOf(1).equals(user.getUserType())) {
            addError(plan, issues, "该工号对应学生账号，请将人员类型填写为学生");
            return;
        }
        if (!nameMatches(plan.name, user.getRealName())) {
            addError(plan, issues, "姓名与工号不匹配（系统记录：" + user.getRealName() + "），请核对后再导入");
            return;
        }
        try {
            partyService.assertCreateScope(1, null, user.getId());
        } catch (BusinessException e) {
            addError(plan, issues, e.getMessage());
            return;
        }
        plan.user = user;
        plan.unitName = collegeUnitName(user.getCollegeId());

        if (!markSeen(plan, user.getId(), seen, issues)) {
            return;
        }
        PartyProfile existing = caches.teacherProfile(user.getId());
        applyExistingProfile(plan, existing, "该教师", mode, issues);
    }

    /** 已有档案：未删→按模式跳过或报错；已软删→要求先恢复/彻底删除，避免复活旧档案产生重复流程行。 */
    private void applyExistingProfile(RowPlan plan, PartyProfile existing, String subject,
                                      PartyImportMode mode, List<PartyImportIssue> issues) {
        if (existing == null) {
            plan.action = ACTION_CREATE;
            if (plan.branchName == null) {
                issues.add(PartyImportIssue.warning(plan.rowNum, plan.userNo, plan.name,
                        "未填写支部名称，档案将不记录支部"));
                plan.reason = "未填写支部名称";
            }
            return;
        }
        if (existing.getDeleted() == 1) {
            addError(plan, issues, subject + "存在已删除的入党档案，请先在回收站恢复或彻底删除后再导入");
            return;
        }
        if (mode == PartyImportMode.SKIP_EXISTING) {
            plan.action = ACTION_SKIP;
            plan.reason = subject + "已有入党档案，将跳过";
            return;
        }
        addError(plan, issues, subject + "已有入党档案；如需跳过已存在人员，请选择“跳过已存在”模式");
    }

    private boolean markSeen(RowPlan plan, Long personId, Map<String, Integer> seen,
                             List<PartyImportIssue> issues) {
        String key = plan.personType + ":" + personId;
        Integer firstRow = seen.putIfAbsent(key, plan.rowNum);
        if (firstRow != null) {
            addError(plan, issues, "文件内重复：与第 " + firstRow + " 行是同一人");
            return false;
        }
        return true;
    }

    private void addError(RowPlan plan, List<PartyImportIssue> issues, String reason) {
        issues.add(PartyImportIssue.error(plan.rowNum, plan.userNo, plan.name, reason));
        if (plan.reason == null) {
            plan.reason = reason;
        }
    }

    private PartyImportPreviewRow toPreviewRow(RowPlan plan) {
        PartyImportPreviewRow row = new PartyImportPreviewRow();
        row.setRowNum(plan.rowNum);
        row.setPersonTypeText(plan.personTypeText);
        row.setUserNo(plan.userNo);
        row.setName(plan.name);
        row.setUnitName(plan.unitName);
        row.setStage(plan.stage);
        row.setStageText(plan.stageText);
        row.setIdentityText(plan.identityText);
        row.setBranchName(plan.branchName);
        row.setAction(plan.action);
        row.setReason(plan.reason);
        return row;
    }

    // ---------------------------------------------------------------------
    // 解析助手
    // ---------------------------------------------------------------------

    private static boolean isBlankRow(PartyImportRow row) {
        return clean(row.getPersonTypeText()) == null
                && clean(row.getUserNo()) == null
                && clean(row.getName()) == null
                && clean(row.getStageText()) == null
                && clean(row.getBranchName()) == null
                && clean(row.getJoinDateText()) == null
                && clean(row.getRemark()) == null;
    }

    /** 去空白并还原被 Excel 数字格式带出的 ".0" 后缀。 */
    private static String clean(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.matches("\\d+\\.0+")) {
            value = value.substring(0, value.indexOf('.'));
        }
        return value;
    }

    /** 人员类型：留空默认学生；支持中文与数字。 */
    private static Integer parsePersonType(String raw) {
        String value = clean(raw);
        if (value == null) {
            return 2;
        }
        String text = value.replaceAll("\\s+", "");
        return switch (text) {
            case "2", "学生", "学生党员" -> 2;
            case "1", "教师", "老师", "教职工" -> 1;
            default -> null;
        };
    }

    /**
     * 当前阶段：支持阶段码、枚举全称与常见名单写法。
     * 名单里的“预备党员”指已接收为预备党员 → 阶段 5；“正式党员” → 阶段 6。
     */
    private static Integer parseStage(String raw) {
        String value = clean(raw);
        if (value == null) {
            return null;
        }
        String text = value.replaceAll("\\s+", "");
        if (text.matches("[1-6]")) {
            return Integer.parseInt(text);
        }
        for (PartyStage stage : PartyStage.values()) {
            if (stage.getText().replaceAll("\\s+", "").equals(text)) {
                return stage.getCode();
            }
        }
        return switch (text) {
            case "入党申请人", "申请人" -> 1;
            case "入党积极分子", "积极分子" -> 2;
            case "发展对象" -> 3;
            case "预备党员" -> 5;
            case "正式党员" -> 6;
            case "团员", "共青团员" -> -1;
            default -> null;
        };
    }

    /** 入党日期：支持常见分隔符与 Excel 日期序列号。 */
    private static LocalDate parseJoinDate(String raw) {
        String value = raw.trim();
        int space = value.indexOf(' ');
        if (space > 0) {
            value = value.substring(0, space);
        }
        if (value.matches("\\d{5}")) {
            return LocalDate.of(1899, 12, 30).plusDays(Long.parseLong(value));
        }
        for (DateTimeFormatter formatter : DATE_FORMATS) {
            try {
                return LocalDate.parse(value, formatter);
            } catch (DateTimeParseException ignored) {
                // 继续尝试下一种格式
            }
        }
        return null;
    }

    private static boolean nameMatches(String input, String actual) {
        return actual != null && Objects.equals(NameNormalizer.key(input), NameNormalizer.key(actual));
    }

    private String classUnitName(Long classId) {
        if (classId == null) {
            return "未分班";
        }
        try {
            EduClassVO clazz = eduClassService.findById(classId);
            return clazz == null ? null : clazz.getClassName();
        } catch (BusinessException e) {
            return null;
        }
    }

    private String collegeUnitName(Long collegeId) {
        if (collegeId == null) {
            return "未设置学院";
        }
        try {
            EduCollege college = eduCollegeService.findById(collegeId);
            return college == null ? null : college.getCollegeName();
        } catch (BusinessException e) {
            return null;
        }
    }

    /** 同一份文件里重复引用同一人员时避免反复查库（空结果也缓存）。 */
    private final class Caches {

        private final Map<String, StuStudent> students = new HashMap<>();
        private final Map<String, SysUser> teachers = new HashMap<>();
        private final Map<Long, PartyProfile> studentProfiles = new HashMap<>();
        private final Map<Long, PartyProfile> teacherProfiles = new HashMap<>();

        StuStudent studentByNo(String userNo) {
            if (!students.containsKey(userNo)) {
                students.put(userNo, stuStudentService.findByStudentNo(userNo));
            }
            return students.get(userNo);
        }

        SysUser teacherByNo(String userNo) {
            if (!teachers.containsKey(userNo)) {
                SysUser user = sysUserService.findByUserNo(userNo);
                if (user == null) {
                    user = sysUserService.findByUsername(userNo);
                }
                teachers.put(userNo, user);
            }
            return teachers.get(userNo);
        }

        PartyProfile studentProfile(Long studentId) {
            if (!studentProfiles.containsKey(studentId)) {
                studentProfiles.put(studentId,
                        partyProfileMapper.findByStudentAndTypeAny(studentId, PartyProfileType.MEMBER.getCode()));
            }
            return studentProfiles.get(studentId);
        }

        PartyProfile teacherProfile(Long userId) {
            if (!teacherProfiles.containsKey(userId)) {
                teacherProfiles.put(userId,
                        partyProfileMapper.findByUserAndTypeAny(userId, PartyProfileType.MEMBER.getCode()));
            }
            return teacherProfiles.get(userId);
        }
    }
}
