package com.kk.stumanager.modules.pu.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.utils.AcademicYearUtils;
import com.kk.stumanager.common.utils.NameNormalizer;
import com.kk.stumanager.modules.activity.entity.ActCategory;
import com.kk.stumanager.modules.ai.client.AiVisionClient;
import com.kk.stumanager.modules.ai.entity.AiProvider;
import com.kk.stumanager.modules.ai.service.AiProviderService;
import com.kk.stumanager.modules.assess.entity.AssessDimensionCode;
import com.kk.stumanager.modules.assess.entity.AssessMappingVersion;
import com.kk.stumanager.modules.file.service.FileService;
import com.kk.stumanager.modules.file.storage.StoredFile;
import com.kk.stumanager.modules.file.vo.FileUploadVO;
import com.kk.stumanager.modules.pu.dto.PuCategoryMappingRow;
import com.kk.stumanager.modules.pu.dto.PuImportQuery;
import com.kk.stumanager.modules.pu.entity.PuImport;
import com.kk.stumanager.modules.pu.entity.PuImportCategory;
import com.kk.stumanager.modules.pu.entity.PuImportStatus;
import com.kk.stumanager.modules.pu.mapper.PuImportCategoryMapper;
import com.kk.stumanager.modules.pu.mapper.PuImportMapper;
import com.kk.stumanager.modules.pu.service.PuImportService;
import com.kk.stumanager.modules.pu.support.PuVisionPrompt;
import com.kk.stumanager.modules.pu.support.PuVisionResult;
import com.kk.stumanager.modules.pu.vo.PuImportCategoryVO;
import com.kk.stumanager.modules.pu.vo.PuImportVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;

/**
 * PU 截图导入实现。
 *
 * 【异步链路】上传只做三件事：校验 + 落文件 + 插一行待识别，然后投递线程池；
 * 学生轮询记录状态，识别完成后进入待审核，教师通过后才成为综测的 PU 数据源。
 *
 * 【高并发口径】
 *  - 识别任务用 CAS（status=0→1）领取，重复投递/多线程同时抢同一条都只有一次会真正执行；
 *  - 每生每学年唯一键由数据库生成列兜底，两个并发上传只有一个能插入；
 *  - 线程池满时标记该条识别失败并返回可读提示，不占用 pending 唯一位，学生可立即重传。
 */
@Slf4j
@Service
public class PuImportServiceImpl implements PuImportService {

    /** 单学生每日上传上限：防止误操作/恶意刷外部模型额度 */
    private static final int MAX_DAILY_UPLOADS = 6;

    /** 启动恢复最多补投的任务数 */
    private static final int RECOVERY_LIMIT = 300;

    /** AI 原始输出入库上限（text 字段，留够排查信息即可） */
    private static final int RAW_RESULT_MAX = 8000;

    /** 九类合计与总分的允许误差（截图取整/小数显示差异） */
    private static final BigDecimal TOTAL_TOLERANCE = new BigDecimal("1.0");

    /** 数据范围为空时的哨兵值 */
    private static final long EMPTY_SCOPE = -1L;

    /** 允许的截图扩展名 */
    private static final List<String> IMAGE_EXTENSIONS = List.of("jpg", "jpeg", "png");

