package com.kk.stumanager.modules.enlist.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.alibaba.excel.EasyExcel;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.enlist.dto.EnlistApplyCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistAttachmentInput;
import com.kk.stumanager.modules.enlist.dto.EnlistEditDTO;
import com.kk.stumanager.modules.enlist.dto.EnlistImportResult;
import com.kk.stumanager.modules.enlist.dto.EnlistRecordQuery;
import com.kk.stumanager.modules.enlist.dto.EnlistRejectCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistRosterImport;
import com.kk.stumanager.modules.enlist.dto.EnlistTuitionImport;
import com.kk.stumanager.modules.enlist.entity.EnlistAttachment;
import com.kk.stumanager.modules.enlist.entity.EnlistBranch;
import com.kk.stumanager.modules.enlist.entity.EnlistRecord;
import com.kk.stumanager.modules.enlist.entity.EnlistSource;
import com.kk.stumanager.modules.enlist.entity.EnlistStatus;
import com.kk.stumanager.modules.enlist.mapper.EnlistAttachmentMapper;
import com.kk.stumanager.modules.enlist.mapper.EnlistRecordMapper;
import com.kk.stumanager.modules.enlist.service.EnlistService;
import com.kk.stumanager.modules.enlist.vo.EnlistAttachmentVO;
import com.kk.stumanager.modules.enlist.vo.EnlistRecordVO;
import com.kk.stumanager.modules.enlist.vo.EnlistRosterExport;
import com.kk.stumanager.modules.enlist.vo.EnlistTuitionExport;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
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
import java.util.List;
import java.util.Set;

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
    private static final List<DateTimeFormatter> DATE_PARSERS = List.of(
            DateTimeFormatter.ofPattern("yyyy-M-d"),
            DateTimeFormatter.ofPattern("yyyy/M/d"),
            DateTimeFormatter.ofPattern("yyyy.M.d"),
            DateTimeFormatter.ofPattern("yyyyMMdd"),
            DateTimeFormatter.ofPattern("yyyy年M月d日")
    );

    private final EnlistRecordMapper enlistRecordMapper;
    private final EnlistAttachmentMapper enlistAttachmentMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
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
                             StuStudentService stuStudentService,
                             EduClassService eduClassService,
                             SysUserService sysUserService,
                             SysMessageService sysMessageService) {
        this.enlistRecordMapper = enlistRecordMapper;
        this.enlistAttachmentMapper = enlistAttachmentMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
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
    // 方法 8：importRoster —— 花名册导入（按学号匹配）
    // ============================================================
    @Override
    public EnlistImportResult importRoster(InputStream inputStream, Integer source, String applyYear) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "征兵导入由辅导员/书记/院长操作");
        validateSource(source);
        validateApplyYear(applyYear);

        EnlistRosterImportListener listener = new EnlistRosterImportListener(self, source, applyYear);
        try {
            EasyExcel.read(inputStream, EnlistRosterImport.class, listener)
                    .sheet()
                    .headRowNumber(1)
                    .doRead();
        } catch (Exception e) {
            log.error("征兵花名册导入失败", e);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Excel 读取失败，请检查文件格式");
        }
        return listener.getResult();
    }

    // ============================================================
    // 方法 9：importTuition —— 学费资助汇总导入（按身份证号匹配）
    // ============================================================
    @Override
    public EnlistImportResult importTuition(InputStream inputStream, Integer source, String applyYear) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "征兵导入由辅导员/书记/院长操作");
        validateSource(source);
        validateApplyYear(applyYear);

        EnlistTuitionImportListener listener = new EnlistTuitionImportListener(self, source, applyYear);
        try {
            EasyExcel.read(inputStream, EnlistTuitionImport.class, listener)
                    .sheet()
                    .headRowNumber(1)
                    .doRead();
        } catch (Exception e) {
            log.error("征兵学费资助导入失败", e);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "Excel 读取失败，请检查文件格式");
        }
        return listener.getResult();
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

        EnlistRecord record = new EnlistRecord();
        record.setStudentId(student.getId());
        record.setClassId(student.getClassId());
        record.setCollegeId(clazz.getCollegeId());
        record.setApplyYear(applyYear);
        record.setSource(source);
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

        EnlistRecord existing = enlistRecordMapper.findLatestByStudentAndYear(student.getId(), applyYear);
        if (existing == null || existing.getStatus() == EnlistStatus.REJECTED.getCode()) {
            record.setCreateTime(LocalDateTime.now());
            enlistRecordMapper.insertImported(record);
        } else {
            record.setId(existing.getId());
            enlistRecordMapper.updateRosterImport(record);
        }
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
        String idCard = EnlistTuitionImportListener.normalizeIdCard(row.getIdCard());
        if (idCard == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "身份证号不能为空");
        }
        StuStudent student = stuStudentService.findByIdCard(idCard);
        if (student == null || student.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "身份证号未匹配到学生档案: " + idCard);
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
        record.setStudentId(student.getId());
        record.setClassId(student.getClassId());
        record.setCollegeId(clazz.getCollegeId());
        record.setApplyYear(applyYear);
        record.setSource(source);
        record.setBranch(existing != null ? existing.getBranch() : EnlistBranch.OTHER.getCode());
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

        if (existing == null || existing.getStatus() == EnlistStatus.REJECTED.getCode()) {
            record.setCreateTime(LocalDateTime.now());
            enlistRecordMapper.insertImported(record);
        } else {
            record.setId(existing.getId());
            enlistRecordMapper.updateTuitionImport(record);
        }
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
    // 方法 13：buildTuitionExportRows —— 学费资助汇总导出
    // ============================================================
    @Override
    public List<EnlistTuitionExport> buildTuitionExportRows(EnlistRecordQuery query) {
        List<EnlistRecordVO> records = listForExport(query);
        List<EnlistTuitionExport> rows = new ArrayList<>(records.size());
        int seq = 1;
        for (EnlistRecordVO vo : records) {
            EnlistTuitionExport row = new EnlistTuitionExport();
            row.setSeq(seq++);
            row.setName(vo.getStudentName());
            row.setGenderText(vo.getGenderText());
            row.setIdCard(upper(vo.getIdCard()));
            row.setSchoolingYears(firstNonBlank(vo.getSchoolingYears(), vo.getStudentStudyLength()));
            row.setCollegeName(vo.getCollegeName());
            row.setMajorName(vo.getMajorName());
            row.setClassName(vo.getClassName());
            row.setEnrollDate(formatDate(firstNonNull(vo.getEnrollDate(), vo.getStudentEnrollmentDate())));
            row.setEnlistTime(vo.getEnlistTime() == null ? null : formatDate(vo.getEnlistTime().toLocalDate()));
            row.setRetireTime(formatDate(vo.getRetireTime()));
            row.setResumeTime(formatDate(vo.getResumeTime()));
            row.setGraduateTime(formatDate(vo.getGraduateTime()));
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

    /** 宽松日期解析：兼容 2024-09-01、2024/9/1、2024.9.1、20240901、2024年9月1日 */
    private LocalDate parseDate(String raw, String fieldName) {
        String value = trimToNull(raw);
        if (value == null) return null;
        int space = value.indexOf(' ');
        if (space > 0) value = value.substring(0, space);
        int tIndex = value.indexOf('T');
        if (tIndex > 0) value = value.substring(0, tIndex);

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
