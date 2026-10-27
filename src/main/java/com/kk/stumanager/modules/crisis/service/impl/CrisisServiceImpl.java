package com.kk.stumanager.modules.crisis.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.crisis.dto.CrisisActionCreate;
import com.kk.stumanager.modules.crisis.dto.CrisisAttachmentInput;
import com.kk.stumanager.modules.crisis.dto.CrisisFinishCreate;
import com.kk.stumanager.modules.crisis.dto.CrisisIncidentCreate;
import com.kk.stumanager.modules.crisis.dto.CrisisIncidentQuery;
import com.kk.stumanager.modules.crisis.dto.CrisisSummaryCreate;
import com.kk.stumanager.modules.crisis.entity.CrisisAction;
import com.kk.stumanager.modules.crisis.entity.CrisisAttachment;
import com.kk.stumanager.modules.crisis.entity.CrisisIncident;
import com.kk.stumanager.modules.crisis.entity.CrisisLevel;
import com.kk.stumanager.modules.crisis.entity.CrisisStatus;
import com.kk.stumanager.modules.crisis.entity.CrisisSummary;
import com.kk.stumanager.modules.crisis.entity.CrisisType;
import com.kk.stumanager.modules.crisis.mapper.CrisisActionMapper;
import com.kk.stumanager.modules.crisis.mapper.CrisisIncidentMapper;
import com.kk.stumanager.modules.crisis.mapper.CrisisSummaryMapper;
import com.kk.stumanager.modules.crisis.service.CrisisService;
import com.kk.stumanager.modules.crisis.vo.CrisisActionVO;
import com.kk.stumanager.modules.crisis.vo.CrisisIncidentDetailVO;
import com.kk.stumanager.modules.crisis.vo.CrisisIncidentVO;
import com.kk.stumanager.modules.crisis.vo.CrisisStatsItemVO;
import com.kk.stumanager.modules.crisis.vo.CrisisStatsVO;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 危机处理业务实现（第 26 课 · 事件类模块）。
 *
 * 【本课核心一：上报即存 + 分级即时通知】（incidentReport）
 *   ① 事件编号自动生成：CJ + 日期 + 3 位流水（业务编号与主键分离）；
 *   ② 落库即"待处置"，没有草稿态；
 *   ③ 等级 ≥ 重大 → 立即站内通知书记 + 管理员（用 LinkedHashSet 去重，一人多角色只发一条）。
 *
 * 【本课核心二：处置时间线】（actionAdd / incidentFinish / summarySubmit）
 *   添加处置记录时若事件还是"待处置"，自动推进到"处置中"——
 *   **状态跟着事实走，而不是让人手动点两次**（少一步操作 = 少一次忘记）。
 *
 * 【数据范围铁律】学生角色对危机模块完全不可见：Service 的范围兜底把范围设成
 * 不可能匹配的值（collegeId=-1 / classIds=[-1]），Controller 层也没有给学生任何权限点——
 * 双保险。
 */
@Slf4j
@Service
public class CrisisServiceImpl implements CrisisService {

    private static final int MAX_ATTACHMENTS = 10;
    private static final int MAX_FILE_URL_LENGTH = 500;
    private static final int MAX_FILE_NAME_LENGTH = 200;

    private final CrisisIncidentMapper crisisIncidentMapper;
    private final CrisisActionMapper crisisActionMapper;
    private final CrisisSummaryMapper crisisSummaryMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysUserService sysUserService;
    private final SysMessageService sysMessageService;

    public CrisisServiceImpl(CrisisIncidentMapper crisisIncidentMapper,
                             CrisisActionMapper crisisActionMapper,
                             CrisisSummaryMapper crisisSummaryMapper,
                             StuStudentService stuStudentService,
                             EduClassService eduClassService,
                             SysUserService sysUserService,
                             SysMessageService sysMessageService) {
        this.crisisIncidentMapper = crisisIncidentMapper;
        this.crisisActionMapper = crisisActionMapper;
        this.crisisSummaryMapper = crisisSummaryMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
        this.sysMessageService = sysMessageService;
    }

