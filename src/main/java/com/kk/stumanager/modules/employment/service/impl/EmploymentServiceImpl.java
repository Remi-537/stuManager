package com.kk.stumanager.modules.employment.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.employment.dto.EmploymentConfirmCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentFillCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentImportResult;
import com.kk.stumanager.modules.employment.dto.EmploymentImportRow;
import com.kk.stumanager.modules.employment.dto.EmploymentRecordQuery;
import com.kk.stumanager.modules.employment.dto.EmploymentUpdateCreate;
import com.kk.stumanager.modules.employment.entity.EmployerNature;
import com.kk.stumanager.modules.employment.entity.EmploymentAgreementType;
import com.kk.stumanager.modules.employment.entity.EmploymentInfo;
import com.kk.stumanager.modules.employment.entity.EmploymentStage;
import com.kk.stumanager.modules.employment.entity.EmploymentStatus;
import com.kk.stumanager.modules.employment.mapper.EmploymentInfoMapper;
import com.kk.stumanager.modules.employment.service.EmploymentService;
import com.kk.stumanager.modules.employment.vo.EmploymentClassOverviewVO;
import com.kk.stumanager.modules.employment.vo.EmploymentDetailExport;
import com.kk.stumanager.modules.employment.vo.EmploymentOverviewVO;
import com.kk.stumanager.modules.employment.vo.EmploymentRecordVO;
import com.kk.stumanager.modules.employment.vo.EmploymentStatsVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 就业升学业务实现（第 40 课立项 · 第 83 课改为纸质协议台账）。
 *
 * 【核心一：两阶段协议】
 *   已就业：申请纸质协议（apply_date）→ 盖章上传（stamp_date）→ 网签完成；
 *   其余去向（升学/入伍/考公/未就业）无阶段。
 *
 * 【核心二：一人一年多条】
 *   换单位/毁约重签后旧协议标 invalid=1；统计按学生最新一条未作废记录去重。
 *
 * 【核心三：班级总览 KPI】
 *   网签完成百分比 = 网签完成数 ÷ 班级人数；个体工商户只数网签完成记录。
 */
