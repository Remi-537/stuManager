package com.kk.stumanager.modules.enlist.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.enlist.dto.EnlistApplyCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistAttachmentInput;
import com.kk.stumanager.modules.enlist.dto.EnlistEditDTO;
import com.kk.stumanager.modules.enlist.dto.EnlistFamilyImport;
import com.kk.stumanager.modules.enlist.dto.EnlistImportResult;
import com.kk.stumanager.modules.enlist.dto.EnlistPoliticalQuery;
import com.kk.stumanager.modules.enlist.dto.EnlistRecordQuery;
import com.kk.stumanager.modules.enlist.dto.EnlistRejectCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistRosterImport;
import com.kk.stumanager.modules.enlist.dto.EnlistTuitionImport;
import com.kk.stumanager.modules.enlist.entity.EnlistAttachment;
import com.kk.stumanager.modules.enlist.entity.EnlistBranch;
import com.kk.stumanager.modules.enlist.entity.EnlistPoliticalReview;
import com.kk.stumanager.modules.enlist.entity.EnlistRecord;
import com.kk.stumanager.modules.enlist.entity.EnlistSource;
import com.kk.stumanager.modules.enlist.entity.EnlistStatus;
import com.kk.stumanager.modules.enlist.mapper.EnlistAttachmentMapper;
import com.kk.stumanager.modules.enlist.mapper.EnlistPoliticalReviewMapper;
import com.kk.stumanager.modules.enlist.mapper.EnlistRecordMapper;
import com.kk.stumanager.modules.enlist.service.EnlistService;
import com.kk.stumanager.modules.enlist.vo.EnlistAttachmentVO;
import com.kk.stumanager.modules.enlist.vo.EnlistCompensationExport;
import com.kk.stumanager.modules.enlist.vo.EnlistFamilyExport;
import com.kk.stumanager.modules.enlist.vo.EnlistGrantExport;
import com.kk.stumanager.modules.enlist.vo.EnlistPoliticalExport;
import com.kk.stumanager.modules.enlist.vo.EnlistPoliticalVO;
import com.kk.stumanager.modules.enlist.vo.EnlistRecordVO;
import com.kk.stumanager.modules.enlist.vo.EnlistRosterExport;
import com.kk.stumanager.modules.enlist.vo.EnlistTuitionExport;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.EduCollegeService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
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
import java.util.stream.Collectors;

/**
 * 征兵入伍业务实现（第 38 课 · 学生申请型模块；第 75 课扩展花名册与学费资助）。
 *
 * 【核心一：学生申请 → 教师审核的完整闭环】
 *   登记（本人，一人一年一条）→ 初审（辅导员本班）→ 终审（书记/院长本院）→ 已入伍；
 *   驳回旁路在 0/1 两级均可（写明原因并站内通知学生），驳回为终态（重新报名 = 新记录）。
 *
 * 【核心二：审批人身份与数据范围分离】
 *   角色闸管"能不能审"（confirm=辅导员、audit=书记），范围复核管"能不能审这一条"
 *   （辅导员只能审本班学生的记录）——与请假模块的三重校验同构。
 *
 * 【核心三：状态流转全 CAS】
 *   每一步 UPDATE 带"期望状态"前置条件，影响行数 0 = 并发下已被别人处理（第 36 课口径）。
 *
 * 【第 75 课：花名册 / 学费资助】
 *   教师可按花名册（学号匹配）或学费资助汇总（身份证号匹配）批量导入，
 *   导入行逐行事务；学生本人可查看自己的资助信息并上传入伍通知书等材料。
 */
@Slf4j
@Service
public class EnlistServiceImpl implements EnlistService {

    private static final int MAX_ATTACHMENTS = 10;
    private static final int MAX_FILE_URL_LENGTH = 500;
    private static final int MAX_FILE_NAME_LENGTH = 200;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    /** 导出用紧凑格式：与真实工作文件一致（20240901） */
    private static final DateTimeFormatter COMPACT_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final List<DateTimeFormatter> DATE_PARSERS = List.of(
            DateTimeFormatter.ofPattern("yyyy-M-d"),
            DateTimeFormatter.ofPattern("yyyy/M/d"),
            DateTimeFormatter.ofPattern("yyyy.M.d"),
            DateTimeFormatter.ofPattern("yyyyMMdd"),
            DateTimeFormatter.ofPattern("yyyy年M月d日")
    );

    private final EnlistRecordMapper enlistRecordMapper;
    private final EnlistAttachmentMapper enlistAttachmentMapper;
    private final EnlistPoliticalReviewMapper enlistPoliticalReviewMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final EduCollegeService eduCollegeService;
    private final SysUserService sysUserService;
    private final SysMessageService sysMessageService;

    /**
     * 自注入的【代理对象】（第 10 课）：导入监听器要跨对象调用单行方法才能让 @Transactional 生效，
     * this 是原始对象、会绕过代理。@Lazy 打破构造阶段的自引用循环。
     */
    @Lazy
    @Autowired
    private EnlistService self;

    public EnlistServiceImpl(EnlistRecordMapper enlistRecordMapper,
                             EnlistAttachmentMapper enlistAttachmentMapper,
                             EnlistPoliticalReviewMapper enlistPoliticalReviewMapper,
                             StuStudentService stuStudentService,
                             EduClassService eduClassService,
                             EduCollegeService eduCollegeService,
                             SysUserService sysUserService,
                             SysMessageService sysMessageService) {
        this.enlistRecordMapper = enlistRecordMapper;
        this.enlistAttachmentMapper = enlistAttachmentMapper;
        this.enlistPoliticalReviewMapper = enlistPoliticalReviewMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.eduCollegeService = eduCollegeService;
        this.sysUserService = sysUserService;
        this.sysMessageService = sysMessageService;
    }

    // ============================================================
    // 方法 1：apply —— 学生登记（本人；一人一年一条）
    // ============================================================
    @Override
    @Transactional
    public Long apply(EnlistApplyCreate dto) {

        // ── ① 登记人必须是学生：登录账号 → 学生档案（学生身份与角色正交，档案是硬前提）──
        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null || student.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号没有学生档案，无法登记应征");
        }