    // ============================================================
    // 方法 1：incidentPage —— 事件分页（数据范围）
    // ============================================================
    @Override
    public PageResult<CrisisIncidentVO> incidentPage(CrisisIncidentQuery query) {

        // ── ① 分页兜底 + 偏移量 ────────────────────────────────────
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

        // ── ② 数据范围 ────────────────────────────────────────────
        applyScope(query);

        // ── ③ 总数 + 当前页 + 文案翻译 ─────────────────────────────
        long total = crisisIncidentMapper.findCountByQuery(query);
        List<CrisisIncidentVO> records = crisisIncidentMapper.findByQuery(query).stream()
                .map(vo -> {
                    vo.setIncidentTypeText(typeText(vo.getIncidentType()));
                    vo.setIncidentLevelText(levelText(vo.getIncidentLevel()));
                    vo.setStatusText(statusText(vo.getStatus()));
                    return vo;
                }).toList();
        return new PageResult<>(total, records);
    }

    // ============================================================
    // 方法 2：incidentDetail —— 事件详情（含时间线 + 总结）
    // ============================================================
    @Override
    public CrisisIncidentDetailVO incidentDetail(Long id) {

        // ── ① 存在性 + 数据范围复核（详情也要过范围，不能只靠列表过滤）──
        CrisisIncident incident = crisisIncidentMapper.findById(id);
        if (incident == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "事件不存在: id=" + id);
        }
        assertInScope(StpUtil.getLoginIdAsLong(), incident);

        // ── ② 主表详情 + 文案翻译 ─────────────────────────────────
        CrisisIncidentDetailVO vo = crisisIncidentMapper.findDetailById(id);
        vo.setIncidentTypeText(typeText(vo.getIncidentType()));
        vo.setIncidentLevelText(levelText(vo.getIncidentLevel()));
        vo.setStatusText(statusText(vo.getStatus()));

        // ── ③ 处置时间线（按时间正序）+ 总结复盘（未复盘为 null）────
        vo.setActions(crisisActionMapper.findByIncidentId(id));
        vo.setSummary(crisisSummaryMapper.findByIncidentId(id));

        // ── ④ 涉及学生（姓名/学号/班级/学院，不暴露内部 ID）──────────
        List<Long> involveIds = parseStudentIds(incident.getInvolveStudentIds());
        vo.setInvolveStudents(involveIds.isEmpty()
                ? List.of()
                : crisisIncidentMapper.findInvolvedStudents(involveIds));