@Slf4j
@Service
public class EmploymentServiceImpl implements EmploymentService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final List<DateTimeFormatter> DATE_PARSERS = List.of(
            DateTimeFormatter.ofPattern("yyyy-M-d"),
            DateTimeFormatter.ofPattern("yyyy/M/d"),
            DateTimeFormatter.ofPattern("yyyy.M.d"),
            DateTimeFormatter.ofPattern("yyyyMMdd"),
            DateTimeFormatter.ofPattern("yyyy年M月d日")
    );

    private final EmploymentInfoMapper employmentInfoMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysUserService sysUserService;
    private final SysMessageService sysMessageService;

    /**
     * 自注入代理：导入循环要跨对象调用 {@link #importRow} 才能让行级 @Transactional 生效。
     */
    @Lazy
    @Autowired
    private EmploymentService self;

    public EmploymentServiceImpl(EmploymentInfoMapper employmentInfoMapper,
                                 StuStudentService stuStudentService,
                                 EduClassService eduClassService,
                                 SysUserService sysUserService,
                                 SysMessageService sysMessageService) {
        this.employmentInfoMapper = employmentInfoMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
        this.sysMessageService = sysMessageService;
    }

    // ============================================================
    // 学生填报
    // ============================================================

    @Override
    @Transactional
    public Long fill(EmploymentFillCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null || Integer.valueOf(1).equals(student.getDeleted())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号没有学生档案，无法填报");
        }
        if (student.getClassId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "你尚未分班，请先联系辅导员完成分班后再填报");
        }

        EmploymentAgreementType type = EmploymentAgreementType.of(dto.getAgreementType());
        LocalDate applyDate = null;
        LocalDate stampDate = null;
        Integer stage = null;
        Integer employerNature = null;
        if (type.isEmployed()) {
            applyDate = dto.getApplyDate();
            stampDate = dto.getStampDate();
            validateDates(applyDate, stampDate);
            stage = deriveStage(applyDate, stampDate);
            if (stage == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "已就业需填写纸质协议申请日期或盖章上传日期");
            }
            employerNature = dto.getEmployerNature();
        }

        EmploymentInfo info = new EmploymentInfo();
        info.setStudentId(student.getId());
        info.setClassId(student.getClassId());
        var clazz = eduClassService.findById(student.getClassId());
        info.setCollegeId(clazz != null ? clazz.getCollegeId() : null);
        info.setGraduateYear(dto.getGraduateYear());
        info.setAgreementType(type.getCode());
        info.setCompanyName(trimToNull(dto.getCompanyName()));
        info.setPosition(trimToNull(dto.getPosition()));
        info.setSchoolName(trimToNull(dto.getSchoolName()));
        info.setMajor(trimToNull(dto.getMajor()));
        info.setSalary(dto.getSalary());
        info.setStage(stage);
        info.setEmployerNature(employerNature);
        info.setApplyDate(applyDate);
        info.setStampDate(stampDate);
        info.setTeacherName(trimToNull(dto.getTeacherName()));
        info.setInvalid(0);
        info.setStatus(EmploymentStatus.PENDING.getCode());
        info.setRemark(trimToNull(dto.getRemark()));
        info.setCreateTime(LocalDateTime.now());
        employmentInfoMapper.insert(info);
        log.info("学生[{}] 填报就业协议 year={} type={} stage={} id={}", userId, dto.getGraduateYear(),
                type.getText(), EmploymentStage.textOf(stage), info.getId());
        return info.getId();
    }

    @Override
    public PageResult<EmploymentRecordVO> myPage(EmploymentRecordQuery query) {
        query.setUserId(StpUtil.getLoginIdAsLong());
        return doPage(query);
    }

    @Override
    public PageResult<EmploymentRecordVO> page(EmploymentRecordQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "就业信息由辅导员/书记/院长查看");
        applyScope(query);
        return doPage(query);
    }

    @Override
    @Transactional
    public void confirm(Long id, EmploymentConfirmCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor"), "确认由辅导员操作");
        EmploymentInfo info = findInScope(id, userId);
        if (Integer.valueOf(1).equals(info.getInvalid())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该协议已作废，不能确认或驳回");
        }
        assertCanTransit(info, dto.getApproved());

        if (dto.getApproved()) {
            if (employmentInfoMapper.updateConfirmed(id, userId) == 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录状态已变化，请刷新后重试");
            }
            notifyStudent(info.getStudentId(), "【就业升学】填报已确认",
                    "您的 " + info.getGraduateYear() + " 年就业升学填报已确认通过。");
            log.info("用户[{}] 确认就业记录 id={}", userId, id);
        } else {
            if (dto.getRejectReason() == null || dto.getRejectReason().isBlank()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "驳回原因不能为空");
            }
            if (employmentInfoMapper.updateRejected(id, userId, dto.getRejectReason()) == 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录状态已变化，请刷新后重试");
            }
            notifyStudent(info.getStudentId(), "【就业升学】填报被驳回",
                    "您的 " + info.getGraduateYear() + " 年就业升学填报被驳回，原因：" + dto.getRejectReason());
            log.info("用户[{}] 驳回就业记录 id={}", userId, id);
        }
    }

    // ============================================================
    // 统计与总览
    // ============================================================

    @Override
    public List<EmploymentStatsVO> stats(String graduateYear) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "统计由辅导员/书记/院长查看");

        Long collegeId = null;
        List<Long> classIds = null;
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (!roles.contains("admin") && !roles.contains("dean")) {
            if (roles.contains("secretary")) {
                var me = sysUserService.findById(userId);
                collegeId = me.getCollegeId() != null ? me.getCollegeId() : -1L;
            } else if (roles.contains("counselor")) {
                classIds = eduClassService.findClassIdsOrNone(userId);
            }
        }

        Map<Integer, Long> counts = new HashMap<>();
        for (EmploymentStatsVO row : employmentInfoMapper.statsByAgreementType(normalizeYear(graduateYear), collegeId, classIds)) {
            counts.put(row.getAgreementType(), row.getCount());
        }
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        List<EmploymentStatsVO> result = new ArrayList<>();
        for (EmploymentAgreementType type : EmploymentAgreementType.values()) {
            EmploymentStatsVO vo = new EmploymentStatsVO();
            vo.setAgreementType(type.getCode());
            vo.setAgreementTypeText(type.getText());
            vo.setCount(counts.getOrDefault(type.getCode(), 0L));
            vo.setRatio(total > 0 ? (double) vo.getCount() / total : 0.0);
            result.add(vo);
        }
        return result;
    }

    @Override
    public EmploymentOverviewVO overview(EmploymentRecordQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "就业总览由辅导员/书记/院长查看");
        applyScope(query);

        String graduateYear = normalizeYear(query.getGraduateYear());
        List<EmploymentClassOverviewVO> records = employmentInfoMapper.classOverview(
                graduateYear, query.getCollegeId(), query.getClassIds(),
                query.getFilterCollegeId(), query.getFilterClassId());
        for (EmploymentClassOverviewVO row : records) {
            row.setCompleteRate(rate(row.getCompletedCount(), row.getStudentCount()));
        }

        EmploymentOverviewVO vo = new EmploymentOverviewVO();
        vo.setGraduateYear(graduateYear);
        vo.setRecords(records);
        vo.setTotal(buildTotal(records));
        return vo;
    }

    // ============================================================
    // 维护（导入后编辑 / 作废）
    // ============================================================

    @Override
    @Transactional
    public void update(Long id, EmploymentUpdateCreate dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor"), "就业信息由辅导员维护");
        EmploymentInfo info = findInScope(id, userId);
        if (Integer.valueOf(1).equals(info.getInvalid())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "已作废的协议不可编辑，请先恢复");
        }

        EmploymentAgreementType type = EmploymentAgreementType.of(dto.getAgreementType());
        if (type.isEmployed()) {
            LocalDate applyDate = dto.getApplyDate();
            LocalDate stampDate = dto.getStampDate();
            validateDates(applyDate, stampDate);
            Integer stage = dto.getStage() != null ? dto.getStage() : deriveStage(applyDate, stampDate);
            if (stage == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "已就业需填写纸质协议申请日期或盖章上传日期");
            }
            if (stage == EmploymentStage.COMPLETED.getCode() && stampDate == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "网签完成须填写盖章上传日期");
            }
            if (stage == EmploymentStage.APPLIED.getCode() && applyDate == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "已申请纸质协议须填写申请日期");
            }
            info.setStage(stage);
            info.setApplyDate(applyDate);
            info.setStampDate(stampDate);
            info.setEmployerNature(dto.getEmployerNature());
        } else {
            info.setStage(null);
            info.setApplyDate(null);
            info.setStampDate(null);
            info.setEmployerNature(null);
        }
        info.setGraduateYear(dto.getGraduateYear());
        info.setAgreementType(type.getCode());
        info.setCompanyName(trimToNull(dto.getCompanyName()));
        info.setPosition(trimToNull(dto.getPosition()));
        info.setSchoolName(trimToNull(dto.getSchoolName()));
        info.setMajor(trimToNull(dto.getMajor()));
        info.setSalary(dto.getSalary());
        info.setTeacherName(trimToNull(dto.getTeacherName()));
        info.setRemark(trimToNull(dto.getRemark()));
        // 编辑不改状态：置空以跳过 XML 里的确认信息覆盖分支
        info.setStatus(null);
        info.setConfirmBy(null);
        info.setConfirmTime(null);
        employmentInfoMapper.updateRecord(info);
        log.info("用户[{}] 编辑就业协议 id={}", userId, id);
    }

    @Override
    @Transactional
    public void setInvalid(Long id, Integer invalid) {
        if (invalid == null || (invalid != 0 && invalid != 1)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "作废标记只能取 0（恢复）或 1（作废）");
        }
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor"), "就业信息由辅导员维护");
        EmploymentInfo info = findInScope(id, userId);
        if (invalid.equals(info.getInvalid())) {
            return;
        }
        employmentInfoMapper.updateInvalid(id, invalid);
        log.info("用户[{}] {}就业协议 id={}", userId, invalid == 1 ? "作废" : "恢复", id);
    }

    // ============================================================
    // Excel 导入
    // ============================================================

    @Override
    public EmploymentImportResult importExcel(InputStream inputStream, String graduateYear) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (!roles.contains("admin") && !roles.contains("counselor")) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "就业导入由辅导员操作");
        }
        String year = requireYear(graduateYear);
        List<Long> allowedClassIds = roles.contains("admin") ? null : eduClassService.findClassIdsOrNone(userId);

        List<EmploymentSheetReader.SheetData> sheets = EmploymentSheetReader.read(inputStream);
        if (sheets.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Excel 中没有可读取的工作表");
        }

        EmploymentImportResult result = new EmploymentImportResult();
        Set<String> seenKeys = new HashSet<>();
        for (EmploymentSheetReader.SheetData sheet : sheets) {
            if (isSummarySheet(sheet.name())) continue;
            SheetLayout layout = detectLayout(sheet);
            if (layout == null) continue;
            importSheet(sheet, layout, year, allowedClassIds, seenKeys, result);
        }
        if (result.getTotal() == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "未识别到就业协议数据：请确认为「班级明细」工作表，且表头包含「学号」「姓名」");
        }
        log.info("用户[{}] 导入就业协议 year={} total={} inserted={} updated={} skipped={} fail={}",
                userId, year, result.getTotal(), result.getInserted(), result.getUpdated(),
                result.getSkipped(), result.getFail());
        return result;
    }

    @Override
    @Transactional
    public boolean importRow(EmploymentImportRow row, String graduateYear, List<Long> allowedClassIds) {
        String studentNo = normalizeStudentNo(row.getStudentNo());
        StuStudent student = stuStudentService.findByStudentNo(studentNo);
        if (student == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "学号不存在：" + studentNo);
        }
        if (row.getStudentName() != null && !row.getStudentName().equals(student.getName())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "姓名与学号不匹配（档案姓名为 " + student.getName() + "）");
        }
        if (student.getClassId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "学生尚未分班，无法导入");
        }
        if (allowedClassIds != null && !allowedClassIds.contains(student.getClassId())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "无权导入非本班学生");
        }

        EmploymentAgreementType type = EmploymentAgreementType.ofText(row.getAgreementTypeText());
        if (type == null) {
            if (row.getAgreementTypeText() != null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "未知去向类型：" + row.getAgreementTypeText());
            }
            type = EmploymentAgreementType.EMPLOYED;
        }
        EmployerNature nature = null;
        String natureText = row.getEmployerNatureText();
        // 兼容从系统导出文件回灌：「—」是空值展示占位符
        if (natureText != null && !"—".equals(natureText) && !"-".equals(natureText)) {
            nature = EmployerNature.ofText(natureText);
            if (nature == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "未知单位性质：" + natureText);
            }
        }

        LocalDate applyDate = null;
        LocalDate stampDate = null;
        Integer stage = null;
        if (type.isEmployed()) {
            applyDate = parseDate(row.getApplyDateText(), "申请日期");
            stampDate = parseDate(row.getStampDateText(), "盖章上传日期");
            validateDates(applyDate, stampDate);
            stage = deriveStage(applyDate, stampDate);
        } else {
            nature = null;
        }

        String companyName = trimToNull(row.getCompanyName());
        String teacherName = trimToNull(row.getTeacherName());
        String remark = trimToNull(row.getRemark());
        Long userId = StpUtil.getLoginIdAsLong();

        EmploymentInfo exist = employmentInfoMapper.findDuplicate(
                student.getId(), graduateYear, type.getCode(), companyName, applyDate);
        if (exist != null) {
            exist.setStage(stage);
            exist.setApplyDate(applyDate);
            exist.setStampDate(stampDate);
            if (nature != null) exist.setEmployerNature(nature.getCode());
            if (companyName != null) exist.setCompanyName(companyName);
            if (teacherName != null) exist.setTeacherName(teacherName);
            if (remark != null) exist.setRemark(remark);
            exist.setInvalid(0);
            exist.setStatus(EmploymentStatus.CONFIRMED.getCode());
            exist.setConfirmBy(userId);
            exist.setConfirmTime(LocalDateTime.now());
            employmentInfoMapper.updateRecord(exist);
            return false;
        }

        EmploymentInfo info = new EmploymentInfo();
        info.setStudentId(student.getId());
        info.setClassId(student.getClassId());
        var clazz = eduClassService.findById(student.getClassId());
        info.setCollegeId(clazz != null ? clazz.getCollegeId() : null);
        info.setGraduateYear(graduateYear);
        info.setAgreementType(type.getCode());
        info.setCompanyName(companyName);
        info.setStage(stage);
        info.setEmployerNature(nature != null ? nature.getCode() : null);
        info.setApplyDate(applyDate);
        info.setStampDate(stampDate);
        info.setTeacherName(teacherName);
        info.setRemark(remark);
        info.setInvalid(0);
        // 教师导入即视为已确认（统计/总览立即可见），学生自主填报才走待确认
        info.setStatus(EmploymentStatus.CONFIRMED.getCode());
        info.setConfirmBy(userId);
        info.setConfirmTime(LocalDateTime.now());
        info.setCreateTime(LocalDateTime.now());
        employmentInfoMapper.insert(info);
        return true;
    }

    @Override
    public List<EmploymentDetailExport> buildDetailExports(EmploymentRecordQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "就业导出由辅导员/书记/院长操作");
        applyScope(query);
        if (query.getInvalid() == null) {
            query.setInvalid(0);
        }

        Map<String, Integer> seqByClass = new HashMap<>();
        List<EmploymentDetailExport> rows = new ArrayList<>();
        for (EmploymentRecordVO record : employmentInfoMapper.findForExport(query)) {
            String className = record.getClassName() != null ? record.getClassName() : "未分班";
            int seq = seqByClass.merge(className, 1, Integer::sum);
            EmploymentDetailExport row = new EmploymentDetailExport();
            row.setSeq(seq);
            row.setClassName(className);
            row.setStudentNo(record.getStudentNo());
            row.setStudentName(record.getStudentName());
            row.setCompanyName(record.getCompanyName() != null ? record.getCompanyName() : record.getSchoolName());
            // 空值写空单元格：导出文件要能直接回灌，「—」是展示占位符，导入不认识
            row.setEmployerNatureText(record.getEmployerNature() == null
                    ? null : EmployerNature.textOf(record.getEmployerNature()));
            row.setAgreementTypeText(EmploymentAgreementType.textOf(record.getAgreementType()));
            row.setApplyDate(formatDate(record.getApplyDate()));
            row.setStampDate(formatDate(record.getStampDate()));
            row.setRemark(record.getRemark());
            row.setTeacherName(record.getTeacherName());
            rows.add(row);
        }
        return rows;
    }

    // ============================================================
    // 导入解析助手
    // ============================================================

    private record SheetLayout(int headerRowIndex, Map<String, Integer> columns) {
    }

    private static final String FIELD_STUDENT_NO = "studentNo";
    private static final String FIELD_STUDENT_NAME = "studentName";
    private static final String FIELD_COMPANY = "companyName";
    private static final String FIELD_NATURE = "employerNature";
    private static final String FIELD_TYPE = "agreementType";
    private static final String FIELD_APPLY_DATE = "applyDate";
    private static final String FIELD_STAMP_DATE = "stampDate";
    private static final String FIELD_TEACHER = "teacherName";
    private static final String FIELD_REMARK = "remark";

    private void importSheet(EmploymentSheetReader.SheetData sheet, SheetLayout layout, String graduateYear,
                             List<Long> allowedClassIds, Set<String> seenKeys, EmploymentImportResult result) {
        for (int i = layout.headerRowIndex() + 1; i < sheet.rows().size(); i++) {
            String studentNo = normalizeStudentNo(cell(sheet, i, layout, FIELD_STUDENT_NO));
            if (studentNo == null) {
                continue;   // 模板空行（只预填了班级/序号）
            }
            if ("学号".equals(studentNo) || "例".equals(studentNo)) {
                continue;   // 重复表头/示例行
            }
            int rowNum = i + 1;
            result.setTotal(result.getTotal() + 1);

            EmploymentImportRow row = new EmploymentImportRow();
            row.setSheetName(sheet.name());
            row.setRowNum(rowNum);
            row.setStudentNo(studentNo);
            row.setStudentName(trimToNull(cell(sheet, i, layout, FIELD_STUDENT_NAME)));
            row.setCompanyName(trimToNull(cell(sheet, i, layout, FIELD_COMPANY)));
            row.setEmployerNatureText(trimToNull(cell(sheet, i, layout, FIELD_NATURE)));
            row.setAgreementTypeText(trimToNull(cell(sheet, i, layout, FIELD_TYPE)));
            row.setApplyDateText(trimToNull(cell(sheet, i, layout, FIELD_APPLY_DATE)));
            row.setStampDateText(trimToNull(cell(sheet, i, layout, FIELD_STAMP_DATE)));
            row.setTeacherName(trimToNull(cell(sheet, i, layout, FIELD_TEACHER)));
            row.setRemark(trimToNull(cell(sheet, i, layout, FIELD_REMARK)));

            boolean empty = row.getCompanyName() == null && row.getEmployerNatureText() == null
                    && row.getAgreementTypeText() == null && row.getApplyDateText() == null
                    && row.getStampDateText() == null && row.getTeacherName() == null && row.getRemark() == null;
            if (empty) {
                result.setSkipped(result.getSkipped() + 1);
                continue;
            }

            String key = studentNo + "|" + nullToEmpty(row.getAgreementTypeText()) + "|"
                    + nullToEmpty(row.getCompanyName()) + "|" + nullToEmpty(row.getApplyDateText());
            if (!seenKeys.add(key)) {
                result.setSkipped(result.getSkipped() + 1);
                continue;
            }

            try {
                boolean inserted = self.importRow(row, graduateYear, allowedClassIds);
                if (inserted) {
                    result.setInserted(result.getInserted() + 1);
                } else {
                    result.setUpdated(result.getUpdated() + 1);
                }
            } catch (BusinessException e) {
                result.setFail(result.getFail() + 1);
                result.addError(sheet.name(), rowNum, studentNo, row.getStudentName(), e.getMessage());
            }
        }
    }

    /** 按字段取值：表头缺少该列时返回 null（真实模板没有「单位性质」「去向类型」列） */
    private String cell(EmploymentSheetReader.SheetData sheet, int rowIndex, SheetLayout layout, String field) {
        Integer column = layout.columns().get(field);
        return column == null ? null : sheet.cell(rowIndex, column);
    }

    /** 在前 15 行内找表头行：需同时含「学号」「姓名」两列 */
    private SheetLayout detectLayout(EmploymentSheetReader.SheetData sheet) {
        int scan = Math.min(sheet.rows().size(), 15);
        for (int i = 0; i < scan; i++) {
            Map<Integer, String> cells = sheet.rows().get(i);
            Map<String, Integer> columns = new LinkedHashMap<>();
            for (Map.Entry<Integer, String> cell : cells.entrySet()) {
                String field = headerField(cell.getValue());
                if (field != null) {
                    columns.putIfAbsent(field, cell.getKey());
                }
            }
            if (columns.containsKey(FIELD_STUDENT_NO) && columns.containsKey(FIELD_STUDENT_NAME)) {
                return new SheetLayout(i, columns);
            }
        }
        return null;
    }

    private String headerField(String raw) {
        if (raw == null) return null;
        String h = raw.replaceAll("\\s+", "").replace("*", "");
        if (h.isEmpty()) return null;
        if ("学号".equals(h) || h.endsWith("学号")) return FIELD_STUDENT_NO;
        if ("姓名".equals(h)) return FIELD_STUDENT_NAME;
        if ("工作单位".equals(h) || "单位名称".equals(h) || "就业单位".equals(h)) return FIELD_COMPANY;
        if (h.contains("单位性质")) return FIELD_NATURE;
        if (h.contains("去向")) return FIELD_TYPE;
        if (h.contains("申请") && h.contains("日期")) return FIELD_APPLY_DATE;
        if ((h.contains("盖章") || h.contains("上传")) && h.contains("日期")) return FIELD_STAMP_DATE;
        if (h.contains("指导老师") || "教师".equals(h)) return FIELD_TEACHER;
        if ("备注".equals(h)) return FIELD_REMARK;
        return null;
    }

    private boolean isSummarySheet(String name) {
        return name != null && (name.contains("总览") || name.contains("汇总"));
    }

    // ============================================================
    // 私有助手
    // ============================================================

    private PageResult<EmploymentRecordVO> doPage(EmploymentRecordQuery query) {
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100) {
            query.setPageSize(100);
        }
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());
        query.setGraduateYear(normalizeYear(query.getGraduateYear()));

        long total = employmentInfoMapper.findCountByQuery(query);
        List<EmploymentRecordVO> records = employmentInfoMapper.findByQuery(query).stream()
                .map(vo -> {
                    vo.setAgreementTypeText(EmploymentAgreementType.textOf(vo.getAgreementType()));
                    vo.setStageText(EmploymentStage.textOf(vo.getStage()));
                    vo.setEmployerNatureText(EmployerNature.textOf(vo.getEmployerNature()));
                    vo.setStatusText(statusText(vo.getStatus()));
                    return vo;
                }).toList();
        return new PageResult<>(total, records);
    }

    private EmploymentInfo findInScope(Long id, Long userId) {
        EmploymentInfo info = employmentInfoMapper.findById(id);
        if (info == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "就业记录不存在: id=" + id);
        }
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return info;
        if (roles.contains("dean") || roles.contains("secretary")) {
            var me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && me.getCollegeId().equals(info.getCollegeId())) return info;
            throw new BusinessException(ErrorCode.NOT_FOUND, "就业记录不存在: id=" + info.getId());
        }
        if (roles.contains("counselor")) {
            if (info.getClassId() != null
                    && eduClassService.findClassIdsOrNone(userId).contains(info.getClassId())) return info;
            throw new BusinessException(ErrorCode.NOT_FOUND, "就业记录不存在: id=" + info.getId());
        }
        throw new BusinessException(ErrorCode.NOT_FOUND, "就业记录不存在: id=" + info.getId());
    }

    private void assertCanTransit(EmploymentInfo info, boolean approved) {
        EmploymentStatus current = EmploymentStatus.of(info.getStatus());
        EmploymentStatus target = approved ? EmploymentStatus.CONFIRMED : EmploymentStatus.REJECTED;
        if (!current.canTransitTo(target)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "当前状态（" + current.getText() + "）不允许此操作");
        }
    }

    private void applyScope(EmploymentRecordQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("dean") || roles.contains("secretary")) {
            var me = sysUserService.findById(userId);
            query.setCollegeId(me.getCollegeId() != null ? me.getCollegeId() : -1L);
            return;
        }
        if (roles.contains("counselor")) {
            query.setClassIds(eduClassService.findClassIdsOrNone(userId));
            return;
        }
        query.setCollegeId(-1L);
        query.setClassIds(List.of(-1L));
    }

    private EmploymentClassOverviewVO buildTotal(List<EmploymentClassOverviewVO> records) {
        EmploymentClassOverviewVO total = new EmploymentClassOverviewVO();
        total.setClassName("总数");
        total.setCounselorName("");
        long students = 0;
        long applied = 0;
        long completed = 0;
        long individual = 0;
        for (EmploymentClassOverviewVO row : records) {
            students += row.getStudentCount();
            applied += row.getAppliedCount();
            completed += row.getCompletedCount();
            individual += row.getIndividualCount();
        }
        total.setStudentCount(students);
        total.setAppliedCount(applied);
        total.setCompletedCount(completed);
        total.setIndividualCount(individual);
        total.setCompleteRate(rate(completed, students));
        return total;
    }

    /** 网签完成百分比：0~1，保留四位小数（展示时转百分比两位小数） */
    private double rate(long completed, long students) {
        if (students <= 0) return 0.0;
        return Math.round(completed * 10000.0 / students) / 10000.0;
    }

    private Integer deriveStage(LocalDate applyDate, LocalDate stampDate) {
        if (stampDate != null) return EmploymentStage.COMPLETED.getCode();
        if (applyDate != null) return EmploymentStage.APPLIED.getCode();
        return null;
    }

    private void validateDates(LocalDate applyDate, LocalDate stampDate) {
        if (applyDate != null && stampDate != null && stampDate.isBefore(applyDate)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "盖章上传日期不能早于纸质协议申请日期");
        }
    }

    /** 宽松日期解析：2024-09-01 / 2024/9/1 / 2024.9.1 / 20240901 / 2024年9月1日 / Excel 序列数 45536 */
    private LocalDate parseDate(String raw, String fieldName) {
        String value = trimToNull(raw);
        if (value == null) return null;
        int space = value.indexOf(' ');
        if (space > 0) value = value.substring(0, space);
        int tIndex = value.indexOf('T');
        if (tIndex > 0) value = value.substring(0, tIndex);
        value = value.replaceAll("(\\.0+)$", "");

        if (value.matches("\\d{5}")) {
            long days = Long.parseLong(value);
            if (days >= 20000 && days <= 80000) {
                return LocalDate.of(1899, 12, 30).plusDays(days);
            }
        }
        for (DateTimeFormatter formatter : DATE_PARSERS) {
            try {
                return LocalDate.parse(value, formatter);
            } catch (DateTimeParseException ignored) {
                // 尝试下一种格式
            }
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST,
                fieldName + "格式不正确（示例：2024-09-01）：" + raw);
    }

    private String formatDate(LocalDate date) {
        return date == null ? null : DATE_FMT.format(date);
    }

    /** 学号清洗：去首尾空白与 Excel 文本前导单引号、去 ".0" 尾巴 */
    private String normalizeStudentNo(String raw) {
        String value = trimToNull(raw);
        if (value == null) return null;
        if (value.startsWith("'")) value = value.substring(1).trim();
        value = value.replaceAll("(\\.0+)$", "");
        return value.isEmpty() ? null : value;
    }

    private String requireYear(String graduateYear) {
        String year = trimToNull(graduateYear);
        if (year == null || !year.matches("\\d{4}")) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "毕业年份格式应为 yyyy");
        }
        return year;
    }

    private String normalizeYear(String graduateYear) {
        return trimToNull(graduateYear);
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    /** 站内通知学生（经档案反查登录账号；user_id 为空则跳过不阻断业务） */
    private void notifyStudent(Long studentId, String title, String content) {
        StuStudent student = stuStudentService.findByIdAny(studentId);
        if (student != null && student.getUserId() != null) {
            sysMessageService.sendMessage(student.getUserId(), truncate(title, 100), truncate(content, 500));
        }
    }

    private String truncate(String text, int maxLen) {
        if (text == null) return null;
        return text.length() > maxLen ? text.substring(0, maxLen) : text;
    }

    private String statusText(Integer code) {
        return EmploymentStatus.textOf(code);
    }

    private void requireAnyRole(Long userId, List<String> allowed, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin") || roles.contains("dean")) return;
        for (String roleCode : allowed) {
            if (roles.contains(roleCode)) return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, message);
    }
}
