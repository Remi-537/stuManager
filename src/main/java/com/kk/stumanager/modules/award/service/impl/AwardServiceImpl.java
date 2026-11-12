package com.kk.stumanager.modules.award.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.activity.entity.ActCategory;
import com.kk.stumanager.modules.activity.service.ActivityPuService;
import com.kk.stumanager.modules.activity.service.ActivityService;
import com.kk.stumanager.modules.aid.service.AidService;
import com.kk.stumanager.modules.assess.service.AssessService;
import com.kk.stumanager.modules.assess.vo.AssessScoreVO;
import com.kk.stumanager.modules.award.dto.AwardApplicationCreate;
import com.kk.stumanager.modules.award.dto.AwardApplicationQuery;
import com.kk.stumanager.modules.award.dto.AwardItemCreate;
import com.kk.stumanager.modules.award.dto.AwardItemQuery;
import com.kk.stumanager.modules.award.dto.AwardReviewCreate;
import com.kk.stumanager.modules.award.entity.AwardApplication;
import com.kk.stumanager.modules.award.entity.AwardApplicationStatus;
import com.kk.stumanager.modules.award.entity.AwardItem;
import com.kk.stumanager.modules.award.entity.AwardItemStatus;
import com.kk.stumanager.modules.award.entity.AwardReview;
import com.kk.stumanager.modules.award.mapper.AwardApplicationMapper;
import com.kk.stumanager.modules.award.mapper.AwardItemMapper;
import com.kk.stumanager.modules.award.mapper.AwardReviewMapper;
import com.kk.stumanager.modules.award.service.AwardService;
import com.kk.stumanager.modules.award.vo.AwardApplicationVO;
import com.kk.stumanager.modules.award.vo.AwardEligibilityLineVO;
import com.kk.stumanager.modules.award.vo.AwardEligibilityVO;
import com.kk.stumanager.modules.award.vo.AwardItemVO;
import com.kk.stumanager.modules.disc.service.DiscService;
import com.kk.stumanager.modules.org.entity.OrgMemberRole;
import com.kk.stumanager.modules.org.service.OrgService;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 评奖评优实现：院级奖项、6 条资格线、两级审核（二级权限点可配置）。 */
@Slf4j
@Service
public class AwardServiceImpl implements AwardService {

    private static final long EMPTY_SCOPE = -1L;

    private final AwardItemMapper itemMapper;
    private final AwardApplicationMapper applicationMapper;
    private final AwardReviewMapper reviewMapper;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysUserService sysUserService;
    private final SysMessageService sysMessageService;
    private final ActivityPuService activityPuService;
    private final ActivityService activityService;
    private final AssessService assessService;
    private final AidService aidService;
    private final DiscService discService;
    private final OrgService orgService;

    public AwardServiceImpl(AwardItemMapper itemMapper,
                            AwardApplicationMapper applicationMapper,
                            AwardReviewMapper reviewMapper,
                            StuStudentService stuStudentService,
                            EduClassService eduClassService,
                            SysUserService sysUserService,
                            SysMessageService sysMessageService,
                            ActivityPuService activityPuService,
                            ActivityService activityService,
                            AssessService assessService,
                            AidService aidService,
                            DiscService discService,
                            OrgService orgService) {
        this.itemMapper = itemMapper;
        this.applicationMapper = applicationMapper;
        this.reviewMapper = reviewMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
        this.sysMessageService = sysMessageService;
        this.activityPuService = activityPuService;
        this.activityService = activityService;
        this.assessService = assessService;
        this.aidService = aidService;
        this.discService = discService;
        this.orgService = orgService;
    }

    // =======================================================================
    // 奖项管理（教师）
    // =======================================================================