    private final PuImportMapper importMapper;
    private final PuImportCategoryMapper categoryMapper;
    private final FileService fileService;
    private final AiProviderService aiProviderService;
    private final AiVisionClient aiVisionClient;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysUserService sysUserService;
    private final ThreadPoolTaskExecutor puImportExecutor;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public PuImportServiceImpl(PuImportMapper importMapper,
                               PuImportCategoryMapper categoryMapper,
                               FileService fileService,
                               AiProviderService aiProviderService,
                               AiVisionClient aiVisionClient,
                               StuStudentService stuStudentService,
                               EduClassService eduClassService,
                               SysUserService sysUserService,
                               @Qualifier("puImportExecutor") ThreadPoolTaskExecutor puImportExecutor,
                               PlatformTransactionManager transactionManager) {
        this.importMapper = importMapper;
        this.categoryMapper = categoryMapper;
        this.fileService = fileService;
        this.aiProviderService = aiProviderService;
        this.aiVisionClient = aiVisionClient;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
        this.puImportExecutor = puImportExecutor;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    // ==================== 学生端 ====================

    @Override
    public PuImportVO upload(MultipartFile file, String academicYear) {
        String year = AcademicYearUtils.normalize(academicYear);
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的截图");
        }
        if (!IMAGE_EXTENSIONS.contains(extensionOf(file.getOriginalFilename()))) {
            throw new BusinessException("仅支持 JPG/PNG 格式的截图");
        }
        Long userId = StpUtil.getLoginIdAsLong();
        StuStudent student = stuStudentService.findByUserId(userId);
        if (student == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生本人可上传 PU 截图");
        }
        if (importMapper.countTodayByUser(userId) >= MAX_DAILY_UPLOADS) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS,
                    "今日上传次数已达上限（" + MAX_DAILY_UPLOADS + " 次），请明天再试");
        }
        if (importMapper.findByPendingKey(student.getId(), year) != null) {
            throw new BusinessException("该学年已有一条待处理记录，请等待识别/审核完成后再上传");
        }

        FileUploadVO uploaded = fileService.upload(file);
        PuImport item = new PuImport();
        item.setStudentId(student.getId());
        item.setUserId(userId);
        item.setAcademicYear(year);
        item.setFileUrl(uploaded.getUrl());
        item.setFileName(uploaded.getName());
        item.setFileSize(uploaded.getSize() == null ? 0 : uploaded.getSize().intValue());
        item.setStatus(PuImportStatus.PENDING);
        try {
            importMapper.insert(item);
        } catch (DuplicateKeyException e) {
            // 两个请求同时通过前置检查时，唯一键只有一条能落库
            log.warn("PU 截图重复上传被唯一键拦截: studentId={} year={}", student.getId(), year);
            throw new BusinessException("该学年已有待处理记录，请勿重复上传");
        }
        // 插入成功后再投递；投递被拒会把本条标记为识别失败（不占 pending 位）
        dispatch(item.getId());
        return detailOf(item.getId());
    }

    @Override
    public List<PuImportVO> myList(String academicYear) {
        StuStudent student = stuStudentService.findByUserId(StpUtil.getLoginIdAsLong());
        if (student == null) {
            return List.of();
        }
        String year = StringUtils.hasText(academicYear) ? AcademicYearUtils.normalize(academicYear) : null;
        List<PuImportVO> list = importMapper.findMy(student.getId(), year);
        attachCategories(list);
        return list;
    }

    @Override
    public PuImportVO detail(Long id) {
        PuImportVO vo = importMapper.findVOById(id);
        if (vo == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在");
        }
        StuStudent me = stuStudentService.findByUserId(StpUtil.getLoginIdAsLong());
        boolean owner = me != null && me.getId().equals(vo.getStudentId());
        if (!owner) {
            if (!StpUtil.hasPermission("assess:pu:review")) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "无权查看该记录");
            }
            assertReviewScope(vo.getStudentId());
        }
        attachCategories(List.of(vo));
        return vo;
    }

    // ==================== 教师端 ====================

    @Override
    public PageResult<PuImportVO> page(PuImportQuery query) {
        applyScope(query);
        normalizePage(query);
        long total = importMapper.countPage(query);
        if (total == 0) {
            return new PageResult<>(0, List.of());
        }
        List<PuImportVO> records = importMapper.findPage(query);
        records.forEach(this::fillStatusText);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void approve(Long id, String remark) {
        Long reviewerId = StpUtil.getLoginIdAsLong();
        PuImport record = requireReviewable(id);
        // 先释放旧的生效位，再让本条生效；两步同事务，失败一起回滚
        importMapper.replaceActive(record.getStudentId(), record.getAcademicYear());
        try {
            if (importMapper.approve(id, reviewerId, trimToNull(remark)) == 0) {
                throw new BusinessException(ErrorCode.ERROR, "审核状态已变化，请刷新后重试");
            }
        } catch (DuplicateKeyException e) {
            // 同一学年并发通过两条（极罕见）：唯一键兜底，提示刷新
            throw new BusinessException(ErrorCode.ERROR, "该学年已有生效记录，请刷新后重试");
        }
        log.info("PU 截图审核通过: importId={} studentId={} year={} reviewer={}",
                id, record.getStudentId(), record.getAcademicYear(), reviewerId);
    }

    @Override
    @Transactional
    public void reject(Long id, String remark) {
        if (!StringUtils.hasText(remark)) {
            throw new BusinessException("请填写驳回原因");
        }
        Long reviewerId = StpUtil.getLoginIdAsLong();
        requireReviewable(id);
        if (importMapper.reject(id, reviewerId, remark.trim()) == 0) {
            throw new BusinessException(ErrorCode.ERROR, "审核状态已变化，请刷新后重试");
        }
        log.info("PU 截图审核驳回: importId={} reviewer={}", id, reviewerId);
    }

    private PuImport requireReviewable(Long id) {
        PuImport record = importMapper.findById(id);
        if (record == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在");
        }
        assertReviewScope(record.getStudentId());
        if (!Integer.valueOf(PuImportStatus.REVIEWING).equals(record.getStatus())) {
            throw new BusinessException("该记录不是待审核状态");
        }
        return record;
    }

    // ==================== 异步识别 ====================

    /**
     * 识别单条记录（线程池任务）。
     *
     * CAS 领取失败说明任务已被别的线程处理，直接退出——重复投递是幂等的。
     */
    void recognize(Long importId) {
        if (importMapper.claimForRecognition(importId) == 0) {
            return;
        }
        PuImport record = importMapper.findById(importId);
        if (record == null) {
            return;
        }
        try {
            AiProvider provider = aiProviderService.findVisionProvider();
            if (provider == null) {
                failWith(record, List.of("系统未配置视觉识别模型，请联系管理员在「系统管理 → 模型管理」中配置"),
                        null, null, 0, null);
                return;
            }
            StoredFile image = fileService.readByUrl(record.getFileUrl());
            String raw = aiVisionClient.recognize(provider, image.getContent(),
                    image.getContentType(), PuVisionPrompt.RECOGNITION);
            PuVisionResult result = PuVisionPrompt.parse(objectMapper, raw);
            complete(record, result, raw);
        } catch (BusinessException e) {
            log.warn("PU 截图识别失败: importId={} reason={}", importId, e.getMessage());
            failWith(record, List.of(e.getMessage()), null, null, 0, null);
        } catch (Exception e) {
            log.error("PU 截图识别异常: importId={}", importId, e);
            failWith(record, List.of("识别失败，请稍后重试或联系管理员"),
                    null, null, 0, null);
        }
    }

    /** 校验识别结果并落库（成功 → 待审核；任何一项不符 → 识别失败）。 */
    private void complete(PuImport record, PuVisionResult result, String raw) {
        StuStudent student = stuStudentService.findByIdAny(record.getStudentId());
        List<String> errors = new ArrayList<>();

        // 1. 学年：必须是具体学年且与学生所选一致；「全部」不能当作某学年的记录
        String detectedYear = PuVisionPrompt.normalizeYear(result.getAcademicYear());
        if (detectedYear == null) {
            errors.add("未能识别截图所属学年，请上传包含学年筛选的完整截图");
        } else if ("ALL".equals(detectedYear)) {
            errors.add("截图是「全部」累计数据，无法归属到单一学年；请切换到 "
                    + record.getAcademicYear() + " 学年后重新截图");
        } else if (!detectedYear.equals(record.getAcademicYear())) {
            errors.add("截图学年为 " + detectedYear + "，与所选学年 "
                    + record.getAcademicYear() + " 不一致");
        }

        // 2. 身份：姓名/学号至少识别出一项，且识别到的必须与当前账号一致
        int identityStatus = 0;
        String identityMessage = null;
        if (student == null) {
            errors.add("学生档案不存在或已删除");
        } else {
            List<String> identityErrors = new ArrayList<>();
            String identityOk = identityCheck(student, result, identityErrors);
            identityStatus = identityErrors.isEmpty() ? 1 : 2;
            identityMessage = identityErrors.isEmpty()
                    ? identityOk : String.join("；", identityErrors);
            errors.addAll(identityErrors);
        }

        // 3. 分数：总分必须可读且非负；该学年确实没有 PU 时允许 0 分，学年与身份已单独校验
        BigDecimal total = result.getTotalScore();
        Map<Integer, BigDecimal> scores = normalizeScores(result.getCategories(), total, errors);
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal score : scores.values()) {
            sum = sum.add(score);
        }
        if (total == null) {
            errors.add("未能识别截图中的 PU 总分");
        } else if (total.compareTo(BigDecimal.ZERO) < 0) {
            errors.add("识别到该学年 PU 总分为负数，请核对截图");
        } else if (sum.subtract(total).abs().compareTo(TOTAL_TOLERANCE) > 0) {
            errors.add("9 类分数合计 " + plain(sum) + " 与总分 " + plain(total)
                    + " 不一致，请上传清晰完整的截图");
        }

        if (!errors.isEmpty()) {
            failWith(record, errors, result, raw, identityStatus, identityMessage);
            return;
        }

        // 4. 映射与明细（9 类也入库，仅 dimension_code 为空，不进五维但计入 PU 总分）
        Map<Integer, String> dimensionByCategory = new HashMap<>();
        for (PuCategoryMappingRow mapping : importMapper.findMappings(AssessMappingVersion.CURRENT)) {
            dimensionByCategory.put(mapping.getPuCategory(), mapping.getDimensionCode());
        }
        List<PuImportCategory> categories = new ArrayList<>(9);
        for (int category = 1; category <= 9; category++) {
            PuImportCategory row = new PuImportCategory();
            row.setImportId(record.getId());
            row.setPuCategory(category);
            row.setCategoryName(ActCategory.textOf(category));
            row.setPuScore(scores.get(category).setScale(1, RoundingMode.HALF_UP));
            row.setDimensionCode(dimensionByCategory.get(category));
            row.setMappingVersion(AssessMappingVersion.CURRENT);
            categories.add(row);
        }

        PuImport patch = new PuImport();
        patch.setId(record.getId());
        patch.setTotalPu(total.setScale(1, RoundingMode.HALF_UP));
        patch.setDetectedYear(detectedYear);
        patch.setDetectedName(result.getStudentName());
        patch.setDetectedNo(result.getStudentNo());
        patch.setIdentityStatus(identityStatus);
        patch.setIdentityMessage(identityMessage);
        patch.setRawResult(truncate(raw, RAW_RESULT_MAX));
        try {
            transactionTemplate.executeWithoutResult(status -> {
                if (importMapper.finishRecognition(patch) == 0) {
                    throw new BusinessException("识别结果已失效，请重新上传");
                }
                categoryMapper.deleteByImportId(record.getId());
                categoryMapper.insertBatch(categories);
            });
            log.info("PU 截图识别完成: importId={} studentId={} year={} total={}",
                    record.getId(), record.getStudentId(), detectedYear, patch.getTotalPu());
        } catch (Exception e) {
            log.error("PU 识别结果保存失败: importId={}", record.getId(), e);
            failWith(record, List.of("识别结果保存失败，请稍后重试"), result, raw,
                    identityStatus, identityMessage);
        }
    }

    /**
     * 身份核对：返回通过说明；不一致时把原因写进 identityErrors。
     *
     * 规则：姓名/学号都读不出 → 拒绝；读出任意一项 → 必须与当前账号匹配；
     * 只读出一项时允许通过，但说明里注明另一项未识别。
     */
    private String identityCheck(StuStudent student, PuVisionResult result, List<String> identityErrors) {
        boolean nameReadable = StringUtils.hasText(result.getStudentName());
        boolean noReadable = StringUtils.hasText(result.getStudentNo());
        if (!nameReadable && !noReadable) {
            identityErrors.add("未能识别截图中的学生姓名和学号，无法核对身份");
            return null;
        }
        SysUser user = sysUserService.findByIdAny(student.getUserId());
        String expectedNo = user == null ? null
                : (StringUtils.hasText(user.getUserNo()) ? user.getUserNo() : user.getUsername());

        boolean nameOk = true;
        if (nameReadable) {
            String actual = NameNormalizer.key(result.getStudentName());
            String expected = NameNormalizer.key(student.getName());
            nameOk = actual != null && actual.equals(expected);
            if (!nameOk) {
                identityErrors.add("截图中的姓名「" + result.getStudentName() + "」与当前账号不一致");
            }
        }
        boolean noOk = true;
        if (noReadable) {
            noOk = expectedNo != null && expectedNo.equalsIgnoreCase(result.getStudentNo().trim());
            if (!noOk) {
                identityErrors.add("截图中的学号「" + result.getStudentNo() + "」与当前账号不一致");
            }
        }
        if (!nameOk || !noOk) {
            return null;
        }
        if (nameReadable && noReadable) {
            return "姓名、学号核对通过";
        }
        return nameReadable ? "姓名核对通过（学号未识别）" : "学号核对通过（姓名未识别）";
    }

    /** 九类分数归一到 1~9（缺失=0），并校验非负/是否有识别结果。 */
    private Map<Integer, BigDecimal> normalizeScores(List<PuVisionResult.Category> categories,
                                                     BigDecimal total, List<String> errors) {
        Map<Integer, BigDecimal> scores = new LinkedHashMap<>();
        for (int category = 1; category <= 9; category++) {
            scores.put(category, BigDecimal.ZERO);
        }
        if (categories == null || categories.isEmpty()) {
            // 0 分截图可能没有类别分值，此时按全 0 入库；非 0 总分缺失类别仍视为识别不完整
            if (total == null || total.compareTo(BigDecimal.ZERO) > 0) {
                errors.add("未能识别 9 类 PU 分数，请上传清晰完整的截图");
            }
            return scores;
        }
        boolean negative = false;
        for (PuVisionResult.Category item : categories) {
            if (item.getCategory() == null || item.getScore() == null) {
                continue;
            }
            if (item.getScore().compareTo(BigDecimal.ZERO) < 0) {
                negative = true;
                continue;
            }
            scores.put(item.getCategory(), item.getScore());
        }
        if (negative) {
            errors.add("截图中的类别分数存在负数，请核对后重新上传");
        }
        return scores;
    }

    /** 识别失败落库（保留已识别字段与 AI 原文，便于教师/管理员排查）。 */
    private void failWith(PuImport record, List<String> errors, PuVisionResult result,
                          String raw, int identityStatus, String identityMessage) {
        String message = truncate(String.join("；", errors), 500);
        PuImport patch = new PuImport();
        patch.setId(record.getId());
        if (result != null) {
            patch.setTotalPu(result.getTotalScore());
            patch.setDetectedYear(PuVisionPrompt.normalizeYear(result.getAcademicYear()));
            patch.setDetectedName(result.getStudentName());
            patch.setDetectedNo(result.getStudentNo());
        }
        patch.setIdentityStatus(identityStatus);
        patch.setIdentityMessage(truncate(identityMessage, 255));
        patch.setRawResult(truncate(raw, RAW_RESULT_MAX));
        patch.setErrorMessage(message);
        importMapper.failRecognition(patch);
        log.info("PU 截图识别未通过: importId={} reason={}", record.getId(), message);
    }

    // ==================== 投递与恢复 ====================

    private void dispatch(Long importId) {
        try {
            puImportExecutor.execute(() -> recognize(importId));
        } catch (RejectedExecutionException e) {
            log.warn("PU 识别线程池已满，任务标记失败: importId={}", importId);
            importMapper.failPending(importId, "识别服务繁忙，请稍后重新上传");
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "PU 识别服务繁忙，请稍后重试");
        }
    }

    /**
     * 启动恢复：
     *  - 进程重启会把「识别中」定格，先退回待识别；
     *  - 再补投所有仍为「待识别」的任务（insert 成功但投递前宕机的场景）。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void recoverAfterStartup() {
        int released = importMapper.releaseStuckTasks();
        List<Long> pending = importMapper.findIdsByStatus(PuImportStatus.PENDING, RECOVERY_LIMIT);
        if (released > 0 || !pending.isEmpty()) {
            log.info("PU 识别启动恢复: 重置识别中 {} 条, 补投待识别 {} 条", released, pending.size());
        }
        for (Long id : pending) {
            try {
                puImportExecutor.execute(() -> recognize(id));
            } catch (RejectedExecutionException e) {
                log.warn("PU 启动恢复投递失败: importId={}", id);
            }
        }
    }

    // ==================== 数据范围 ====================

    /** 列表数据范围：admin 全量 / 院长书记本院 / 辅导员本班（与其他模块同一口径）。 */
    private void applyScope(PuImportQuery query) {
        query.setCollegeId(null);
        query.setClassIds(null);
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
        throw new BusinessException(ErrorCode.FORBIDDEN, "无权查看 PU 识别审核列表");
    }

    /** 单条越权校验：审核动作必须落在自己的数据范围内（防 ID 探测）。 */
    private void assertReviewScope(Long studentId) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) {
            return;
        }
        StuStudent student = stuStudentService.findByIdAny(studentId);
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在");
        }
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            EduClassVO clazz = student.getClassId() == null ? null : eduClassService.findById(student.getClassId());
            if (me == null || me.getCollegeId() == null || clazz == null
                    || !me.getCollegeId().equals(clazz.getCollegeId())) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "无权审核该学生的 PU 记录");
            }
            return;
        }
        if (roles.contains("counselor")) {
            List<Long> classIds = eduClassService.findClassIdsOrNone(userId);
            if (student.getClassId() == null || !classIds.contains(student.getClassId())) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "无权审核该学生的 PU 记录");
            }
            return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, "无权审核该学生的 PU 记录");
    }

    // ==================== 出参组装 ====================

    /** 上传接口内部使用：刚插入的记录一定属于当前学生，不再重复鉴权。 */
    private PuImportVO detailOf(Long id) {
        PuImportVO vo = importMapper.findVOById(id);
        if (vo == null) {
            throw new BusinessException(ErrorCode.ERROR, "记录写入失败");
        }
        attachCategories(List.of(vo));
        return vo;
    }

    /** 批量补分类明细与状态文案，避免 N+1。 */
    private void attachCategories(List<PuImportVO> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        records.forEach(this::fillStatusText);
        List<Long> ids = records.stream().map(PuImportVO::getId).toList();
        Map<Long, List<PuImportCategory>> grouped = new HashMap<>();
        for (PuImportCategory row : categoryMapper.findByImportIds(ids)) {
            grouped.computeIfAbsent(row.getImportId(), key -> new ArrayList<>()).add(row);
        }
        for (PuImportVO record : records) {
            List<PuImportCategoryVO> categories = new ArrayList<>();
            for (PuImportCategory row : grouped.getOrDefault(record.getId(), List.of())) {
                PuImportCategoryVO vo = new PuImportCategoryVO();
                vo.setPuCategory(row.getPuCategory());
                vo.setCategoryName(row.getCategoryName());
                vo.setPuScore(row.getPuScore());
                vo.setDimensionCode(row.getDimensionCode());
                AssessDimensionCode dimension = AssessDimensionCode.of(row.getDimensionCode());
                vo.setDimensionLetter(dimension == null ? "" : dimension.getLetter());
                vo.setDimensionName(dimension == null ? "不计入五维" : dimension.getName());
                categories.add(vo);
            }
            record.setCategories(categories);
        }
    }

    private void fillStatusText(PuImportVO vo) {
        vo.setStatusText(PuImportStatus.textOf(vo.getStatus()));
    }

    private void normalizePage(PuImportQuery query) {
        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1
                ? 10 : Math.min(query.getPageSize(), 50);
        query.setOffset((long) (pageNum - 1) * pageSize);
        query.setPageSize(pageSize);
    }

    // ==================== 工具 ====================

    private static String extensionOf(String originalName) {
        if (originalName == null) {
            return "";
        }
        String name = originalName.replace('\\', '/');
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        return text.isEmpty() ? null : text;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() > max ? value.substring(0, max) : value;
    }

    private static String plain(BigDecimal value) {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }
}