        // ── ⑤ 上报附件（无附件时为空数组）────────────────────────────
        vo.setAttachments(crisisIncidentMapper.findAttachmentsByIncidentId(id));
        return vo;
    }

    // ============================================================
    // 方法 3：incidentReport —— ★上报即存 + 分级即时通知
    // ============================================================
    @Override
    @Transactional
    public Long incidentReport(CrisisIncidentCreate dto) {

        // ── ① 角色闸：辅导员上报本班；dean 恒放行；secretary 无上报权限（菜单口径）──
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor"), "事件上报由辅导员操作");

        // ── ② 涉及学生（必填）：逐个复核范围，并由学生绑定事件所属学院 ──
        // 产品口径：不再单独选择「主责学生」，事件归属学院完全由涉及学生决定。
        List<Long> involveStudentIds = parseStudentIds(dto.getInvolveStudentIds());
        if (involveStudentIds.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请至少选择一名涉及学生");
        }
        CrisisIncident incident = new CrisisIncident();
        Long boundClassId = null;
        Long boundCollegeId = null;
        for (Long studentId : involveStudentIds) {
            StuStudent student = stuStudentService.findByIdAny(studentId);
            if (student == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "涉及学生不存在，请重新选择");
            }
            // 写路径范围复核：辅导员只能报本班学生；dean 本院
            assertStudentInScope(userId, student.getUserId(), student.getClassId());
            if (student.getClassId() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "涉及学生未分班，无法绑定学院");
            }
            EduClassVO clazz = eduClassService.findById(student.getClassId());
            Long collegeId = clazz != null ? clazz.getCollegeId() : null;
            if (collegeId == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "涉及学生未归属学院，无法绑定");
            }
            if (boundCollegeId == null) {
                boundCollegeId = collegeId;
                boundClassId = student.getClassId();
            } else if (!boundCollegeId.equals(collegeId)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "涉及学生必须属于同一学院");
            }
        }
        incident.setClassId(boundClassId);
        incident.setCollegeId(boundCollegeId);
        String involveIdsText = involveStudentIds.stream().map(String::valueOf)
                .collect(java.util.stream.Collectors.joining(","));

        // ── ③ 事件编号前缀：CJ + 日期 + 3 位流水（业务编号与主键分离）──
        String prefix = "CJ" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);

        // ── ④ 组装落库（状态由 SQL 写死 0 待处置；上报即存，无草稿）───
        incident.setIncidentType(dto.getIncidentType());
        incident.setIncidentLevel(dto.getIncidentLevel());
        incident.setTitle(dto.getTitle());
        incident.setOccurTime(dto.getOccurTime());
        incident.setLocation(dto.getLocation());
        incident.setDescription(dto.getDescription());
        incident.setInvolveStudentIds(involveIdsText);
        incident.setReporterId(userId);
        incident.setReportTime(LocalDateTime.now());
        incident.setCreateTime(LocalDateTime.now());

        // 编号 count+1 非原子：并发上报可能撞 uk_incident_no，重新 count 后重试（最多 3 次），
        // 仍冲突则 400 让用户重试，避免把唯一键冲突当 500 抛给前端。
        for (int attempt = 1; ; attempt++) {
            long todayCount = crisisIncidentMapper.countByNoPrefix(prefix);
            incident.setIncidentNo(prefix + String.format("%03d", todayCount + 1));
            try {
                crisisIncidentMapper.insert(incident);
                break;
            } catch (DuplicateKeyException e) {
                if (attempt > 3) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "编号生成冲突，请重试");
                }
                log.warn("事件编号[{}]冲突，第 {} 次重试", incident.getIncidentNo(), attempt);
            }
        }
        log.info("用户[{}] 上报危机事件[{}] 编号={} 等级={}", userId, incident.getId(),
                incident.getIncidentNo(), levelText(dto.getIncidentLevel()));

        // ── ⑤ 附件：文件本体已由 /file/upload 落盘，这里只存元数据 ────
        saveAttachments(incident.getId(), dto.getAttachments());

        // ── ⑥ 重大及以上：即时通知书记 + 管理员（去重后逐人发）────────
        // 【知识点】"通知谁"是业务规则（等级驱动），"怎么发"是系统能力（SysMessageService）。
        // 用 LinkedHashSet 去重：一个人可能同时是书记和管理员，不能收到两条同样的消息。
        CrisisLevel level = CrisisLevel.of(dto.getIncidentLevel());
        if (level.isMajor()) {
            Set<Long> receivers = new LinkedHashSet<>();
            receivers.addAll(sysUserService.findUserIdsByRoleCode("secretary"));
            receivers.addAll(sysUserService.findUserIdsByRoleCode("admin"));
            String title = "【危机事件】" + level.getText() + "级事件上报";
            String content = incident.getIncidentNo() + " " + dto.getTitle()
                    + "（类型：" + typeText(dto.getIncidentType()) + "，发生时间：" + dto.getOccurTime() + "）";
            for (Long receiver : receivers) {
                sysMessageService.sendMessage(receiver, title, content);
            }
            log.info("危机事件[{}] 等级[{}]，已通知 {} 名书记/管理员",
                    incident.getIncidentNo(), level.getText(), receivers.size());
        }
        return incident.getId();
    }

    // ============================================================
    // 方法 4：actionAdd —— 添加处置记录（待处置 → 处置中 自动流转）
    // ============================================================
    @Override
    @Transactional
    public Long actionAdd(CrisisActionCreate dto) {

        // ── ① 角色闸：辅导员/书记（dean 恒放行）────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "处置记录由辅导员/书记录入");

        // ── ② 事件存在 + 数据范围复核（FOR UPDATE 锁行，防校验后被并发处置）──
        CrisisIncident incident = crisisIncidentMapper.findByIdForUpdate(dto.getIncidentId());
        if (incident == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "事件不存在: id=" + dto.getIncidentId());
        }
        assertInScope(userId, incident);

        // ── ③ 状态闸：只有待处置/处置中能追加记录 ───────────────────
        // 已处置/已复盘的记录属于"历史定稿"，再追加会让时间线与结论对不上
        CrisisStatus current = CrisisStatus.of(incident.getStatus());
        if (current != CrisisStatus.PENDING && current != CrisisStatus.HANDLING) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "事件已" + current.getText() + "，不能再追加处置记录");
        }

        // ── ④ 落库（executor 取登录人，不信前端）────────────────────
        CrisisAction action = new CrisisAction();
        action.setIncidentId(dto.getIncidentId());
        action.setActionTime(dto.getActionTime());
        action.setMeasure(dto.getMeasure());
        action.setExecutorId(userId);
        action.setEffect(dto.getEffect());
        action.setCreateTime(LocalDateTime.now());
        crisisActionMapper.insert(action);

        // ── ⑤ 首次处置：状态自动推进 待处置 → 处置中 ────────────────
        // 【知识点】状态跟着事实走：有人开始处置了，状态就该变，别让用户再点一次"开始处置"。
        if (current == CrisisStatus.PENDING) {
            // 已持行锁仍走 CAS：0 行说明状态被并发改走，拒绝静默覆盖
            if (crisisIncidentMapper.updateStatusIf(dto.getIncidentId(),
                    CrisisStatus.PENDING.getCode(), CrisisStatus.HANDLING.getCode()) == 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "该事件已被处理，请刷新后重试");
            }
        }
        return action.getId();
    }

    // ============================================================
    // 方法 5：incidentFinish —— 标记已处置（处置中 → 已处置）
    // ============================================================
    @Override
    @Transactional
    public void incidentFinish(Long id, CrisisFinishCreate dto) {

        // ── ① 角色闸 ──────────────────────────────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "处置流转由辅导员/书记操作");

        // ── ② 存在性 + 范围 + 状态机 ──────────────────────────────
        CrisisIncident incident = crisisIncidentMapper.findById(id);
        if (incident == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "事件不存在: id=" + id);
        }
        assertInScope(userId, incident);
        CrisisStatus current = CrisisStatus.of(incident.getStatus());
        if (!current.canTransitTo(CrisisStatus.HANDLED)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "只有处置中的事件可以标记已处置（当前：" + current.getText() + "）");
        }

        // ── ③ 状态 + 结论一条 UPDATE 写入（第 36 课：带 status=1 前置条件做 CAS）──
        if (crisisIncidentMapper.updateHandled(id, dto.getConclusion()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该事件已被处置，请刷新后重试");
        }
        log.info("用户[{}] 事件[{}] 标记已处置", userId, id);
    }

    // ============================================================
    // 方法 6：summarySubmit —— 提交总结复盘（已处置 → 已复盘）
    // ============================================================
    @Override
    @Transactional
    public Long summarySubmit(CrisisSummaryCreate dto) {

        // ── ① 角色闸：总结复盘（dean/secretary；菜单 75 口径）──────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("secretary"), "总结复盘由书记/院长操作");

        // ── ② 事件存在 + 范围 + 状态闸（已处置或已复盘都可写总结）────
        // 【知识点】复盘文档是"可反复修改"的：第一次提交把事件推进到"已复盘"，
        // 之后再次提交是**修改复盘内容**（覆盖），不能因为已到终态就拒绝——
        // 所以状态闸放行 HANDLED 与 REVIEWED 两种，只有"还没处置完"才拦。
        CrisisIncident incident = crisisIncidentMapper.findById(dto.getIncidentId());
        if (incident == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "事件不存在: id=" + dto.getIncidentId());
        }
        assertInScope(userId, incident);
        CrisisStatus current = CrisisStatus.of(incident.getStatus());
        if (current != CrisisStatus.HANDLED && current != CrisisStatus.REVIEWED) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "只有已处置的事件可以复盘（当前：" + current.getText() + "）");
        }

        // ── ③ upsert：一对一关系，有则覆盖、无则新建 ────────────────
        CrisisSummary summary = new CrisisSummary();
        summary.setIncidentId(dto.getIncidentId());
        summary.setCauseAnalysis(dto.getCauseAnalysis());
        summary.setHandlingProcess(dto.getHandlingProcess());
        summary.setLesson(dto.getLesson());
        summary.setImprovement(dto.getImprovement());
        summary.setSummaryBy(userId);
        summary.setSummaryTime(LocalDateTime.now());
        CrisisSummary exist = crisisSummaryMapper.findEntityByIncidentId(dto.getIncidentId());
        if (exist != null) {
            crisisSummaryMapper.update(summary);
            summary.setId(exist.getId());
        } else {
            summary.setCreateTime(LocalDateTime.now());
            crisisSummaryMapper.insert(summary);
        }

        // ── ④ 事件推进到终态：已复盘（已是终态则只改总结，不再重复流转）──
        if (current == CrisisStatus.HANDLED) {
            if (crisisIncidentMapper.updateStatusIf(dto.getIncidentId(),
                    CrisisStatus.HANDLED.getCode(), CrisisStatus.REVIEWED.getCode()) == 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "该事件已被处理，请刷新后重试");
            }
        }
        log.info("用户[{}] 事件[{}] 复盘完成 summaryId={}", userId, dto.getIncidentId(), summary.getId());
        return summary.getId();
    }

    // ============================================================
    // 方法 7：actionTimeline —— 处置时间线
    // ============================================================
    @Override
    public List<CrisisActionVO> actionTimeline(Long incidentId) {

        // ── ① 事件存在 + 范围复核（时间线也属于敏感数据）─────────────
        CrisisIncident incident = crisisIncidentMapper.findById(incidentId);
        if (incident == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "事件不存在: id=" + incidentId);
        }
        assertInScope(StpUtil.getLoginIdAsLong(), incident);

        // ── ② 按时间正序返回（前端 el-timeline 直接渲染）────────────
        return crisisActionMapper.findByIncidentId(incidentId);
    }

    // ============================================================
    // 方法 8：stats —— 分级分类统计
    // ============================================================
    @Override
    public CrisisStatsVO stats(CrisisIncidentQuery query) {

        // ── ① 角色闸 + 数据范围（统计口径必须与列表一致，否则"看得到列表看不到统计"）──
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "secretary"), "统计由辅导员/书记/院长查看");
        applyScope(query);

        // ── ② 总数 + 三个维度分组 ─────────────────────────────────
        CrisisStatsVO vo = new CrisisStatsVO();
        vo.setTotal(crisisIncidentMapper.findCountByQuery(query));

        // 类型/等级分组的 name 由枚举翻译（SQL 只返回 code，展示文案留在 Java 侧）
        List<CrisisStatsItemVO> byType = crisisIncidentMapper.countGroupByType(query);
        byType.forEach(item -> item.setName(typeText(parseInt(item.getCode()))));
        vo.setByType(byType);

        List<CrisisStatsItemVO> byLevel = crisisIncidentMapper.countGroupByLevel(query);
        byLevel.forEach(item -> item.setName(levelText(parseInt(item.getCode()))));
        vo.setByLevel(byLevel);

        // 学院分组的 name 由 SQL JOIN 带出
        vo.setByCollege(crisisIncidentMapper.countGroupByCollege(query));
        return vo;
    }

    // ============================================================
    // 私有助手（第七轮出现的同构零件）
    // ============================================================

    /** 保存上报附件：只存元数据，地址白名单与文件名消毒与公告附件同口径。 */
    private void saveAttachments(Long incidentId, List<CrisisAttachmentInput> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            return;
        }
        if (inputs.size() > MAX_ATTACHMENTS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "最多上传 " + MAX_ATTACHMENTS + " 个附件");
        }
        List<CrisisAttachment> items = new ArrayList<>();
        Set<String> seenUrls = new HashSet<>();
        for (CrisisAttachmentInput input : inputs) {
            if (input == null) {
                continue;
            }
            String url = input.getUrl() == null ? "" : input.getUrl().trim();
            if (!isAllowedFileUrl(url)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "附件地址不合法，请重新上传");
            }
            if (!seenUrls.add(url)) {
                continue;   // 同一文件重复提交只保留一份
            }
            CrisisAttachment item = new CrisisAttachment();
            item.setFileName(attachmentName(input.getName(), url));
            item.setFileUrl(url);
            item.setFileSize(input.getSize() == null || input.getSize() < 0 ? 0L : input.getSize());
            item.setSortNo(items.size());
            items.add(item);
        }
        if (!items.isEmpty()) {
            crisisIncidentMapper.batchInsertAttachments(incidentId, items);
        }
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

    /** 逗号分隔的学生档案 ID → 去重后的 ID 列表；格式不合法直接 400 */
    private List<Long> parseStudentIds(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        for (String part : raw.split(",")) {
            String value = part.trim();
            if (value.isEmpty()) continue;
            try {
                ids.add(Long.valueOf(value));
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "涉及学生格式不正确，请重新选择");
            }
        }
        return ids.stream().distinct().toList();
    }

    /** 多角色闸：admin/dean 恒放行；命中任一角色即放行 */
    private void requireAnyRole(Long userId, List<String> roleCodes, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin") || roles.contains("dean")) return;   // admin = 系统最高权限
        for (String roleCode : roleCodes) {
            if (roles.contains(roleCode)) return;
        }
        throw new BusinessException(ErrorCode.FORBIDDEN, message);
    }

    /** 写路径数据范围复核：dean/书记本院、辅导员本班、学生本人（仅用于"上报涉及的学生"） */
    private void assertStudentInScope(Long userId, Long studentUserId, Long classId) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && classId != null) {
                EduClassVO clazz = eduClassService.findById(classId);
                if (clazz != null && me.getCollegeId().equals(clazz.getCollegeId())) return;
            }
        }
        if (roles.contains("counselor")) {
            if (classId != null && classScopeOrNone(userId).contains(classId)) return;
        }
        if (studentUserId != null && studentUserId.equals(userId)) return;
        throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作该学生");
    }

    /** 读/写路径数据范围复核：某事件是否在当前用户范围内（详情/时间线/流转都要过） */
    private void assertInScope(Long userId, CrisisIncident incident) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && me.getCollegeId().equals(incident.getCollegeId())) return;
            // 跨院与"不存在"同口径 404（防探测）；角色不足才是 403（requireAnyRole 层）
            throw new BusinessException(ErrorCode.NOT_FOUND, "事件不存在: id=" + incident.getId());
        }
        if (roles.contains("counselor")) {
            if (incident.getClassId() != null && classScopeOrNone(userId).contains(incident.getClassId())) return;
            // 跨班与"不存在"同口径 404
            throw new BusinessException(ErrorCode.NOT_FOUND, "事件不存在: id=" + incident.getId());
        }
        // 学生及其他无权限角色：与"不存在"同口径 404（角色闸在 requireAnyRole，那里才 403）
        throw new BusinessException(ErrorCode.NOT_FOUND, "事件不存在: id=" + incident.getId());
    }

    /** 读路径数据范围：dean/书记本院、辅导员本班、其他角色空范围（恒查不到） */
    private void applyScope(CrisisIncidentQuery query) {
        Long userId = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            query.setCollegeId(me.getCollegeId() != null ? me.getCollegeId() : -1L);
            return;
        }
        if (roles.contains("counselor")) {
            query.setClassIds(classScopeOrNone(userId));
            return;
        }
        // 学生等无权限角色：两个范围都置不可能匹配的值（空范围 ≠ 全范围，踩坑 #22/#28）
        query.setCollegeId(-1L);
        query.setClassIds(List.of(-1L));
    }

    /**
     * 辅导员班级范围：没带班时返回 [-1]（恒不匹配），**不能返回空列表**。
     * XML 里 `<if test="classIds.size() > 0">` 遇空列表会跳过整段过滤（踩坑 #28）。
     */
    private List<Long> classScopeOrNone(Long userId) {
        // 第 36 课：实现收敛到 EduClassService.findClassIdsOrNone（7 个模块曾各抄一份，已出现行为漂移）
        return eduClassService.findClassIdsOrNone(userId);
    }

    /** 统计 code 字符串 → int（GROUP BY 返回的是字符串，空值兜底 0） */
    private int parseInt(String code) {
        try {
            return code == null ? 0 : Integer.parseInt(code);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 类型文案（未知码兜底，列表展示不能因为脏数据整体 500） */
    private String typeText(Integer code) {
        if (code == null) return "";
        try {
            return CrisisType.of(code).getText();
        } catch (IllegalArgumentException e) {
            return "未知";
        }
    }

    /** 等级文案 */
    private String levelText(Integer code) {
        if (code == null) return "";
        try {
            return CrisisLevel.of(code).getText();
        } catch (IllegalArgumentException e) {
            return "未知";
        }
    }

    /** 状态文案 */
    private String statusText(Integer code) {
        if (code == null) return "";
        try {
            return CrisisStatus.of(code).getText();
        } catch (IllegalArgumentException e) {
            return "未知";
        }
    }
}