    @Override
    public PageResult<AwardItemVO> itemPage(AwardItemQuery query) {
        applyItemScope(query);
        normalizePage(query);
        long total = itemMapper.countPage(query);
        List<AwardItemVO> records = itemMapper.findPage(query);
        records.forEach(this::fillItemTexts);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public Long createItem(AwardItemCreate dto) {
        requireItemManage();
        Long uid = StpUtil.getLoginIdAsLong();
        Long collegeId = resolveItemCollege(dto.getCollegeId());
        validateItemTimes(dto);

        AwardItem item = new AwardItem();
        copyItemFields(item, dto);
        item.setCollegeId(collegeId);
        item.setPublisherId(uid);
        item.setStatus(AwardItemStatus.DRAFT.getCode());
        itemMapper.insert(item);
        return item.getId();
    }

    @Override
    @Transactional
    public void updateItem(Long id, AwardItemCreate dto) {
        requireItemManage();
        AwardItem item = requireItem(id);
        assertItemScope(item);
        if (AwardItemStatus.of(item.getStatus()) != AwardItemStatus.DRAFT) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有草稿奖项可以编辑");
        }
        validateItemTimes(dto);
        copyItemFields(item, dto);
        itemMapper.update(item);
    }

    @Override
    @Transactional
    public void publishItem(Long id) {
        requireItemManage();
        AwardItem item = requireItem(id);
        assertItemScope(item);
        if (AwardItemStatus.of(item.getStatus()) != AwardItemStatus.DRAFT) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有草稿奖项可以发布");
        }
        if (item.getApplyEnd().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "申报截止时间已过，请先编辑申报窗口");
        }
        transitItem(item, AwardItemStatus.APPLYING);
    }

    @Override
    @Transactional
    public void startReview(Long id) {
        requireItemManage();
        AwardItem item = requireItem(id);
        assertItemScope(item);
        transitItem(item, AwardItemStatus.REVIEWING);
    }

    @Override
    @Transactional
    public void finishItem(Long id) {
        requireItemManage();
        AwardItem item = requireItem(id);
        assertItemScope(item);
        transitItem(item, AwardItemStatus.FINISHED);
    }

    @Override
    @Transactional
    public void cancelItem(Long id) {
        requireItemManage();
        AwardItem item = requireItem(id);
        assertItemScope(item);
        transitItem(item, AwardItemStatus.CANCELED);
    }

    @Override
    @Transactional
    public void deleteItem(Long id) {
        requireItemManage();
        AwardItem item = requireItem(id);
        assertItemScope(item);
        if (itemMapper.softDelete(id) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有草稿奖项可以删除");
        }
    }

    // =======================================================================
    // 学生：可申报 / 资格自检 / 报名
    // =======================================================================

    @Override
    public List<AwardItemVO> eligibleList() {
        StuStudent student = requireStudent();
        Long collegeId = collegeIdOf(student);
        List<AwardItemVO> items = itemMapper.findApplyingByCollege(collegeId);
        List<AwardItemVO> result = new ArrayList<>(items.size());
        for (AwardItemVO vo : items) {
            fillItemTexts(vo);
            AwardItem item = requireItem(vo.getId());
            Eligibility eligibility = evaluate(item, student);
            vo.setEligible(eligibility.eligible);
            vo.setEligibilityHint(eligibility.eligible ? "可申报" : eligibility.firstFailText());
            vo.setApplied(false);
            AwardApplication existing = applicationMapper.findByItemAndStudent(item.getId(), student.getId());
            if (existing != null) {
                vo.setApplied(true);
                vo.setMyApplicationStatus(existing.getStatus());
                vo.setMyApplicationStatusText(AwardApplicationStatus.textOf(existing.getStatus()));
            }
            result.add(vo);
        }
        return result;
    }

    @Override
    public AwardEligibilityVO eligibility(Long itemId) {
        StuStudent student = requireStudent();
        AwardItem item = requireItem(itemId);
        if (!item.getCollegeId().equals(collegeIdOf(student))) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + itemId);
        }
        return toEligibilityVO(item, evaluate(item, student));
    }

    @Override
    @Transactional
    public Long apply(AwardApplicationCreate dto) {
        StuStudent student = requireStudent();
        AwardItem item = requireItem(dto.getItemId());
        if (!item.getCollegeId().equals(collegeIdOf(student))) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + item.getId());
        }

        AwardApplication existing = applicationMapper.findByItemAndStudent(item.getId(), student.getId());
        AwardApplicationStatus existingStatus = existing == null
                ? null : AwardApplicationStatus.of(existing.getStatus());
        boolean resubmit = existingStatus == AwardApplicationStatus.LEVEL1_REJECTED
                || existingStatus == AwardApplicationStatus.LEVEL2_REJECTED;

        if (existing != null && !resubmit) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "你已报名该奖项，请勿重复提交");
        }

        AwardItemStatus itemStatus = AwardItemStatus.of(item.getStatus());
        if (!resubmit) {
            if (itemStatus != AwardItemStatus.APPLYING) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "该奖项当前不在申报中");
            }
            LocalDateTime now = LocalDateTime.now();
            if (now.isBefore(item.getApplyStart()) || now.isAfter(item.getApplyEnd())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "不在申报时间内");
            }
        } else if (itemStatus != AwardItemStatus.APPLYING && itemStatus != AwardItemStatus.REVIEWING) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前奖项状态不允许重新提交");
        }

        Eligibility eligibility = evaluate(item, student);
        if (!eligibility.eligible) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "不满足申报资格：" + eligibility.firstFailText());
        }

        if (resubmit) {
            AwardApplication app = snapshot(item, student, dto.getApplyReason());
            app.setId(existing.getId());
            if (applicationMapper.resubmit(app) == 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请状态已变化，请刷新后重试");
            }
            return existing.getId();
        }

        AwardApplication app = snapshot(item, student, dto.getApplyReason());
        app.setStatus(AwardApplicationStatus.PENDING.getCode());
        applicationMapper.insert(app);
        return app.getId();
    }

    @Override
    public PageResult<AwardApplicationVO> myPage(AwardApplicationQuery query) {
        StuStudent student = requireStudent();
        query.setUserId(student.getUserId());
        query.setCollegeId(null);
        query.setClassIds(null);
        query.setDeleted(0);
        normalizePage(query);
        long total = applicationMapper.countPage(query);
        List<AwardApplicationVO> records = applicationMapper.findPage(query);
        records.forEach(this::fillApplicationTexts);
        return new PageResult<>(total, records);
    }

    // =======================================================================
    // 教师：审核列表 / 详情 / 审核
    // =======================================================================

    @Override
    public PageResult<AwardApplicationVO> applicationPage(AwardApplicationQuery query) {
        requireReviewer();
        applyApplicationScope(query);
        query.setDeleted(0);
        normalizePage(query);
        long total = applicationMapper.countPage(query);
        List<AwardApplicationVO> records = applicationMapper.findPage(query);
        records.forEach(this::fillApplicationTexts);
        return new PageResult<>(total, records);
    }

    @Override
    public AwardApplicationVO applicationDetail(Long id) {
        AwardApplicationVO vo = applicationMapper.findVOById(id);
        if (vo == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "报名记录不存在: id=" + id);
        }
        assertApplicationVisible(vo);
        fillApplicationTexts(vo);
        return vo;
    }

    @Override
    @Transactional
    public void review(AwardReviewCreate dto) {
        AwardApplication app = applicationMapper.findByIdAny(dto.getApplicationId());
        if (app == null || Integer.valueOf(1).equals(app.getDeleted())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "报名记录不存在: id=" + dto.getApplicationId());
        }
        AwardItem item = requireItem(app.getItemId());
        if (AwardItemStatus.of(item.getStatus()) != AwardItemStatus.REVIEWING) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "奖项尚未进入审核阶段");
        }
        AwardApplicationStatus status = AwardApplicationStatus.of(app.getStatus());
        Long reviewerId = StpUtil.getLoginIdAsLong();
        int level;
        AwardApplicationStatus target;

        if (status == AwardApplicationStatus.PENDING) {
            requirePermission("award:review:level1", "你没有一级审核权限");
            if (!isAdmin() && !roles().contains("counselor")) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "一级审核由辅导员执行");
            }
            assertReviewerScope(app, true);
            level = 1;
            target = dto.getResult() == 1
                    ? AwardApplicationStatus.LEVEL1_PASSED : AwardApplicationStatus.LEVEL1_REJECTED;
        } else if (status == AwardApplicationStatus.LEVEL1_PASSED) {
            // 二级审核：只校验权限点 + 本院范围，不硬编码角色，便于后续把权限授予任意教师
            requirePermission("award:review:level2", "你没有二级审核权限（请联系管理员配置）");
            assertReviewerScope(app, false);
            level = 2;
            if (dto.getResult() == 1) {
                int approved = applicationMapper.countApproved(item.getId());
                if (item.getQuota() != null && item.getQuota() > 0 && approved >= item.getQuota()) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST,
                            "名额已满（已通过 " + approved + " / 名额 " + item.getQuota() + "）");
                }
                target = AwardApplicationStatus.APPROVED;
            } else {
                target = AwardApplicationStatus.LEVEL2_REJECTED;
            }
        } else {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "当前状态（" + status.getText() + "）不允许审核");
        }

        if (!status.canTransitTo(target)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "非法状态流转");
        }
        String opinion = dto.getOpinion() == null ? null : dto.getOpinion().trim();
        if (applicationMapper.updateStatusIf(app.getId(), status.getCode(), target.getCode(), opinion) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请已被处理，请刷新后重试");
        }

        AwardReview review = new AwardReview();
        review.setApplicationId(app.getId());
        review.setLevel(level);
        review.setReviewerId(reviewerId);
        review.setConclusion(dto.getResult());
        review.setOpinion(opinion);
        reviewMapper.insert(review);

        notifyStudent(app, item, target, opinion);
    }

    @Override
    public int approvedCount(Long itemId) {
        AwardItem item = requireItem(itemId);
        assertItemScope(item);
        return applicationMapper.countApproved(itemId);
    }

    // =======================================================================
    // 资格线
    // =======================================================================

    private Eligibility evaluate(AwardItem item, StuStudent student) {
        Eligibility result = new Eligibility();
        BigDecimal pu = activityPuService.issuedPu(student.getId(), item.getAcademicYear());
        int activityCount = activityService.countParticipated(
                student.getId(), item.getAcademicYear(), item.getRequireActivityCategory());
        Integer orgRole = orgService.highestRole(student.getId());
        AssessScoreVO assess = assessService.scoreOf(student.getId(), item.getAcademicYear());
        String difficulty = aidService.findApprovedDifficultyLevel(student.getId());
        boolean discipline = discService.hasActiveDiscipline(student.getId());

        result.pu = pu;
        result.activityCount = activityCount;
        result.orgRole = orgRole;
        result.assess = assess;
        result.difficulty = difficulty;
        result.discipline = discipline;
        result.lines = new ArrayList<>();

        if (item.getMinPu() != null) {
            AwardEligibilityLineVO line = line("PU", "已到账 PU",
                    pu.compareTo(item.getMinPu()) >= 0,
                    pu.stripTrailingZeros().toPlainString() + " 分",
                    "≥ " + item.getMinPu().stripTrailingZeros().toPlainString() + " 分");
            result.lines.add(line);
        }
        if (item.getRequireActivityCount() != null) {
            AwardEligibilityLineVO line = line("ACTIVITY", "活动经历",
                    activityCount >= item.getRequireActivityCount(),
                    activityCount + " 次" + (item.getRequireActivityCategory() == null ? ""
                            : "（" + ActCategory.textOf(item.getRequireActivityCategory()) + "类）"),
                    "≥ " + item.getRequireActivityCount() + " 次");
            result.lines.add(line);
        }
        if (item.getRequireOrgRole() != null) {
            boolean pass = orgRole != null && orgRole <= item.getRequireOrgRole();
            AwardEligibilityLineVO line = line("ORG", "组织任职",
                    pass,
                    orgRole == null ? "未任职" : OrgMemberRole.textOf(orgRole),
                    "至少「" + OrgMemberRole.textOf(item.getRequireOrgRole()) + "」");
            result.lines.add(line);
        }
        if (item.getRequireAssessRank() != null && item.getRequireAssessRankType() != null) {
            Integer rank = item.getRequireAssessRankType() == 1
                    ? (assess == null ? null : assess.getClassRank())
                    : (assess == null ? null : assess.getCollegeRank());
            boolean pass = rank != null && rank <= item.getRequireAssessRank();
            AwardEligibilityLineVO line = line("ASSESS", "综测排名",
                    pass,
                    rank == null ? "暂无成绩" : (item.getRequireAssessRankType() == 1 ? "班排 " : "院排 ") + rank,
                    "≤ " + item.getRequireAssessRank());
            result.lines.add(line);
        }
        if (item.getRequireDifficultyLevel() != null && !item.getRequireDifficultyLevel().isBlank()) {
            boolean pass = item.getRequireDifficultyLevel().equals(difficulty);
            AwardEligibilityLineVO line = line("DIFFICULTY", "困难认定",
                    pass,
                    difficulty == null ? "未通过认定" : difficulty,
                    item.getRequireDifficultyLevel());
            result.lines.add(line);
        }

        // 处分：恒定提醒；仅当奖项把它设为硬门槛时才阻断
        boolean disciplinePass = !discipline || item.getRequireNoDiscipline() != 1;
        AwardEligibilityLineVO disciplineLine = line("DISCIPLINE", "处分情况",
                disciplinePass,
                discipline ? "存在未解除处分" : "无未解除处分",
                item.getRequireNoDiscipline() == 1 ? "必须无未解除处分" : "提醒（不阻断）");
        result.lines.add(disciplineLine);

        result.eligible = result.lines.stream().allMatch(AwardEligibilityLineVO::isPass);
        result.disciplineWarning = discipline
                ? "你有未解除处分，可能影响本次评审资格（提醒不代替人工判断）" : null;
        BigDecimal pending = activityPuService.pendingPu(student.getId(), item.getAcademicYear());
        result.pendingPuNote = pending.compareTo(BigDecimal.ZERO) > 0
                ? "另有 " + pending.stripTrailingZeros().toPlainString() + " 分待发放，不计入本次资格判定"
                : null;
        return result;
    }

    private AwardEligibilityLineVO line(String code, String name, boolean pass,
                                        String actual, String required) {
        AwardEligibilityLineVO line = new AwardEligibilityLineVO();
        line.setCode(code);
        line.setName(name);
        line.setPass(pass);
        line.setActual(actual);
        line.setRequired(required);
        line.setText((pass ? "✔ " : "✘ ") + name + "：" + actual + "（要求 " + required + "）");
        return line;
    }

    private AwardEligibilityVO toEligibilityVO(AwardItem item, Eligibility eligibility) {
        AwardEligibilityVO vo = new AwardEligibilityVO();
        vo.setItemId(item.getId());
        vo.setItemName(item.getItemName());
        vo.setAcademicYear(item.getAcademicYear());
        vo.setEligible(eligibility.eligible);
        vo.setLines(eligibility.lines);
        vo.setHasActiveDiscipline(eligibility.discipline);
        vo.setDisciplineWarning(eligibility.disciplineWarning);
        vo.setPendingPuNote(eligibility.pendingPuNote);
        return vo;
    }

    // =======================================================================
    // 数据范围 / 权限 / 文案
    // =======================================================================

    private void applyItemScope(AwardItemQuery query) {
        query.setDeleted(0);
        if (isAdmin()) {
            return;
        }
        query.setCollegeId(myCollegeId());
    }

    private void applyApplicationScope(AwardApplicationQuery query) {
        query.setCollegeId(null);
        query.setClassIds(null);
        query.setUserId(null);
        if (isAdmin()) {
            return;
        }
        List<String> roles = roles();
        if (roles.contains("counselor") && !roles.contains("dean") && !roles.contains("secretary")) {
            query.setClassIds(eduClassService.findClassIdsOrNone(StpUtil.getLoginIdAsLong()));
            return;
        }
        query.setCollegeId(myCollegeId());
    }

    private void assertReviewerScope(AwardApplication app, boolean classLevel) {
        if (isAdmin()) {
            return;
        }
        if (classLevel) {
            List<Long> classIds = eduClassService.findClassIdsOrNone(StpUtil.getLoginIdAsLong());
            if (app.getClassId() == null || !classIds.contains(app.getClassId())) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "报名记录不存在: id=" + app.getId());
            }
            return;
        }
        Long collegeId = myCollegeId();
        if (app.getCollegeId() == null || !app.getCollegeId().equals(collegeId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "报名记录不存在: id=" + app.getId());
        }
    }

    private void assertApplicationVisible(AwardApplicationVO vo) {
        if (isAdmin()) {
            return;
        }
        if (vo.getStudentUserId() != null && vo.getStudentUserId().equals(StpUtil.getLoginIdAsLong())) {
            return;
        }
        if (!hasReviewerPermission()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "报名记录不存在: id=" + vo.getId());
        }
        List<String> roles = roles();
        if (roles.contains("counselor") && !roles.contains("dean") && !roles.contains("secretary")) {
            List<Long> classIds = eduClassService.findClassIdsOrNone(StpUtil.getLoginIdAsLong());
            if (vo.getClassId() == null || !classIds.contains(vo.getClassId())) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "报名记录不存在: id=" + vo.getId());
            }
            return;
        }
        if (vo.getCollegeId() == null || !vo.getCollegeId().equals(myCollegeId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "报名记录不存在: id=" + vo.getId());
        }
    }

    private void assertItemScope(AwardItem item) {
        if (isAdmin()) {
            return;
        }
        if (item.getCollegeId() == null || !item.getCollegeId().equals(myCollegeId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + item.getId());
        }
    }

    private void requireItemManage() {
        List<String> roles = roles();
        if (!roles.contains("dean") && !roles.contains("admin")) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只有院长或管理员可以维护奖项");
        }
    }

    private void requireReviewer() {
        if (!hasReviewerPermission()) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "你没有评奖审核权限");
        }
    }

    private boolean hasReviewerPermission() {
        return StpUtil.hasPermission("award:review:level1")
                || StpUtil.hasPermission("award:review:level2");
    }

    private void requirePermission(String perm, String message) {
        if (!StpUtil.hasPermission(perm)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, message);
        }
    }

    private List<String> roles() {
        return sysUserService.findRoleCodes(StpUtil.getLoginIdAsLong());
    }

    private boolean isAdmin() {
        return roles().contains("admin");
    }

    private Long myCollegeId() {
        SysUser user = sysUserService.findById(StpUtil.getLoginIdAsLong());
        return user != null && user.getCollegeId() != null ? user.getCollegeId() : EMPTY_SCOPE;
    }

    private Long resolveItemCollege(Long requested) {
        if (isAdmin()) {
            if (requested == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "管理员创建奖项必须指定主办学院");
            }
            return requested;
        }
        Long collegeId = myCollegeId();
        if (collegeId == EMPTY_SCOPE) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "你的账号未绑定学院，无法创建奖项");
        }
        return collegeId;
    }

    private StuStudent requireStudent() {
        StuStudent student = stuStudentService.findByUserId(StpUtil.getLoginIdAsLong());
        if (student == null || student.getClassId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "未找到你的学生档案或尚未分班");
        }
        return student;
    }

    private Long collegeIdOf(StuStudent student) {
        EduClassVO clazz = eduClassService.findById(student.getClassId());
        if (clazz == null || clazz.getCollegeId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "你的班级未关联学院，请联系辅导员");
        }
        return clazz.getCollegeId();
    }

    private AwardItem requireItem(Long id) {
        AwardItem item = id == null ? null : itemMapper.findByIdAny(id);
        if (item == null || Integer.valueOf(1).equals(item.getDeleted())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + id);
        }
        return item;
    }

    private void transitItem(AwardItem item, AwardItemStatus target) {
        AwardItemStatus current = AwardItemStatus.of(item.getStatus());
        if (!current.canTransitTo(target)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "当前状态（" + current.getText() + "）不允许变更为" + target.getText());
        }
        if (itemMapper.updateStatusIf(item.getId(), current.getCode(), target.getCode()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该奖项已被处理，请刷新后重试");
        }
    }

    private void validateItemTimes(AwardItemCreate dto) {
        if (!dto.getApplyStart().isBefore(dto.getApplyEnd())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "申报开始时间必须早于截止时间");
        }
        if ((dto.getRequireAssessRankType() == null) != (dto.getRequireAssessRank() == null)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "综测排名口径与名次上限必须同时填写或同时留空");
        }
    }

    private void copyItemFields(AwardItem item, AwardItemCreate dto) {
        item.setItemName(dto.getItemName().trim());
        item.setItemType(dto.getItemType());
        item.setAcademicYear(dto.getAcademicYear());
        item.setQuota(dto.getQuota() == null ? 0 : dto.getQuota());
        item.setAmount(dto.getAmount());
        item.setApplyStart(dto.getApplyStart());
        item.setApplyEnd(dto.getApplyEnd());
        item.setMinPu(dto.getMinPu());
        item.setRequireActivityCategory(dto.getRequireActivityCategory());
        item.setRequireActivityCount(dto.getRequireActivityCount());
        item.setRequireOrgRole(dto.getRequireOrgRole());
        item.setRequireAssessRankType(dto.getRequireAssessRankType());
        item.setRequireAssessRank(dto.getRequireAssessRank());
        item.setRequireDifficultyLevel(dto.getRequireDifficultyLevel());
        item.setRequireNoDiscipline(dto.getRequireNoDiscipline() == null ? 0 : dto.getRequireNoDiscipline());
        item.setRemark(dto.getRemark());
    }

    private AwardApplication snapshot(AwardItem item, StuStudent student, String reason) {
        Eligibility eligibility = evaluate(item, student);
        AwardApplication app = new AwardApplication();
        app.setItemId(item.getId());
        app.setStudentId(student.getId());
        app.setApplyReason(reason == null ? null : reason.trim());
        app.setPuSnapshot(eligibility.pu);
        app.setActivityCountSnapshot(eligibility.activityCount);
        app.setOrgRoleSnapshot(eligibility.orgRole);
        app.setAssessClassRankSnapshot(eligibility.assess == null ? null : eligibility.assess.getClassRank());
        app.setAssessCollegeRankSnapshot(eligibility.assess == null ? null : eligibility.assess.getCollegeRank());
        app.setDifficultySnapshot(eligibility.difficulty);
        app.setDisciplineSnapshot(eligibility.discipline ? 1 : 0);
        return app;
    }

    private void notifyStudent(AwardApplication app, AwardItem item,
                               AwardApplicationStatus target, String opinion) {
        StuStudent student = stuStudentService.findByIdAny(app.getStudentId());
        if (student == null || student.getUserId() == null) {
            return;
        }
        String title = target == AwardApplicationStatus.APPROVED ? "评奖申请已通过"
                : target == AwardApplicationStatus.LEVEL1_PASSED ? "评奖申请已通过一审"
                : "评奖申请被驳回";
        String content = "你申报的「" + item.getItemName() + "」当前状态：" + target.getText()
                + (opinion == null || opinion.isBlank() ? "" : "；意见：" + opinion);
        if (content.length() > 500) {
            content = content.substring(0, 500);
        }
        sysMessageService.sendMessage(student.getUserId(), title, content);
    }

    private void fillItemTexts(AwardItemVO vo) {
        vo.setStatusText(AwardItemStatus.textOf(vo.getStatus()));
        vo.setItemTypeText(switch (vo.getItemType() == null ? 0 : vo.getItemType()) {
            case 1 -> "奖学金";
            case 2 -> "荣誉称号";
            case 3 -> "其他";
            default -> "未知";
        });
        if (vo.getRequireActivityCategory() != null) {
            vo.setRequireActivityCategoryText(ActCategory.textOf(vo.getRequireActivityCategory()));
        }
        if (vo.getRequireOrgRole() != null) {
            vo.setRequireOrgRoleText(OrgMemberRole.textOf(vo.getRequireOrgRole()));
        }
    }

    private void fillApplicationTexts(AwardApplicationVO vo) {
        vo.setStatusText(AwardApplicationStatus.textOf(vo.getStatus()));
        if (vo.getOrgRoleSnapshot() != null) {
            vo.setOrgRoleText(OrgMemberRole.textOf(vo.getOrgRoleSnapshot()));
        }
    }

    private void normalizePage(AwardItemQuery query) {
        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1
                ? 10 : Math.min(query.getPageSize(), 100);
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setOffset((long) (pageNum - 1) * pageSize);
    }

    private void normalizePage(AwardApplicationQuery query) {
        int pageNum = query.getPageNum() == null || query.getPageNum() < 1 ? 1 : query.getPageNum();
        int pageSize = query.getPageSize() == null || query.getPageSize() < 1
                ? 10 : Math.min(query.getPageSize(), 100);
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setOffset((long) (pageNum - 1) * pageSize);
    }

    /** 资格求值中间结果（快照与页面自检共用）。 */
    private static class Eligibility {
        BigDecimal pu = BigDecimal.ZERO;
        int activityCount;
        Integer orgRole;
        AssessScoreVO assess;
        String difficulty;
        boolean discipline;
        boolean eligible;
        String disciplineWarning;
        String pendingPuNote;
        List<AwardEligibilityLineVO> lines = List.of();

        String firstFailText() {
            return lines.stream().filter(line -> !line.isPass())
                    .map(AwardEligibilityLineVO::getText)
                    .findFirst()
                    .orElse("存在未满足的资格线");
        }
    }
}