        // ── ② 一人一年一条在途查重（驳回后可重新登记 = 新记录）────────
        EnlistRecord exist = enlistRecordMapper.findActiveByStudentAndYear(student.getId(), dto.getApplyYear());
        if (exist != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    dto.getApplyYear() + " 年已有应征登记记录（当前状态："
                            + statusText(exist.getStatus()) + "），不可重复登记");
        }

        // ── ③ 组装落库（classId/collegeId 从学生档案冗余同源）─────────
        EnlistRecord record = new EnlistRecord();
        record.setStudentId(student.getId());
        // 第 41 课：不拦未分班学生会写出 class_id=NULL 的行，被列表的 class_id IN / college_id= 条件永久挡在教师视野外（孤儿记录）——入口即拒
        if (student.getClassId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "你尚未分班，请先联系辅导员完成分班后再应征");
        }
        record.setClassId(student.getClassId());
        var clazz = eduClassService.findById(student.getClassId());
        record.setCollegeId(clazz != null ? clazz.getCollegeId() : null);
        record.setApplyYear(dto.getApplyYear());
        record.setBranch(dto.getBranch());
        record.setSource(EnlistSource.LOCAL.getCode());
        record.setContactPhone(dto.getContactPhone() != null && !dto.getContactPhone().isBlank()
                ? dto.getContactPhone().trim()
                : student.getPhone());
        record.setRemark(dto.getRemark());
        record.setCreateTime(LocalDateTime.now());
        enlistRecordMapper.insert(record);
        log.info("学生[{}] 登记应征 year={} branch={} id={}", userId, dto.getApplyYear(),
                branchText(dto.getBranch()), record.getId());
        return record.getId();
    }

    // ============================================================
    // 方法 2：myPage —— 我的应征（本人）
    // ============================================================
    @Override
    public PageResult<EnlistRecordVO> myPage(EnlistRecordQuery query) {
        // 本人视角：只按登录账号过滤（SQL 里经 stu_student.user_id 关联），不走管理范围
        query.setUserId(StpUtil.getLoginIdAsLong());
        return doPage(query);
    }

    // ============================================================
    // 方法 3：page —— 管理列表（辅导员本班、书记/院长本院）
    // ============================================================
    @Override
    public PageResult<EnlistRecordVO> page(EnlistRecordQuery query) {

        // ── ① 角色闸：管理列表仅教师角色可见 ───────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "应征管理由辅导员/书记/院长查看");

        // ── ② 数据范围 ────────────────────────────────────────────
        applyScope(query);
        return doPage(query);
    }

    // ============================================================
    // 方法 4：detail —— 详情（学生仅本人；教师按数据范围）
    // ============================================================
    @Override
    public EnlistRecordVO detail(Long id) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (isTeacherScopeRole(roles)) {
            findInScope(id, userId);
        } else {
            EnlistRecord record = enlistRecordMapper.findById(id);
            if (record == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + id);
            }
            StuStudent student = stuStudentService.findByUserId(userId);
            if (student == null || !student.getId().equals(record.getStudentId())) {
                // 非本人与"不存在"同口径 404（防探测）
                throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + id);
            }
        }

        EnlistRecordVO vo = enlistRecordMapper.findVoById(id);
        if (vo == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + id);
        }
        fillTexts(vo);
        vo.setAttachments(enlistAttachmentMapper.findByEnlistId(id));
        return vo;
    }

    // ============================================================
    // 方法 5：update —— 教师维护花名册 / 学费资助字段
    // ============================================================
    @Override
    @Transactional
    public void update(Long id, EnlistEditDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "征兵信息维护由辅导员/书记/院长操作");
        EnlistRecord record = findInScope(id, userId);

        validateSource(dto.getSource());
        if (dto.getBranch() == null || dto.getBranch() < 1 || dto.getBranch() > 6) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "军种只能是 1~6");
        }

        EnlistRecord update = new EnlistRecord();
        BeanUtils.copyProperties(dto, update);
        update.setId(record.getId());
        update.setEnlistTime(dto.getEnlistTime() == null ? null : dto.getEnlistTime().atStartOfDay());
        normalizeText(update);

        if (enlistRecordMapper.updateRecordInfo(update) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "应征记录不存在或已删除");
        }
        log.info("用户[{}] 维护应征记录 id={}", userId, id);
    }

    // ============================================================
    // 方法 6：addAttachment —— 追加材料附件
    // ============================================================
    @Override
    @Transactional
    public EnlistAttachmentVO addAttachment(Long id, EnlistAttachmentInput input) {
        findAccessibleRecord(id);
        int count = enlistAttachmentMapper.countByEnlistId(id);
        if (count >= MAX_ATTACHMENTS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "最多上传 " + MAX_ATTACHMENTS + " 个附件");
        }

        String url = input == null || input.getUrl() == null ? "" : input.getUrl().trim();
        if (!isAllowedFileUrl(url)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "附件地址不合法，请重新上传");
        }

        EnlistAttachment attachment = new EnlistAttachment();
        attachment.setEnlistId(id);
        attachment.setFileName(attachmentName(input.getName(), url));
        attachment.setFileUrl(url);
        attachment.setFileSize(input.getSize() == null || input.getSize() < 0 ? 0L : input.getSize());
        attachment.setSortNo(count);
        attachment.setCreateTime(LocalDateTime.now());
        enlistAttachmentMapper.insert(attachment);

        EnlistAttachmentVO vo = new EnlistAttachmentVO();
        vo.setId(attachment.getId());
        vo.setName(attachment.getFileName());
        vo.setUrl(attachment.getFileUrl());
        vo.setSize(attachment.getFileSize());
        return vo;
    }

    // ============================================================
    // 方法 7：deleteAttachment —— 删除材料附件
    // ============================================================
    @Override
    @Transactional
    public void deleteAttachment(Long id, Long attachmentId) {
        findAccessibleRecord(id);
        if (enlistAttachmentMapper.findByIdAndEnlistId(attachmentId, id) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "附件不存在: id=" + attachmentId);
        }
        enlistAttachmentMapper.deleteByIdAndEnlistId(attachmentId, id);
    }

    // ============================================================
    // 方法 8：importRoster —— 花名册导入（按学号匹配；多 Sheet 自动识别）
    // ============================================================
    @Override
    public EnlistImportResult importRoster(InputStream inputStream, Integer source, String applyYear) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "征兵导入由辅导员/书记/院长操作");
        validateSource(source);
        validateApplyYear(applyYear);

        List<EnlistSheetReader.SheetData> sheets = readSheets(inputStream);
        EnlistImportResult result = new EnlistImportResult();
        boolean recognized = false;
        for (EnlistSheetReader.SheetData sheet : sheets) {
            ParsedLayout layout = detectLayout(sheet);
            if (layout == null) continue;
            switch (layout.type()) {
                case ROSTER -> {
                    recognized = true;
                    importRosterSheet(sheet, layout, source, applyYear, result);
                }
                case POLITICAL -> {
                    recognized = true;
                    importPoliticalSheet(sheet, layout, applyYear, result);
                }
                case FAMILY -> {
                    recognized = true;
                    importFamilySheet(sheet, layout, applyYear, result);
                }
                default -> {
                    // 学费类布局交给 importTuition，本入口忽略
                }
            }
        }
        if (!recognized) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "未识别到花名册/政审统计/信息采集表表头，请确认上传的是征兵工作资料文件");
        }
        return result;
    }

    // ============================================================
    // 方法 9：importTuition —— 学费资助汇总导入（按身份证号匹配；多 Sheet 自动识别减免/补偿/助学金布局）
    // ============================================================
    @Override
    public EnlistImportResult importTuition(InputStream inputStream, Integer source, String applyYear) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "征兵导入由辅导员/书记/院长操作");
        validateSource(source);
        validateApplyYear(applyYear);

        List<EnlistSheetReader.SheetData> sheets = readSheets(inputStream);
        EnlistImportResult result = new EnlistImportResult();
        boolean recognized = false;
        for (EnlistSheetReader.SheetData sheet : sheets) {
            ParsedLayout layout = detectLayout(sheet);
            if (layout == null) continue;
            switch (layout.type()) {
                case TUITION, COMPENSATION, GRANT -> {
                    recognized = true;
                    importTuitionSheet(sheet, layout, source, applyYear, result);
                }
                default -> {
                    // 花名册/政审/家长布局交给 importRoster，本入口忽略
                }
            }
        }
        if (!recognized) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "未识别到学费资助/学费补偿/助学金表头，请确认上传的是退役复学汇总表文件");
        }
        return result;
    }

    // ============================================================
    // 方法 10：importRosterRow —— 花名册单行落库（每行一个事务）
    // ============================================================
    @Override
    @Transactional
    public void importRosterRow(EnlistRosterImport row, Integer source, String applyYear) {
        validateSource(source);
        validateApplyYear(applyYear);

        Long userId = StpUtil.getLoginIdAsLong();
        String studentNo = trimToNull(row.getStudentNo());
        if (studentNo == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "学号不能为空");
        }
        StuStudent student = stuStudentService.findByStudentNo(studentNo);
        if (student == null || student.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "学号不存在: " + studentNo);
        }
        String rowName = trimToNull(row.getName());
        if (rowName != null && !rowName.equals(student.getName())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "姓名与学生档案不一致（" + student.getName() + "）");
        }

        EduClassVO clazz = requireStudentClass(student);
        assertStudentInScope(userId, clazz);

        EnlistRecord existing = enlistRecordMapper.findLatestByStudentAndYear(student.getId(), applyYear);

        EnlistRecord record = new EnlistRecord();
        fillCommon(record, student, clazz, applyYear, source, existing);
        record.setBranch(parseBranch(row.getBranchText()));
        record.setBatch(trimToNull(row.getBatch()));
        record.setNativePlace(trimToNull(row.getNativePlace()));
        record.setContactPhone(trimToNull(row.getPhone()));
        record.setMotherPhone(trimToNull(row.getMotherPhone()));
        record.setFatherPhone(trimToNull(row.getFatherPhone()));
        record.setHomeAddress(trimToNull(row.getHomeAddress()));
        record.setEnrollDate(parseDate(row.getEnrollDate(), "入学时间"));
        record.setExpectedGraduateDate(parseDate(row.getExpectedGraduateDate(), "拟毕业时间"));
        record.setEducationLevel(trimToNull(row.getEducationLevel()));
        record.setSuspended(parseYesNo(row.getSuspended(), "是否休学"));
        record.setEnlistPlace(trimToNull(row.getEnlistPlace()));
        record.setNoticeNo(trimToNull(row.getNoticeNo()));
        record.setMaterialStatus(trimToNull(row.getMaterialStatus()));

        upsertImported(existing, record, "roster");
    }

    // ============================================================
    // 方法 11：importTuitionRow —— 学费资助单行落库（每行一个事务）
    // ============================================================
    @Override
    @Transactional
    public void importTuitionRow(EnlistTuitionImport row, Integer source, String applyYear) {
        validateSource(source);
        validateApplyYear(applyYear);

        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = resolveImportStudent(row.getIdCard(), row.getName(), null);

        EduClassVO clazz = requireStudentClass(student);
        assertStudentInScope(userId, clazz);

        EnlistRecord existing = enlistRecordMapper.findLatestByStudentAndYear(student.getId(), applyYear);

        EnlistRecord record = new EnlistRecord();
        fillCommon(record, student, clazz, applyYear, source, existing);
        record.setSchoolingYears(trimToNull(row.getSchoolingYears()));
        record.setEnrollDate(parseDate(row.getEnrollDate(), "入学时间"));
        LocalDate enlistDate = parseDate(row.getEnlistTime(), "入伍时间");
        record.setEnlistTime(enlistDate != null ? enlistDate.atStartOfDay() : null);
        record.setRetireTime(parseDate(row.getRetireTime(), "退役时间"));
        record.setResumeTime(parseDate(row.getResumeTime(), "复学时间"));
        record.setGraduateTime(parseDate(row.getGraduateTime(), "毕业时间"));
        record.setResumeYears(trimToNull(row.getResumeYears()));
        record.setResumeEducationLevel(trimToNull(row.getResumeEducationLevel()));
        record.setRetireTuitionDue(parseAmount(row.getRetireTuitionDue(), "退役复学应缴学费"));
        record.setTuitionAidAmount(parseAmount(row.getTuitionAidAmount(), "学费资助金额"));
        record.setTuitionReduceDetail(trimToNull(row.getTuitionReduceDetail()));
        record.setCardHolder(trimToNull(row.getCardHolder()));
        record.setBankCardNo(trimToNull(row.getBankCardNo()));
        record.setBankBranch(trimToNull(row.getBankBranch()));

        upsertImported(existing, record, "tuition");
    }

    // ============================================================
    // 方法 11.1：importCompensationRow —— 学费补偿单行落库（第 81 课）
    // ============================================================
    @Override
    @Transactional
    public void importCompensationRow(EnlistTuitionImport row, Integer source, String applyYear) {
        validateSource(source);
        validateApplyYear(applyYear);

        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = resolveImportStudent(row.getIdCard(), row.getName(), null);
        EduClassVO clazz = requireStudentClass(student);
        assertStudentInScope(userId, clazz);

        EnlistRecord existing = enlistRecordMapper.findLatestByStudentAndYear(student.getId(), applyYear);

        EnlistRecord record = new EnlistRecord();
        fillCommon(record, student, clazz, applyYear, source, existing);
        record.setSchoolingYears(trimToNull(row.getSchoolingYears()));
        record.setEnrollDate(parseDate(row.getEnrollDate(), "入学时间"));
        LocalDate enlistDate = parseDate(row.getEnlistTime(), "入伍时间");
        record.setEnlistTime(enlistDate != null ? enlistDate.atStartOfDay() : null);
        record.setGraduateTime(parseDate(row.getGraduateTime(), "毕业时间"));
        record.setRetireTuitionDue(parseAmount(row.getRetireTuitionDue(), "应缴学费"));
        record.setCompensationAmount(parseAmount(row.getCompensationAmount(), "学费补偿金额"));
        record.setCompensationDetail(trimToNull(row.getCompensationDetail()));
        record.setRelationship(trimToNull(row.getRelationship()));
        record.setCardHolder(trimToNull(row.getCardHolder()));
        record.setCardHolderPhone(trimToNull(row.getCardHolderPhone()));
        record.setContactPersonPhone(trimToNull(row.getContactPersonPhone()));
        record.setBankCardNo(trimToNull(row.getBankCardNo()));
        record.setBankBranch(trimToNull(row.getBankBranch()));
        record.setRemark(trimToNull(row.getRemark()));
        // 新建插入路径也要置补偿标记（更新路径在 SQL 里硬编码为 1）
        record.setTuitionCompensated(1);

        upsertImported(existing, record, "compensation");
    }

    // ============================================================
    // 方法 11.2：importGrantRow —— 助学金单行落库（第 81 课）
    // ============================================================
    @Override
    @Transactional
    public void importGrantRow(EnlistTuitionImport row, Integer source, String applyYear) {
        validateSource(source);
        validateApplyYear(applyYear);

        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = resolveImportStudent(row.getIdCard(), row.getName(), row.getClassName());
        EduClassVO clazz = requireStudentClass(student);
        assertStudentInScope(userId, clazz);

        EnlistRecord existing = enlistRecordMapper.findLatestByStudentAndYear(student.getId(), applyYear);

        EnlistRecord record = new EnlistRecord();
        fillCommon(record, student, clazz, applyYear, source, existing);
        record.setEnrollDate(parseDate(row.getEnrollDate(), "入伍前入学时间"));
        LocalDate enlistDate = parseDate(row.getEnlistTime(), "入伍时间");
        record.setEnlistTime(enlistDate != null ? enlistDate.atStartOfDay() : null);
        record.setRetireTime(parseDate(row.getRetireTime(), "退伍时间"));
        record.setResumeTime(parseDate(row.getResumeTime(), "复学时间"));
        record.setStudyDuration(trimToNull(row.getStudyDuration()));
        record.setRetireIdentity(trimToNull(row.getRetireIdentity()));
        record.setEntranceExam(trimToNull(row.getEntranceExam()));
        record.setRetireCertNo(trimToNull(row.getRetireCertNo()));
        record.setContactPhone(trimToNull(row.getContactPhone()));
        record.setGrantLevel(trimToNull(row.getGrantLevel()));
        record.setGrantYear(trimToNull(row.getGrantYear()));
        record.setGrantTerm(trimToNull(row.getGrantTerm()));
        record.setGrantAmount(parseAmount(row.getGrantAmount(), "助学金金额"));
        record.setBankCardNo(trimToNull(row.getBankCardNo()));
        record.setBankBranch(trimToNull(row.getBankBranch()));
        // 新建插入路径也要置发放标记（更新路径在 SQL 里硬编码为 1）
        record.setGrantPaid(1);

        upsertImported(existing, record, "grant");
    }

    // ============================================================
    // 方法 11.3：importFamilyRow —— 信息采集表单行落库（第 81 课，只覆盖家长/优待金字段）
    // ============================================================
    @Override
    @Transactional
    public void importFamilyRow(EnlistFamilyImport row, String applyYear) {
        validateApplyYear(applyYear);

        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = resolveImportStudent(row.getIdCard(), row.getName(), null);
        EduClassVO clazz = requireStudentClass(student);
        assertStudentInScope(userId, clazz);

        EnlistRecord existing = enlistRecordMapper.findLatestByStudentAndYear(student.getId(), applyYear);

        EnlistRecord record = new EnlistRecord();
        fillCommon(record, student, clazz, applyYear, EnlistSource.LOCAL.getCode(), existing);
        record.setFatherName(trimToNull(row.getFatherName()));
        record.setFatherIdCard(trimToNull(row.getFatherIdCard()));
        record.setFatherPhone(trimToNull(row.getFatherPhone()));
        record.setMotherName(trimToNull(row.getMotherName()));
        record.setMotherIdCard(trimToNull(row.getMotherIdCard()));
        record.setMotherPhone(trimToNull(row.getMotherPhone()));
        record.setPreferentialTitle(trimToNull(row.getPreferentialTitle()));
        record.setPreferentialName(trimToNull(row.getPreferentialName()));

        upsertImported(existing, record, "family");
    }

    // ============================================================
    // 方法 11.4：importPoliticalRow —— 政审统计单行落库（第 81 课）
    // ============================================================
    @Override
    @Transactional
    public void importPoliticalRow(EnlistPoliticalReview review, String applyYear) {
        validateApplyYear(applyYear);
        review.setApplyYear(applyYear);
        normalizePolitical(review);
        enlistPoliticalReviewMapper.insert(review);
    }

    // ============================================================
    // 第 81 课：多 Sheet 布局识别与逐行调度
    //
    // 真实下发文件（征兵工作资料 / 退役复学汇总表）带大标题行且每个文件的
    // Sheet 布局不同，因此不再用固定 headRowNumber + 注解模型，而是：
    //   ① 全表读成原始行（EnlistSheetReader）；
    //   ② 按「序号」定位表头行，按表头关键词识别布局（见 classify）；
    //   ③ 按表头名（别名表）取列值组装行模型，逐行调 self.importXxxRow（行级事务）。
    // ============================================================

    /** 导入 Sheet 布局类型 */
    private enum ImportLayout {
        /** 征兵花名册（按学号匹配） */
        ROSTER,
        /** 退役复学学费减免汇总（按身份证号匹配） */
        TUITION,
        /** 应征入伍学费补偿汇总（第 81 课） */
        COMPENSATION,
        /** 退役学生助学金汇总（第 81 课） */
        GRANT,
        /** 政审统计（寄件记录，无学生主键，第 81 课） */
        POLITICAL,
        /** 信息采集表（家长信息，第 81 课） */
        FAMILY
    }

    /**
     * 表头识别结果：表头行下标 + 列号 → 字段键。
     * 字段键是各布局别名表的 key，与行模型属性名一致。
     */
    private record ParsedLayout(ImportLayout type, int headerRowIndex, Map<Integer, String> colFields) {
    }

    /** 花名册布局：表头名 → 字段键（与导出模板表头一致） */
    private static final Map<String, List<String>> ROSTER_FIELDS = Map.ofEntries(
            Map.entry("seq", List.of("序号")),
            Map.entry("batch", List.of("批次")),
            Map.entry("collegeName", List.of("所在学院")),
            Map.entry("className", List.of("班级（全称）")),
            Map.entry("studentNo", List.of("学号")),
            Map.entry("name", List.of("姓名")),
            Map.entry("genderText", List.of("性别")),
            Map.entry("idCard", List.of("身份证号")),
            Map.entry("nativePlace", List.of("籍贯（县级市）")),
            Map.entry("phone", List.of("本人电话")),
            Map.entry("motherPhone", List.of("母亲号码")),
            Map.entry("fatherPhone", List.of("父亲电话")),
            Map.entry("homeAddress", List.of("家庭详细地址")),
            Map.entry("enrollDate", List.of("入学时间")),
            Map.entry("expectedGraduateDate", List.of("拟毕业时间")),
            Map.entry("educationLevel", List.of("学历层次")),
            Map.entry("suspended", List.of("是否休学")),
            Map.entry("enlistPlace", List.of("应征地（县级市）")),
            Map.entry("branchText", List.of("兵种")),
            Map.entry("noticeNo", List.of("通知书编号")),
            Map.entry("materialStatus", List.of("材料收缴"))
    );

    /**
     * 学费类布局（减免/补偿/助学金共用一张超集别名表）：
     * 同一字段的真实表头变体都收进别名（如 应缴学费/退役复学应缴学费）。
     */
    private static final Map<String, List<String>> TUITION_FIELDS = Map.ofEntries(
            Map.entry("seq", List.of("序号")),
            Map.entry("name", List.of("姓名")),
            Map.entry("genderText", List.of("性别")),
            Map.entry("idCard", List.of("身份证号码（最后一位为字母X必须大写）", "公民身份证号")),
            Map.entry("schoolingYears", List.of("学制（填写2、3、4等）")),
            Map.entry("collegeName", List.of("学院")),
            Map.entry("majorName", List.of("专业（全称）")),
            Map.entry("className", List.of("班级（全称）")),
            Map.entry("enrollDate", List.of("入学时间", "入伍前入学时间")),
            Map.entry("enlistTime", List.of("入伍时间")),
            Map.entry("retireTime", List.of("退役时间", "退伍时间")),
            Map.entry("resumeTime", List.of("复学时间")),
            Map.entry("graduateTime", List.of("毕业时间")),
            Map.entry("resumeYears", List.of("复学就读年限")),
            Map.entry("resumeEducationLevel", List.of("复学就读学历层次（填写专科（高职）、专升本、本科中的一种）")),
            Map.entry("retireTuitionDue", List.of("退役复学应缴学费", "应缴学费")),
            Map.entry("tuitionAidAmount", List.of("学费资助金额", "退役复学学费资助金额")),
            Map.entry("tuitionReduceDetail", List.of("减免明细")),
            Map.entry("compensationAmount", List.of("学费补偿金额")),
            Map.entry("compensationDetail", List.of("补偿明细")),
            Map.entry("relationship", List.of("与学生关系")),
            Map.entry("cardHolder", List.of("持卡人姓名")),
            Map.entry("cardHolderPhone", List.of("持卡人手机号")),
            Map.entry("contactPersonPhone", List.of("联系人手机号")),
            Map.entry("bankCardNo", List.of("银行卡号（建议工商银行卡，一类卡）", "银行卡号（建议工商银行卡）")),
            Map.entry("bankBranch", List.of("开户行（填写到支行）")),
            Map.entry("studyDuration", List.of("在校就读时间（填写1个月、2个月、3个月等）")),
            Map.entry("retireIdentity", List.of("退役身份（填写士兵、士官、军官中的一种）")),
            Map.entry("entranceExam", List.of("参加何种考试考入本校（填写高考、对口升学、单招中的一种）")),
            Map.entry("retireCertNo", List.of("退役证书编号")),
            Map.entry("contactPhone", List.of("手机号码")),
            Map.entry("grantLevel", List.of("退役士兵助学金档次", "助学金档次")),
            Map.entry("grantYear", List.of("学年")),
            Map.entry("grantTerm", List.of("学期")),
            Map.entry("grantAmount", List.of("助学金金额（1850元/每学期）", "助学金金额")),
            Map.entry("remark", List.of("备注"))
    );

    /** 政审统计布局：表头名 → 字段键 */
    private static final Map<String, List<String>> POLITICAL_FIELDS = Map.ofEntries(
            Map.entry("seq", List.of("序号")),
            Map.entry("batch", List.of("批次")),
            Map.entry("collegeName", List.of("学院")),
            Map.entry("className", List.of("班级（专业全称）")),
            Map.entry("classTeacher", List.of("班主任")),
            Map.entry("reviewStudents", List.of("政审学生")),
            Map.entry("educationStatus", List.of("学历情况")),
            Map.entry("schoolingYears", List.of("学制")),
            Map.entry("trackingNo", List.of("邮政运单号")),
            Map.entry("receiver", List.of("收件人")),
            Map.entry("receiverAddress", List.of("收件地址")),
            Map.entry("sender", List.of("寄件人")),
            Map.entry("remark", List.of("备注"))
    );

    /** 读取全部 Sheet（解析失败统一 400，不让堆栈直达前端） */
    private List<EnlistSheetReader.SheetData> readSheets(InputStream inputStream) {
        try {
            return EnlistSheetReader.read(inputStream);
        } catch (Exception e) {
            log.error("征兵导入 Excel 读取失败", e);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Excel 读取失败，请检查文件格式");
        }
    }

    /** 表头归一化：去掉所有空白（真实表头常含换行/空格） */
    private static String norm(String raw) {
        return raw == null ? "" : raw.replaceAll("[\\s　]+", "");
    }

    /** 识别一个 Sheet：按「序号」定位表头行，再按关键词判定布局；识别不出返回 null（跳过该 Sheet） */
    private ParsedLayout detectLayout(EnlistSheetReader.SheetData sheet) {
        for (int i = 0; i < sheet.rows().size(); i++) {
            Map<Integer, String> cells = sheet.rows().get(i);
            if (cells == null || cells.isEmpty()) continue;
            boolean hasSeq = cells.values().stream().anyMatch(v -> "序号".equals(norm(v)));
            if (!hasSeq) continue;

            String joined = cells.values().stream().map(EnlistServiceImpl::norm).collect(Collectors.joining("|"));
            ImportLayout type;
            if (joined.contains("邮政运单号")) {
                type = ImportLayout.POLITICAL;
            } else if (joined.contains("父亲信息")) {
                type = ImportLayout.FAMILY;
            } else if (joined.contains("助学金金额") || joined.contains("助学金档次")) {
                type = ImportLayout.GRANT;
            } else if (joined.contains("学费补偿金额")) {
                type = ImportLayout.COMPENSATION;
            } else if (joined.contains("学费资助金额")) {
                type = ImportLayout.TUITION;
            } else if (joined.contains("通知书编号") && joined.contains("学号")) {
                type = ImportLayout.ROSTER;
            } else {
                return null;
            }
            return new ParsedLayout(type, i, buildColFields(cells, type));
        }
        return null;
    }

    /** 按别名表把表头行映射成 列号 → 字段键；映射不上的列忽略（容忍真实文件多出的列） */
    private Map<Integer, String> buildColFields(Map<Integer, String> headerCells, ImportLayout type) {
        if (type == ImportLayout.FAMILY) {
            // 信息采集表两级表头：父亲信息列起固定 8 列为 父(姓名/身份证/电话)+母(姓名/身份证/电话)+优待金(称谓/姓名)
            Map<Integer, String> colFields = new HashMap<>();
            int fatherCol = -1;
            for (Map.Entry<Integer, String> e : headerCells.entrySet()) {
                String h = norm(e.getValue());
                // EasyExcel 读取时会把合并单元格的值填充到整个合并区（父亲信息出现 3 次），只认第一列
                if ("父亲信息".equals(h) && fatherCol < 0) fatherCol = e.getKey();
                else if ("姓名".equals(h) && e.getKey() <= 3) colFields.put(e.getKey(), "name");
                else if ("公民身份证号".equals(h)) colFields.put(e.getKey(), "idCard");
            }
            if (fatherCol < 0) return colFields;
            colFields.put(fatherCol, "fatherName");
            colFields.put(fatherCol + 1, "fatherIdCard");
            colFields.put(fatherCol + 2, "fatherPhone");
            colFields.put(fatherCol + 3, "motherName");
            colFields.put(fatherCol + 4, "motherIdCard");
            colFields.put(fatherCol + 5, "motherPhone");
            colFields.put(fatherCol + 6, "preferentialTitle");
            colFields.put(fatherCol + 7, "preferentialName");
            return colFields;
        }
        Map<String, List<String>> aliases = switch (type) {
            case ROSTER -> ROSTER_FIELDS;
            case TUITION, COMPENSATION, GRANT -> TUITION_FIELDS;
            case POLITICAL -> POLITICAL_FIELDS;
            case FAMILY -> Map.of();
        };
        Map<Integer, String> colFields = new HashMap<>();
        for (Map.Entry<Integer, String> e : headerCells.entrySet()) {
            String key = matchField(norm(e.getValue()), aliases);
            if (key != null) colFields.put(e.getKey(), key);
        }
        return colFields;
    }

    /** 表头 → 字段键：先全表头精确匹配，匹配不上再做前缀匹配（容忍表头尾部括号说明的细微差异） */
    private static String matchField(String header, Map<String, List<String>> aliases) {
        if (header.isEmpty()) return null;
        for (List<String> candidates : aliases.values()) {
            for (String alias : candidates) {
                if (alias.equals(header)) return keyOf(aliases, candidates);
            }
        }
        for (List<String> candidates : aliases.values()) {
            for (String alias : candidates) {
                int shorter = Math.min(alias.length(), header.length());
                if (shorter >= 3 && (header.startsWith(alias) || alias.startsWith(header))) {
                    return keyOf(aliases, candidates);
                }
            }
        }
        return null;
    }

    private static String keyOf(Map<String, List<String>> aliases, List<String> candidates) {
        return aliases.entrySet().stream()
                .filter(e -> e.getValue() == candidates)
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);
    }

    /** 表头行之下逐行取字段值（空单元格缺省，去掉首尾空白） */
    private Map<String, String> rowFields(EnlistSheetReader.SheetData sheet, int rowIndex,
                                          Map<Integer, String> colFields) {
        Map<Integer, String> cells = sheet.rows().get(rowIndex);
        Map<String, String> out = new HashMap<>();
        if (cells == null) return out;
        colFields.forEach((col, key) -> {
            String value = cells.get(col);
            if (value != null && !value.isBlank()) out.put(key, value.trim());
        });
        return out;
    }

    private void importRosterSheet(EnlistSheetReader.SheetData sheet, ParsedLayout layout,
                                   Integer source, String applyYear, EnlistImportResult result) {
        Set<String> seenStudentNos = new HashSet<>();
        for (int i = layout.headerRowIndex() + 1; i < sheet.rows().size(); i++) {
            Map<String, String> fields = rowFields(sheet, i, layout.colFields());
            int rowNum = i + 1;
            if (fields.isEmpty() || "例".equals(fields.get("seq"))) continue;
            result.setTotal(result.getTotal() + 1);

            String studentNo = fields.get("studentNo");
            if (studentNo == null) {
                fail(result, sheet.name(), rowNum, null, null, "学号不能为空");
                continue;
            }
            if (!seenStudentNos.add(studentNo)) {
                fail(result, sheet.name(), rowNum, studentNo, null, "文件内学号重复: " + studentNo);
                continue;
            }
            try {
                self.importRosterRow(toRosterRow(fields), source, applyYear);
                result.setSuccess(result.getSuccess() + 1);
            } catch (BusinessException e) {
                fail(result, sheet.name(), rowNum, studentNo, null, e.getMessage());
            }
        }
    }

    private void importTuitionSheet(EnlistSheetReader.SheetData sheet, ParsedLayout layout,
                                    Integer source, String applyYear, EnlistImportResult result) {
        Set<String> seenKeys = new HashSet<>();
        for (int i = layout.headerRowIndex() + 1; i < sheet.rows().size(); i++) {
            Map<String, String> fields = rowFields(sheet, i, layout.colFields());
            int rowNum = i + 1;
            if (fields.isEmpty() || "例".equals(fields.get("seq"))) continue;
            result.setTotal(result.getTotal() + 1);

            String idCard = normalizeIdCard(fields.get("idCard"));
            String name = trimToNull(fields.get("name"));
            // 去重键：身份证优先，无身份证按姓名；两者都没有则不去重，直接报"身份缺失"
            String dedupKey = idCard != null ? idCard : (name != null ? "N:" + name : null);
            if (dedupKey == null) {
                fail(result, sheet.name(), rowNum, null, null, "身份证号/姓名不能为空");
                continue;
            }
            if (!seenKeys.add(dedupKey)) {
                fail(result, sheet.name(), rowNum, null, idCard, "文件内身份证号重复: " + dedupKey);
                continue;
            }
            EnlistTuitionImport row = toTuitionRow(fields);
            try {
                switch (layout.type()) {
                    case TUITION -> self.importTuitionRow(row, source, applyYear);
                    case COMPENSATION -> self.importCompensationRow(row, source, applyYear);
                    case GRANT -> self.importGrantRow(row, source, applyYear);
                    default -> {
                    }
                }
                result.setSuccess(result.getSuccess() + 1);
            } catch (BusinessException e) {
                fail(result, sheet.name(), rowNum, null, idCard, e.getMessage());
            }
        }
    }

    private void importPoliticalSheet(EnlistSheetReader.SheetData sheet, ParsedLayout layout,
                                      String applyYear, EnlistImportResult result) {
        for (int i = layout.headerRowIndex() + 1; i < sheet.rows().size(); i++) {
            Map<String, String> fields = rowFields(sheet, i, layout.colFields());
            int rowNum = i + 1;
            if (fields.isEmpty() || "例".equals(fields.get("seq"))) continue;
            result.setTotal(result.getTotal() + 1);
            try {
                self.importPoliticalRow(toPoliticalRow(fields), applyYear);
                result.setSuccess(result.getSuccess() + 1);
            } catch (BusinessException e) {
                fail(result, sheet.name(), rowNum, null, null, e.getMessage());
            }
        }
    }

    private void importFamilySheet(EnlistSheetReader.SheetData sheet, ParsedLayout layout,
                                   String applyYear, EnlistImportResult result) {
        for (int i = layout.headerRowIndex() + 1; i < sheet.rows().size(); i++) {
            Map<String, String> fields = rowFields(sheet, i, layout.colFields());
            int rowNum = i + 1;
            if (fields.isEmpty() || "例".equals(fields.get("name"))) continue;
            // 双层表头：第二层子表头行（姓名/公民身份证号/联系电话…）携带占位文本而非学生数据，跳过不算错误
            boolean subHeader = "身份证".equals(fields.get("fatherIdCard"))
                    || "身份证".equals(fields.get("motherIdCard"));
            if (subHeader) continue;
            result.setTotal(result.getTotal() + 1);
            EnlistFamilyImport row = new EnlistFamilyImport();
            row.setName(fields.get("name"));
            row.setIdCard(fields.get("idCard"));
            row.setFatherName(fields.get("fatherName"));
            row.setFatherIdCard(fields.get("fatherIdCard"));
            row.setFatherPhone(fields.get("fatherPhone"));
            row.setMotherName(fields.get("motherName"));
            row.setMotherIdCard(fields.get("motherIdCard"));
            row.setMotherPhone(fields.get("motherPhone"));
            row.setPreferentialTitle(fields.get("preferentialTitle"));
            row.setPreferentialName(fields.get("preferentialName"));
            try {
                self.importFamilyRow(row, applyYear);
                result.setSuccess(result.getSuccess() + 1);
            } catch (BusinessException e) {
                fail(result, sheet.name(), rowNum, null, normalizeIdCard(row.getIdCard()), e.getMessage());
            }
        }
    }

    private void fail(EnlistImportResult result, String sheetName, int rowNum,
                      String studentNo, String idCard, String reason) {
        result.setFail(result.getFail() + 1);
        result.addError(sheetName, rowNum, studentNo, idCard, reason);
    }

    private EnlistRosterImport toRosterRow(Map<String, String> f) {
        EnlistRosterImport row = new EnlistRosterImport();
        row.setSeq(f.get("seq"));
        row.setBatch(f.get("batch"));
        row.setCollegeName(f.get("collegeName"));
        row.setClassName(f.get("className"));
        row.setStudentNo(f.get("studentNo"));
        row.setName(f.get("name"));
        row.setGenderText(f.get("genderText"));
        row.setIdCard(f.get("idCard"));
        row.setNativePlace(f.get("nativePlace"));
        row.setPhone(f.get("phone"));
        row.setMotherPhone(f.get("motherPhone"));
        row.setFatherPhone(f.get("fatherPhone"));
        row.setHomeAddress(f.get("homeAddress"));
        row.setEnrollDate(f.get("enrollDate"));
        row.setExpectedGraduateDate(f.get("expectedGraduateDate"));
        row.setEducationLevel(f.get("educationLevel"));
        row.setSuspended(f.get("suspended"));
        row.setEnlistPlace(f.get("enlistPlace"));
        row.setBranchText(f.get("branchText"));
        row.setNoticeNo(f.get("noticeNo"));
        row.setMaterialStatus(f.get("materialStatus"));
        return row;
    }

    private EnlistTuitionImport toTuitionRow(Map<String, String> f) {
        EnlistTuitionImport row = new EnlistTuitionImport();
        row.setSeq(f.get("seq"));
        row.setName(f.get("name"));
        row.setGenderText(f.get("genderText"));
        row.setIdCard(f.get("idCard"));
        row.setSchoolingYears(f.get("schoolingYears"));
        row.setCollegeName(f.get("collegeName"));
        row.setMajorName(f.get("majorName"));
        row.setClassName(f.get("className"));
        row.setEnrollDate(f.get("enrollDate"));
        row.setEnlistTime(f.get("enlistTime"));
        row.setRetireTime(f.get("retireTime"));
        row.setResumeTime(f.get("resumeTime"));
        row.setGraduateTime(f.get("graduateTime"));
        row.setResumeYears(f.get("resumeYears"));
        row.setResumeEducationLevel(f.get("resumeEducationLevel"));
        row.setRetireTuitionDue(f.get("retireTuitionDue"));
        row.setTuitionAidAmount(f.get("tuitionAidAmount"));
        row.setTuitionReduceDetail(f.get("tuitionReduceDetail"));
        row.setCardHolder(f.get("cardHolder"));
        row.setBankCardNo(f.get("bankCardNo"));
        row.setBankBranch(f.get("bankBranch"));
        row.setContactPhone(f.get("contactPhone"));
        row.setCompensationAmount(f.get("compensationAmount"));
        row.setCompensationDetail(f.get("compensationDetail"));
        row.setRelationship(f.get("relationship"));
        row.setCardHolderPhone(f.get("cardHolderPhone"));
        row.setContactPersonPhone(f.get("contactPersonPhone"));
        row.setStudyDuration(f.get("studyDuration"));
        row.setRetireIdentity(f.get("retireIdentity"));
        row.setEntranceExam(f.get("entranceExam"));
        row.setRetireCertNo(f.get("retireCertNo"));
        row.setGrantLevel(f.get("grantLevel"));
        row.setGrantYear(f.get("grantYear"));
        row.setGrantTerm(f.get("grantTerm"));
        row.setGrantAmount(f.get("grantAmount"));
        row.setRemark(f.get("remark"));
        return row;
    }

    private EnlistPoliticalReview toPoliticalRow(Map<String, String> f) {
        EnlistPoliticalReview review = new EnlistPoliticalReview();
        review.setBatch(f.get("batch"));
        review.setCollegeName(f.get("collegeName"));
        review.setClassName(f.get("className"));
        review.setClassTeacher(f.get("classTeacher"));
        review.setReviewStudents(f.get("reviewStudents"));
        review.setEducationStatus(f.get("educationStatus"));
        review.setSchoolingYears(f.get("schoolingYears"));
        review.setTrackingNo(f.get("trackingNo"));
        review.setReceiver(f.get("receiver"));
        review.setReceiverAddress(f.get("receiverAddress"));
        review.setSender(f.get("sender"));
        review.setRemark(f.get("remark"));
        return review;
    }

    /** 政审行文本统一 trim（空串归 null） */
    private void normalizePolitical(EnlistPoliticalReview review) {
        review.setBatch(trimToNull(review.getBatch()));
        review.setCollegeName(trimToNull(review.getCollegeName()));
        review.setClassName(trimToNull(review.getClassName()));
        review.setClassTeacher(trimToNull(review.getClassTeacher()));
        review.setReviewStudents(trimToNull(review.getReviewStudents()));
        review.setEducationStatus(trimToNull(review.getEducationStatus()));
        review.setSchoolingYears(trimToNull(review.getSchoolingYears()));
        review.setTrackingNo(trimToNull(review.getTrackingNo()));
        review.setReceiver(trimToNull(review.getReceiver()));
        review.setReceiverAddress(trimToNull(review.getReceiverAddress()));
        review.setSender(trimToNull(review.getSender()));
        review.setRemark(trimToNull(review.getRemark()));
    }

    // ============================================================
    // 方法 12：buildRosterExportRows —— 花名册导出
    // ============================================================
    @Override
    public List<EnlistRosterExport> buildRosterExportRows(EnlistRecordQuery query) {
        List<EnlistRecordVO> records = listForExport(query);
        List<EnlistRosterExport> rows = new ArrayList<>(records.size());
        int seq = 1;
        for (EnlistRecordVO vo : records) {
            EnlistRosterExport row = new EnlistRosterExport();
            row.setSeq(seq++);
            row.setBatch(vo.getBatch());
            row.setCollegeName(vo.getCollegeName());
            row.setClassName(vo.getClassName());
            row.setStudentNo(vo.getStudentNo());
            row.setName(vo.getStudentName());
            row.setGenderText(vo.getGenderText());
            row.setIdCard(upper(vo.getIdCard()));
            row.setNativePlace(firstNonBlank(vo.getNativePlace(), vo.getStudentNativePlace()));
            row.setPhone(firstNonBlank(vo.getContactPhone(), vo.getStudentPhone()));
            row.setMotherPhone(vo.getMotherPhone());
            row.setFatherPhone(vo.getFatherPhone());
            row.setHomeAddress(firstNonBlank(vo.getHomeAddress(), vo.getStudentHouseholdAddress()));
            row.setEnrollDate(formatDate(firstNonNull(vo.getEnrollDate(), vo.getStudentEnrollmentDate())));
            row.setExpectedGraduateDate(formatDate(vo.getExpectedGraduateDate()));
            row.setEducationLevel(firstNonBlank(vo.getEducationLevel(), vo.getStudentEducationLevel()));
            row.setSuspendedText(vo.getSuspendedText());
            row.setEnlistPlace(vo.getEnlistPlace());
            row.setBranchText(vo.getBranchText());
            row.setNoticeNo(vo.getNoticeNo());
            row.setMaterialStatus(vo.getMaterialStatus());
            rows.add(row);
        }
        return rows;
    }

    // ============================================================
    // 方法 13：学费类导出（第 81 课起一个文件三 Sheet：减免/补偿/助学金，按数据归属自动归类）
    //   归类口径看字段不看状态：有资助金额或减免明细 → 减免表；有补偿金额或补偿标记 → 补偿表；
    //   有助学金金额/档次或发放标记 → 助学金表。一条记录可同时进多表，与真实汇总表一人一行的口径一致。
    //   日期与真实文件同格式（yyyyMMdd）。
    // ============================================================

    @Override
    public List<EnlistTuitionExport> buildTuitionExportRows(EnlistRecordQuery query) {
        List<EnlistRecordVO> records = listForExport(query);
        List<EnlistTuitionExport> rows = new ArrayList<>();
        int seq = 1;
        for (EnlistRecordVO vo : records) {
            if (vo.getTuitionAidAmount() == null && trimToNull(vo.getTuitionReduceDetail()) == null) continue;
            EnlistTuitionExport row = new EnlistTuitionExport();
            row.setSeq(seq++);
            row.setName(vo.getStudentName());
            row.setGenderText(vo.getGenderText());
            row.setIdCard(upper(vo.getIdCard()));
            row.setSchoolingYears(firstNonBlank(vo.getSchoolingYears(), vo.getStudentStudyLength()));
            row.setCollegeName(vo.getCollegeName());
            row.setMajorName(vo.getMajorName());
            row.setClassName(vo.getClassName());
            row.setEnrollDate(formatCompact(firstNonNull(vo.getEnrollDate(), vo.getStudentEnrollmentDate())));
            row.setEnlistTime(vo.getEnlistTime() == null ? null : formatCompact(vo.getEnlistTime().toLocalDate()));
            row.setRetireTime(formatCompact(vo.getRetireTime()));
            row.setResumeTime(formatCompact(vo.getResumeTime()));
            row.setGraduateTime(formatCompact(vo.getGraduateTime()));
            row.setResumeYears(vo.getResumeYears());
            row.setResumeEducationLevel(vo.getResumeEducationLevel());
            row.setRetireTuitionDue(vo.getRetireTuitionDue());
            row.setTuitionAidAmount(vo.getTuitionAidAmount());
            row.setTuitionReduceDetail(vo.getTuitionReduceDetail());
            row.setCardHolder(vo.getCardHolder());
            row.setBankCardNo(vo.getBankCardNo());
            row.setBankBranch(vo.getBankBranch());
            rows.add(row);
        }
        return rows;
    }

    @Override
    public List<EnlistCompensationExport> buildCompensationExportRows(EnlistRecordQuery query) {
        List<EnlistRecordVO> records = listForExport(query);
        List<EnlistCompensationExport> rows = new ArrayList<>();
        int seq = 1;
        for (EnlistRecordVO vo : records) {
            if (vo.getCompensationAmount() == null && !Integer.valueOf(1).equals(vo.getTuitionCompensated())) {
                continue;
            }
            EnlistCompensationExport row = new EnlistCompensationExport();
            row.setSeq(seq++);
            row.setName(vo.getStudentName());
            row.setGenderText(vo.getGenderText());
            row.setIdCard(upper(vo.getIdCard()));
            row.setSchoolingYears(firstNonBlank(vo.getSchoolingYears(), vo.getStudentStudyLength()));
            row.setCollegeName(vo.getCollegeName());
            row.setMajorName(vo.getMajorName());
            row.setClassName(vo.getClassName());
            row.setEnrollDate(formatCompact(firstNonNull(vo.getEnrollDate(), vo.getStudentEnrollmentDate())));
            row.setGraduateTime(formatCompact(vo.getGraduateTime()));
            row.setEnlistTime(vo.getEnlistTime() == null ? null : formatCompact(vo.getEnlistTime().toLocalDate()));
            row.setRetireTuitionDue(vo.getRetireTuitionDue());
            row.setCompensationAmount(vo.getCompensationAmount());
            row.setCompensationDetail(vo.getCompensationDetail());
            row.setRelationship(vo.getRelationship());
            row.setCardHolder(firstNonBlank(vo.getCardHolder(), vo.getStudentName()));
            row.setBankCardNo(vo.getBankCardNo());
            row.setBankBranch(vo.getBankBranch());
            row.setCardHolderPhone(vo.getCardHolderPhone());
            row.setContactPersonPhone(vo.getContactPersonPhone());
            row.setRemark(vo.getRemark());
            rows.add(row);
        }
        return rows;
    }

    @Override
    public List<EnlistGrantExport> buildGrantExportRows(EnlistRecordQuery query) {
        List<EnlistRecordVO> records = listForExport(query);
        List<EnlistGrantExport> rows = new ArrayList<>();
        int seq = 1;
        for (EnlistRecordVO vo : records) {
            boolean hasGrant = vo.getGrantAmount() != null
                    || Integer.valueOf(1).equals(vo.getGrantPaid())
                    || trimToNull(vo.getGrantLevel()) != null;
            if (!hasGrant) continue;
            EnlistGrantExport row = new EnlistGrantExport();
            row.setSeq(seq++);
            row.setCollegeName(vo.getCollegeName());
            row.setMajorName(vo.getMajorName());
            row.setClassName(vo.getClassName());
            row.setName(vo.getStudentName());
            row.setIdCard(upper(vo.getIdCard()));
            row.setEnrollDate(formatCompact(firstNonNull(vo.getEnrollDate(), vo.getStudentEnrollmentDate())));
            row.setEnlistTime(vo.getEnlistTime() == null ? null : formatCompact(vo.getEnlistTime().toLocalDate()));
            row.setRetireTime(formatCompact(vo.getRetireTime()));
            row.setResumeTime(formatCompact(vo.getResumeTime()));
            row.setStudyDuration(vo.getStudyDuration());
            row.setRetireIdentity(vo.getRetireIdentity());
            row.setEntranceExam(vo.getEntranceExam());
            row.setRetireCertNo(vo.getRetireCertNo());
            row.setContactPhone(firstNonBlank(vo.getContactPhone(), vo.getStudentPhone()));
            row.setGrantYear(vo.getGrantYear());
            row.setGrantTerm(vo.getGrantTerm());
            row.setGrantLevel(vo.getGrantLevel());
            row.setGrantAmount(vo.getGrantAmount());
            row.setBankCardNo(vo.getBankCardNo());
            row.setBankBranch(vo.getBankBranch());
            rows.add(row);
        }
        return rows;
    }

    // ============================================================
    // 方法 13A：buildFamilyExportRows —— 信息采集表导出（第 81 课；含双层表头，全部范围内记录）
    // ============================================================
    @Override
    public List<EnlistFamilyExport> buildFamilyExportRows(EnlistRecordQuery query) {
        List<EnlistRecordVO> records = listForExport(query);
        List<EnlistFamilyExport> rows = new ArrayList<>(records.size());
        int seq = 1;
        for (EnlistRecordVO vo : records) {
            EnlistFamilyExport row = new EnlistFamilyExport();
            row.setSeq(seq++);
            row.setUnit(vo.getCollegeName());
            row.setName(vo.getStudentName());
            row.setIdCard(upper(vo.getIdCard()));
            row.setFatherName(vo.getFatherName());
            row.setFatherIdCard(upper(vo.getFatherIdCard()));
            row.setFatherPhone(vo.getFatherPhone());
            row.setMotherName(vo.getMotherName());
            row.setMotherIdCard(upper(vo.getMotherIdCard()));
            row.setMotherPhone(vo.getMotherPhone());
            row.setPreferentialTitle(vo.getPreferentialTitle());
            row.setPreferentialName(vo.getPreferentialName());
            rows.add(row);
        }
        return rows;
    }

    // ============================================================
    // 方法 13B：pagePolitical —— 政审统计分页（admin 全量、书记/院长本院、辅导员本班）
    //   政审行无学生主键，数据范围按导入文本匹配：辅导员=本班班级名集合，书记/院长=本院学院名。
    // ============================================================
    @Override
    public PageResult<EnlistPoliticalVO> pagePolitical(EnlistPoliticalQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "政审统计由辅导员/书记/院长查看");
        applyPoliticalScope(query);

        if (query.getPageNum() == null || query.getPageNum() < 1) query.setPageNum(1);
        if (query.getPageSize() == null || query.getPageSize() < 1) query.setPageSize(10);
        if (query.getPageSize() > 100) query.setPageSize(100);
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());

        long total = enlistPoliticalReviewMapper.findCountByQuery(query);
        List<EnlistPoliticalVO> rows = total == 0 ? List.of()
                : enlistPoliticalReviewMapper.findByQuery(query);
        return new PageResult<>(total, rows);
    }

    @Override
    public List<EnlistPoliticalExport> buildPoliticalExportRows(EnlistPoliticalQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "政审统计导出由辅导员/书记/院长操作");
        applyPoliticalScope(query);
        query.setPageNum(null);
        query.setPageSize(null);
        query.setOffset(null);

        List<EnlistPoliticalVO> records = enlistPoliticalReviewMapper.findByQuery(query);
        List<EnlistPoliticalExport> rows = new ArrayList<>(records.size());
        int seq = 1;
        for (EnlistPoliticalVO vo : records) {
            EnlistPoliticalExport row = new EnlistPoliticalExport();
            row.setSeq(seq++);
            row.setBatch(vo.getBatch());
            row.setCollegeName(vo.getCollegeName());
            row.setClassName(vo.getClassName());
            row.setClassTeacher(vo.getClassTeacher());
            row.setReviewStudents(vo.getReviewStudents());
            row.setEducationStatus(vo.getEducationStatus());
            row.setSchoolingYears(vo.getSchoolingYears());
            row.setTrackingNo(vo.getTrackingNo());
            row.setReceiver(vo.getReceiver());
            row.setReceiverAddress(vo.getReceiverAddress());
            row.setSender(vo.getSender());
            row.setRemark(vo.getRemark());
            rows.add(row);
        }
        return rows;
    }

    /** 政审统计数据范围：覆盖请求可能注入的 classNames/collegeName（admin 之外一律服务端重写） */
    private void applyPoliticalScope(EnlistPoliticalQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("dean") || roles.contains("secretary")) {
            var me = sysUserService.findById(userId);
            query.setCollegeName(me.getCollegeId() == null ? "\u0000不存在的学院"
                    : eduCollegeService.findById(me.getCollegeId()).getCollegeName());
            query.setClassNames(null);
            return;
        }
        if (roles.contains("counselor")) {
            List<Long> classIds = eduClassService.findClassIdsOrNone(userId);
            query.setClassNames(classIds.stream()
                    .map(id -> {
                        EduClassVO clazz = eduClassService.findById(id);
                        return clazz == null ? null : clazz.getClassName();
                    })
                    .filter(java.util.Objects::nonNull)
                    .toList());
            query.setCollegeName(null);
            return;
        }
        query.setCollegeName(null);
        query.setClassNames(List.of());
    }

    // ============================================================
    // 方法 14：confirm —— 辅导员初审（0 → 1）
    // ============================================================
    @Override
    @Transactional
    public void confirm(Long id, String opinion) {

        // ── ① 角色闸 + 存在性 + 范围 + 状态机 ──────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor"), "初审由辅导员操作");
        EnlistRecord record = findInScope(id, userId);
        assertCanTransit(record, EnlistStatus.CONFIRMED, "只有已登记的记录可以初审");

        // ── ② CAS 初审：WHERE status=0，影响行数 0 = 并发下已被处理 ──
        if (enlistRecordMapper.updateConfirmed(id, userId, opinion) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录状态已变化，请刷新后重试");
        }
        log.info("用户[{}] 初审应征记录 id={}", userId, id);
    }

    // ============================================================
    // 方法 15：audit —— 书记/院长终审（1 → 2，通知学生）
    // ============================================================
    @Override
    @Transactional
    public void audit(Long id, String opinion) {

        // ── ① 角色闸 + 存在性 + 范围 + 状态机 ──────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("secretary"), "终审由书记/院长操作");
        EnlistRecord record = findInScope(id, userId);
        assertCanTransit(record, EnlistStatus.AUDITED, "只有初审通过的记录可以终审");

        // ── ② CAS 终审 ────────────────────────────────────────────
        if (enlistRecordMapper.updateAudited(id, userId, opinion) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录状态已变化，请刷新后重试");
        }

        // ── ③ 站内通知学生（事务内写入：业务回滚则消息不落库）───────
        notifyStudent(record.getStudentId(), "【征兵入伍】终审通过",
                "您的 " + record.getApplyYear() + " 年应征登记已通过终审，请按要求参加后续环节。");
        log.info("用户[{}] 终审应征记录 id={}", userId, id);
    }

    // ============================================================
    // 方法 16：reject —— 驳回（0/1 → 9，通知学生）
    // ============================================================
    @Override
    @Transactional
    public void reject(Long id, EnlistRejectCreate dto) {

        // ── ① 角色闸（初审级驳回=辅导员、终审级驳回=书记；dean 恒放行）──
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "驳回由辅导员/书记/院长操作");
        EnlistRecord record = findInScope(id, userId);

        // ── ② 状态闸：0/1 可驳回（期望状态按当前状态传入，一条 CAS 同时校验并写入）──
        EnlistStatus current = EnlistStatus.of(record.getStatus());
        if (!current.canTransitTo(EnlistStatus.REJECTED)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "当前状态（" + current.getText() + "）不允许驳回");
        }

        if (enlistRecordMapper.updateRejected(id, current.getCode(), userId, dto.getRejectReason()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录状态已变化，请刷新后重试");
        }

        // ── ③ 站内通知学生（含驳回原因）────────────────────────────
        notifyStudent(record.getStudentId(), "【征兵入伍】登记被驳回",
                "您的 " + record.getApplyYear() + " 年应征登记被驳回，原因：" + dto.getRejectReason());
        log.info("用户[{}] 驳回应征记录 id={}", userId, id);
    }

    // ============================================================
    // 方法 17：complete —— 标记已入伍（2 → 3，通知学生）
    // ============================================================
    @Override
    @Transactional
    public void complete(Long id) {

        // ── ① 角色闸 + 存在性 + 范围 + 状态机 ──────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("secretary"), "标记入伍由书记/院长操作");
        EnlistRecord record = findInScope(id, userId);
        assertCanTransit(record, EnlistStatus.ENLISTED, "只有终审通过的记录可以标记入伍");

        // ── ② CAS 标记入伍 ─────────────────────────────────────────
        if (enlistRecordMapper.updateEnlisted(id) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录状态已变化，请刷新后重试");
        }

        // ── ③ 站内通知学生 ─────────────────────────────────────────
        notifyStudent(record.getStudentId(), "【征兵入伍】恭喜入伍",
                "您的 " + record.getApplyYear() + " 年应征已标记入伍，祝军旅生涯顺利！");
        log.info("用户[{}] 标记应征记录[{}]已入伍", userId, id);
    }

    // ============================================================
    // 私有助手
    // ============================================================

    /** 分页公共段：兜底 + 计数 + 文案翻译 */
    private PageResult<EnlistRecordVO> doPage(EnlistRecordQuery query) {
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

        long total = enlistRecordMapper.findCountByQuery(query);
        List<EnlistRecordVO> records = enlistRecordMapper.findByQuery(query).stream()
                .map(vo -> {
                    fillTexts(vo);
                    return vo;
                }).toList();
        return new PageResult<>(total, records);
    }

    /** 导出公共段：角色闸 + 数据范围 + 不分页查询 */
    private List<EnlistRecordVO> listForExport(EnlistRecordQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "征兵导出由辅导员/书记/院长操作");
        applyScope(query);
        query.setPageNum(null);
        query.setPageSize(null);
        query.setOffset(null);
        List<EnlistRecordVO> records = enlistRecordMapper.findByQuery(query);
        records.forEach(this::fillTexts);
        return records;
    }

    /** 存在性 + 数据范围复核（初审/终审/驳回/入伍/维护统一入口） */
    private EnlistRecord findInScope(Long id, Long userId) {
        EnlistRecord record = enlistRecordMapper.findById(id);
        if (record == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + id);
        }
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return record;
        if (roles.contains("dean") || roles.contains("secretary")) {
            var me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && me.getCollegeId().equals(record.getCollegeId())) return record;
            // 跨院与"不存在"同口径 404（防探测）；角色不足才是 403（requireAnyRole 层）
            throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + record.getId());
        }
        if (roles.contains("counselor")) {
            if (record.getClassId() != null
                    && eduClassService.findClassIdsOrNone(userId).contains(record.getClassId())) return record;
            // 跨班与"不存在"同口径 404
            throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + record.getId());
        }
        // 其他无权限角色：与"不存在"同口径 404（角色闸在 requireAnyRole，那里才 403）
        throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + record.getId());
    }

    /** 附件读写入口：学生仅本人记录，教师按数据范围 */
    private EnlistRecord findAccessibleRecord(Long id) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) {
            EnlistRecord record = enlistRecordMapper.findById(id);
            if (record == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + id);
            }
            return record;
        }
        if (isTeacherScopeRole(roles)) {
            return findInScope(id, userId);
        }
        EnlistRecord record = enlistRecordMapper.findById(id);
        if (record == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + id);
        }
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null || !student.getId().equals(record.getStudentId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "应征记录不存在: id=" + id);
        }
        return record;
    }

    /** 是否教师侧数据范围角色（admin 不在此列，单独判断） */
    private boolean isTeacherScopeRole(List<String> roles) {
        return roles.contains("admin") || roles.contains("dean")
                || roles.contains("secretary") || roles.contains("counselor");
    }

    /** 导入行：学生必须已分班且班级有效（否则写出的行会成为数据范围外的孤儿） */
    private EduClassVO requireStudentClass(StuStudent student) {
        if (student.getClassId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "学生尚未分班，无法导入: " + student.getName());
        }
        EduClassVO clazz = eduClassService.findById(student.getClassId());
        if (clazz == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "学生班级不存在: classId=" + student.getClassId());
        }
        return clazz;
    }

    /**
     * 导入行学生匹配（第 81 课口径）：身份证号优先；缺身份证号按姓名兜底，
     * 重名时若行内带了班级全称则按班级收窄，仍不唯一即报错要求补身份证号。
     * 命中后再校验行内姓名与档案一致（防身份证/姓名错配）。
     */
    private StuStudent resolveImportStudent(String idCardRaw, String nameRaw, String classNameRaw) {
        String idCard = normalizeIdCard(idCardRaw);
        String rowName = trimToNull(nameRaw);
        StuStudent student;
        if (idCard != null) {
            student = stuStudentService.findByIdCard(idCard);
            if (student == null || student.getDeleted() == 1) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "身份证号未匹配到学生档案: " + idCard);
            }
        } else {
            if (rowName == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "身份证号/姓名不能为空");
            }
            List<StuStudent> matches = stuStudentService.findByName(rowName).stream()
                    .filter(s -> s.getDeleted() != 1)
                    .toList();
            String className = trimToNull(classNameRaw);
            if (matches.size() > 1 && className != null) {
                List<StuStudent> byClass = matches.stream()
                        .filter(s -> className.equals(classNameOf(s)))
                        .toList();
                if (!byClass.isEmpty()) matches = byClass;
            }
            if (matches.isEmpty()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "姓名未匹配到学生档案: " + rowName);
            }
            if (matches.size() > 1) {
                throw new BusinessException(ErrorCode.BAD_REQUEST,
                        "姓名「" + rowName + "」对应多名学生，请补充身份证号");
            }
            student = matches.get(0);
        }
        if (rowName != null && !rowName.equals(student.getName())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "姓名与学生档案不一致（" + student.getName() + "）");
        }
        return student;
    }

    /** 学生班级名称（重名收窄用；未分班/班级失效返回 null） */
    private String classNameOf(StuStudent student) {
        if (student.getClassId() == null) return null;
        EduClassVO clazz = eduClassService.findById(student.getClassId());
        return clazz != null ? clazz.getClassName() : null;
    }

    /** 导入行公共填充：三列冗余同源 + 来源 + 军种沿用旧记录（新记录兜底其他） */
    private void fillCommon(EnlistRecord record, StuStudent student, EduClassVO clazz,
                            String applyYear, Integer source, EnlistRecord existing) {
        record.setStudentId(student.getId());
        record.setClassId(student.getClassId());
        record.setCollegeId(clazz.getCollegeId());
        record.setApplyYear(applyYear);
        record.setSource(source);
        record.setBranch(existing != null ? existing.getBranch() : EnlistBranch.OTHER.getCode());
    }

    /** 导入落库：无记录/旧记录已驳回则新建（状态 3 已入伍），否则按布局只更新本布局字段 */
    private void upsertImported(EnlistRecord existing, EnlistRecord record, String kind) {
        if (existing == null || existing.getStatus() == EnlistStatus.REJECTED.getCode()) {
            record.setCreateTime(LocalDateTime.now());
            enlistRecordMapper.insertImported(record);
            return;
        }
        record.setId(existing.getId());
        switch (kind) {
            case "roster" -> enlistRecordMapper.updateRosterImport(record);
            case "tuition" -> enlistRecordMapper.updateTuitionImport(record);
            case "compensation" -> enlistRecordMapper.updateCompensationImport(record);
            case "grant" -> enlistRecordMapper.updateGrantImport(record);
            case "family" -> enlistRecordMapper.updateFamilyImport(record);
            default -> {
            }
        }
    }

    /** 身份证号统一去空格并转大写（校验位 X 大小写不敏感） */
    private static String normalizeIdCard(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.replaceAll("\\s+", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }

    /** 导入行必须落在当前教师的数据范围内，避免"有导入权限就能导入全校" */
    private void assertStudentInScope(Long userId, EduClassVO clazz) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("dean") || roles.contains("secretary")) {
            var me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && me.getCollegeId().equals(clazz.getCollegeId())) return;
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权导入其他学院的学生");
        }
        if (roles.contains("counselor")) {
            if (clazz.getId() != null && eduClassService.findClassIdsOrNone(userId).contains(clazz.getId())) return;
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权导入其他班级的学生");
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, "无权导入征兵数据");
    }

    /** 状态机转移校验（统一文案） */
    private void assertCanTransit(EnlistRecord record, EnlistStatus target, String message) {
        EnlistStatus current = EnlistStatus.of(record.getStatus());
        if (!current.canTransitTo(target)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    message + "（当前：" + current.getText() + "）");
        }
    }

    /** 站内通知学生（经档案反查登录账号；无档案/无账号则跳过不阻断业务） */
    private void notifyStudent(Long studentId, String title, String content) {
        StuStudent student = stuStudentService.findByIdAny(studentId);
        if (student != null && student.getUserId() != null) {
            // 发送前按列长截断：sys_message.title VARCHAR(100)、content VARCHAR(500)，
            // 驳回原因可长 500，拼接后超长会在发送时 500 并回滚整个驳回事务
            sysMessageService.sendMessage(student.getUserId(), truncate(title, 100), truncate(content, 500));
        }
    }

    /** 列长截断：超长直接截到列上限（null 原样返回） */
    private String truncate(String text, int maxLen) {
        if (text == null) return null;
        return text.length() > maxLen ? text.substring(0, maxLen) : text;
    }

    /** 读路径数据范围（管理列表）：dean/书记本院、辅导员本班、其他角色恒不匹配 */
    private void applyScope(EnlistRecordQuery query) {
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

    /** 多角色闸：admin/dean 恒放行；命中任一角色即放行 */
    private void requireAnyRole(Long userId, List<String> roleCodes, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin") || roles.contains("dean")) return;
        for (String roleCode : roleCodes) {
            if (roles.contains(roleCode)) return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, message);
    }

    /** 文案翻译：状态/军种/来源/性别/是否 */
    private void fillTexts(EnlistRecordVO vo) {
        vo.setBranchText(branchText(vo.getBranch()));
        vo.setStatusText(statusText(vo.getStatus()));
        vo.setSourceText(EnlistSource.textOf(vo.getSource()));
        vo.setGenderText(genderText(vo.getGender()));
        vo.setSuspendedText(yesNoText(vo.getSuspended()));
        vo.setTuitionReduceFormSentText(yesNoText(vo.getTuitionReduceFormSent()));
        vo.setGrantPaidText(yesNoText(vo.getGrantPaid()));
        vo.setTuitionCompensatedText(yesNoText(vo.getTuitionCompensated()));
    }

    /** 军种文案（未知码兜底） */
    private String branchText(Integer code) {
        return EnlistBranch.textOf(code);
    }

    /** 状态文案（未知码兜底） */
    private String statusText(Integer code) {
        return EnlistStatus.textOf(code);
    }

    private String genderText(Integer gender) {
        if (gender == null) return "未知";
        return switch (gender) {
            case 1 -> "男";
            case 2 -> "女";
            default -> "未知";
        };
    }

    private String yesNoText(Integer value) {
        if (value == null) return null;
        return value == 1 ? "是" : value == 0 ? "否" : null;
    }

    private void validateSource(Integer source) {
        if (source == null || (source != EnlistSource.LOCAL.getCode() && source != EnlistSource.SCHOOL.getCode())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "入伍来源只能是 1地方入伍 2学校入伍");
        }
    }

    private void validateApplyYear(String applyYear) {
        if (applyYear == null || !applyYear.matches("\\d{4}")) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "入伍年份格式不正确（yyyy）: " + applyYear);
        }
    }

    /** 行模型字符串统一 trim（空串归 null），避免把空格写进库 */
    private void normalizeText(EnlistRecord record) {
        record.setBatch(trimToNull(record.getBatch()));
        record.setNativePlace(trimToNull(record.getNativePlace()));
        record.setContactPhone(trimToNull(record.getContactPhone()));
        record.setMotherPhone(trimToNull(record.getMotherPhone()));
        record.setFatherPhone(trimToNull(record.getFatherPhone()));
        record.setHomeAddress(trimToNull(record.getHomeAddress()));
        record.setEducationLevel(trimToNull(record.getEducationLevel()));
        record.setEnlistPlace(trimToNull(record.getEnlistPlace()));
        record.setNoticeNo(trimToNull(record.getNoticeNo()));
        record.setMaterialStatus(trimToNull(record.getMaterialStatus()));
        record.setSchoolingYears(trimToNull(record.getSchoolingYears()));
        record.setRemark(trimToNull(record.getRemark()));
        record.setResumeYears(trimToNull(record.getResumeYears()));
        record.setResumeEducationLevel(trimToNull(record.getResumeEducationLevel()));
        record.setTuitionReduceDetail(trimToNull(record.getTuitionReduceDetail()));
        record.setCardHolder(trimToNull(record.getCardHolder()));
        record.setBankCardNo(trimToNull(record.getBankCardNo()));
        record.setBankBranch(trimToNull(record.getBankBranch()));
        record.setFatherName(trimToNull(record.getFatherName()));
        record.setFatherIdCard(trimToNull(record.getFatherIdCard()));
        record.setMotherName(trimToNull(record.getMotherName()));
        record.setMotherIdCard(trimToNull(record.getMotherIdCard()));
        record.setPreferentialTitle(trimToNull(record.getPreferentialTitle()));
        record.setPreferentialName(trimToNull(record.getPreferentialName()));
        record.setStudyDuration(trimToNull(record.getStudyDuration()));
        record.setRetireIdentity(trimToNull(record.getRetireIdentity()));
        record.setEntranceExam(trimToNull(record.getEntranceExam()));
        record.setRetireCertNo(trimToNull(record.getRetireCertNo()));
        record.setGrantLevel(trimToNull(record.getGrantLevel()));
        record.setGrantYear(trimToNull(record.getGrantYear()));
        record.setGrantTerm(trimToNull(record.getGrantTerm()));
        record.setCompensationDetail(trimToNull(record.getCompensationDetail()));
        record.setRelationship(trimToNull(record.getRelationship()));
        record.setCardHolderPhone(trimToNull(record.getCardHolderPhone()));
        record.setContactPersonPhone(trimToNull(record.getContactPersonPhone()));
    }

    /** 兵种文本 → 编码：空=其他（6），支持中文名或 1~6，非法值整行失败 */
    private Integer parseBranch(String raw) {
        String value = trimToNull(raw);
        if (value == null) return EnlistBranch.OTHER.getCode();
        for (EnlistBranch branch : EnlistBranch.values()) {
            if (branch.getText().equals(value)) return branch.getCode();
        }
        try {
            int code = Integer.parseInt(value);
            if (code >= 1 && code <= 6) return code;
        } catch (NumberFormatException ignored) {
            // 继续走统一报错
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST,
                "兵种只能填 陆军/海军/空军/火箭军/武警/其他：" + raw);
    }

    /** 是否文本 → 0/1：空=null，支持 是/否、1/0、true/false */
    private Integer parseYesNo(String raw, String fieldName) {
        String value = trimToNull(raw);
        if (value == null) return null;
        return switch (value) {
            case "是", "1", "true", "TRUE", "Y", "y", "yes", "YES" -> 1;
            case "否", "0", "false", "FALSE", "N", "n", "no", "NO" -> 0;
            default -> throw new BusinessException(ErrorCode.BAD_REQUEST,
                    fieldName + "只能填 是/否（或 1/0）：" + raw);
        };
    }

    /** 宽松日期解析：兼容 2024-09-01、2024/9/1、2024.9.1、20240901、2024年9月1日、Excel 日期串行数 45536 */
    private LocalDate parseDate(String raw, String fieldName) {
        String value = trimToNull(raw);
        if (value == null) return null;
        int space = value.indexOf(' ');
        if (space > 0) value = value.substring(0, space);
        int tIndex = value.indexOf('T');
        if (tIndex > 0) value = value.substring(0, tIndex);
        // Excel 常规格式整数可能带 ".0" 尾巴（45536.0）
        value = value.replaceAll("(\\.0+)$", "");

        // Excel 日期串行数（1900 日期系统）：45536 = 2024-09-01；范围限定避免把普通数字误判成日期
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

    /** 金额解析：允许千分位/￥/元，空=null，负数报错 */
    private BigDecimal parseAmount(String raw, String fieldName) {
        String value = trimToNull(raw);
        if (value == null) return null;
        value = value.replace(",", "").replace("，", "")
                .replace("￥", "").replace("¥", "").replace("元", "").trim();
        try {
            BigDecimal amount = new BigDecimal(value);
            if (amount.signum() < 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, fieldName + "不能为负数：" + raw);
            }
            return amount;
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, fieldName + "不是有效金额：" + raw);
        }
    }

    private String formatDate(LocalDate date) {
        return date == null ? null : date.format(DATE_FMT);
    }

    private String formatCompact(LocalDate date) {
        return date == null ? null : date.format(COMPACT_DATE_FMT);
    }

    private String upper(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) return first;
        return second != null && !second.isBlank() ? second : null;
    }

    private <T> T firstNonNull(T first, T second) {
        return first != null ? first : second;
    }

    private String trimToNull(String raw) {
        if (raw == null) return null;
        String value = raw.trim();
        return value.isEmpty() ? null : value;
    }

    /**
     * 只接受上传接口产出的地址：本地 /file/view/... 或 http(s) 绝对地址。
     * 这能挡掉 javascript:/data: 等会被渲染到页面的危险协议。
     */
    private boolean isAllowedFileUrl(String url) {
        if (url.isEmpty() || url.length() > MAX_FILE_URL_LENGTH
                || url.chars().anyMatch(Character::isWhitespace)) {
            return false;
        }
        if (url.startsWith("https://") || url.startsWith("http://")) {
            return true;
        }
        return url.startsWith("/") && url.contains("/file/view/") && !url.contains("..");
    }

    /** 文件名只用于展示与下载名：去掉目录部分、控制字符与 Windows 非法字符。 */
    private String attachmentName(String raw, String url) {
        String name = raw == null ? "" : raw.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1)
                .replaceAll("[\\u0000-\\u001F\\u007F:*?\"<>|]", "")
                .trim();
        if (name.isEmpty()) {
            name = url.substring(url.lastIndexOf('/') + 1);
        }
        if (name.isEmpty()) {
            name = "附件";
        }
        return name.length() > MAX_FILE_NAME_LENGTH
                ? name.substring(name.length() - MAX_FILE_NAME_LENGTH)
                : name;
    }
}
