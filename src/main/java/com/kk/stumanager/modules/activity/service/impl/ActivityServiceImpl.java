package com.kk.stumanager.modules.activity.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.utils.AcademicYearUtils;
import com.kk.stumanager.modules.activity.dto.ActivityCreate;
import com.kk.stumanager.modules.activity.dto.ActivityQuery;
import com.kk.stumanager.modules.activity.dto.SignupQuery;
import com.kk.stumanager.modules.activity.entity.ActActivity;
import com.kk.stumanager.modules.activity.entity.ActActivityStatus;
import com.kk.stumanager.modules.activity.entity.ActCategory;
import com.kk.stumanager.modules.activity.entity.ActSignup;
import com.kk.stumanager.modules.activity.entity.ActSignupStatus;
import com.kk.stumanager.modules.activity.entity.PuScoreRule;
import com.kk.stumanager.modules.activity.mapper.ActActivityMapper;
import com.kk.stumanager.modules.activity.mapper.ActCheckinTokenMapper;
import com.kk.stumanager.modules.activity.mapper.ActPuLedgerMapper;
import com.kk.stumanager.modules.activity.mapper.ActPuRoleMapper;
import com.kk.stumanager.modules.activity.mapper.ActActivityPuRoleMapper;
import com.kk.stumanager.modules.activity.mapper.ActSignupMapper;
import com.kk.stumanager.modules.activity.service.ActivityService;
import com.kk.stumanager.modules.activity.vo.ActivityVO;
import com.kk.stumanager.modules.activity.vo.SignupVO;
import com.kk.stumanager.modules.org.service.OrgService;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.student.vo.EduClassVO;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysMessageService;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;   // 你写 signup() 时会用到
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 活动业务实现类（第 32 课；第 43 课院级收口：全校活动池 → 本院活动池）。
 *
 * 【本课你要自己写的三个方法】publish / signup / cancelSignup ——
 * 方法体里给了分步说明，照着填即可；写完后把 ActivityServiceTest 里三个用例的
 * @Disabled 去掉，跑 mvn test 验收。
 *
 * 【本课两个关键工程点】
 * ① 状态机集中在 ActActivityStatus 枚举的转移表里，Service 只"问"不"判断"；
 * ② 名额控制压进一条原子 UPDATE（见 ActActivityMapper.increaseSignupCountIfAvailable），
 *    而不是"先查再改"。
 *
 * 【第 43 课新增的院级口径】（与第 29/35/36 课的角色模型完全一致）
 * ① 写入：college_id 取发布者学院；admin 例外（不归属学院，DTO 必传 collegeId）；
 * ② 读取：applyScope 把非 admin 一律收进本院活动池；
 * ③ 动作：角色闸之外再用 assertCollegeScope 复核数据范围，跨院按 404 防探测。
 */
@Slf4j
@Service
public class ActivityServiceImpl implements ActivityService {

    /**
     * 能管理活动的角色（admin 在 canManage 里恒放行，不重复列）。
     *
     * 【第 60 课：club_leader 入列】社团/学生会负责人要能自己办活动、出签到码、确认发放 PU，
     * 否则"组织办活动"这条业务线必须由老师代发，组织经历与 PU 就只是摆设。
     * 代价是**必须按组织收口**：见 assertWriteScope —— club_leader 只能动"自己发布的、
     * 且绑定本人负责组织"的活动，不是自己学院的活动池随便动。
     */
    private static final List<String> MANAGER_ROLES = List.of("student_admin", "club_leader");

    /** 能看到别人草稿的角色（草稿是"管理者的工作台"；club_leader 只看自己的草稿，靠发布人过滤） */
    private static final List<String> DRAFT_VISIBLE_ROLES = List.of("student_admin");

    /** 签到/签退窗口默认值（分钟）：与 lesson60 建表默认值保持一致 */
    private static final int DEFAULT_CHECKIN_ADVANCE = 30;
    private static final int DEFAULT_CHECKIN_DELAY = 30;
    private static final int DEFAULT_CHECKOUT_ADVANCE = 0;
    private static final int DEFAULT_CHECKOUT_DELAY = 30;

    /** 空数据范围哨兵值（同 OrgServiceImpl 口径）：拿不到学院时落这里，任何真实 college_id 都不等于它（"本院"退化为"零行"，绝不退化成"全院"） */
    private static final long EMPTY_SCOPE = -1L;

    private final ActActivityMapper actActivityMapper;
    private final ActSignupMapper actSignupMapper;
    private final ActActivityPuRoleMapper actActivityPuRoleMapper;
    private final ActPuRoleMapper actPuRoleMapper;
    private final ActCheckinTokenMapper actCheckinTokenMapper;
    private final ActPuLedgerMapper actPuLedgerMapper;
    private final SysUserService sysUserService;
    private final StuStudentService stuStudentService;
    private final EduClassService eduClassService;
    private final SysMessageService sysMessageService;
    private final OrgService orgService;

    public ActivityServiceImpl(ActActivityMapper actActivityMapper,
                               ActSignupMapper actSignupMapper,
                               ActActivityPuRoleMapper actActivityPuRoleMapper,
                               ActPuRoleMapper actPuRoleMapper,
                               ActCheckinTokenMapper actCheckinTokenMapper,
                               ActPuLedgerMapper actPuLedgerMapper,
                               SysUserService sysUserService,
                               StuStudentService stuStudentService,
                               EduClassService eduClassService,
                               SysMessageService sysMessageService,
                               OrgService orgService) {
        this.actActivityMapper = actActivityMapper;
        this.actSignupMapper = actSignupMapper;
        this.actActivityPuRoleMapper = actActivityPuRoleMapper;
        this.actPuRoleMapper = actPuRoleMapper;
        this.actCheckinTokenMapper = actCheckinTokenMapper;
        this.actPuLedgerMapper = actPuLedgerMapper;
        this.sysUserService = sysUserService;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysMessageService = sysMessageService;
        this.orgService = orgService;
    }

    // =======================================================================
    // 一、活动管理（管理者）
    // =======================================================================

    /** 创建活动：落库即"草稿"，学生看不到（草稿是管理者的工作台） */
    @Override
    @Transactional
    public Long create(ActivityCreate dto) {
        Long uid = StpUtil.getLoginIdAsLong();
        requireManager(uid);              // 角色闸：只有学生管理员/admin 能建活动
        validateTimes(dto);               // 跨字段时间校验：注解管不了"字段之间"的关系
        List<String> roles = sysUserService.findRoleCodes(uid);

        ActActivity a = new ActActivity();
        a.setTitle(dto.getTitle().trim());
        a.setCategory(dto.getCategory());
        a.setContent(dto.getContent());
        a.setLocation(dto.getLocation());
        a.setStartTime(dto.getStartTime());
        a.setEndTime(dto.getEndTime());
        a.setSignupDeadline(dto.getSignupDeadline());
        // 名额可空：null 一律按 0（不限）处理，避免后续容量判断到处判空
        a.setCapacity(dto.getCapacity() == null ? 0 : dto.getCapacity());
        a.setStatus(ActActivityStatus.DRAFT.getCode());   // 状态只能从草稿起步
        a.setPublisherId(uid);
        // 第43课院级收口：主办学院取发布者学院（admin 例外须显式传）。这是"活动归谁"的唯一真相来源，
        // 前端传不传、传什么都不能越过它——否则 dean 就能把活动挂到别的学院去（越权指定）。
        a.setCollegeId(resolvePublishCollege(uid, roles, dto.getCollegeId()));
        // 学年：发布时选择，默认当前学年；决定本活动 PU 流水的学年归属
        a.setAcademicYear(AcademicYearUtils.normalizeOrDefault(dto.getAcademicYear()));
        // 第 60 课：主办组织 + PU + 签到/签退窗口（发布时可配，决定后面签退开关与计分口径）
        Long orgUnitId = resolveOrgUnit(uid, roles, dto.getOrgUnitId());
        // club_leader 必须绑定自己的组织：后面"生成签到码 / 确认发放 PU"都按它做限本组织复核，
        // 不绑定的话这道闸就没有锚点，"社团负责人"与"普通学生张贴者"就没区别了
        if (orgUnitId == null && roles.contains("club_leader") && !roles.contains("student_admin")) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择你负责的社团/学生会组织");
        }
        a.setOrgUnitId(orgUnitId);
        // 兜底单值可空入参，但列是 NOT NULL DEFAULT 0：显式写 NULL 会覆盖默认值并直接抛约束异常，
        // 所以这里把"没填"落成 0（= 不计分），而不是留给数据库兜底。
        a.setPuScore(dto.getPuScore() == null
                ? BigDecimal.ZERO : PuScoreRule.normalize(dto.getPuScore(), "兜底 PU 分值"));
        a.setNeedCheckout(dto.getNeedCheckout() == null ? 0 : normalizeFlag(dto.getNeedCheckout()));
        a.setCheckinAdvanceMinutes(dto.getCheckinAdvanceMinutes() == null
                ? DEFAULT_CHECKIN_ADVANCE : dto.getCheckinAdvanceMinutes());
        a.setCheckinDelayMinutes(dto.getCheckinDelayMinutes() == null
                ? DEFAULT_CHECKIN_DELAY : dto.getCheckinDelayMinutes());
        a.setCheckoutAdvanceMinutes(dto.getCheckoutAdvanceMinutes() == null
                ? DEFAULT_CHECKOUT_ADVANCE : dto.getCheckoutAdvanceMinutes());
        a.setCheckoutDelayMinutes(dto.getCheckoutDelayMinutes() == null
                ? DEFAULT_CHECKOUT_DELAY : dto.getCheckoutDelayMinutes());
        a.setRemark(dto.getRemark());
        a.setCreateTime(LocalDateTime.now());
        actActivityMapper.insert(a);
        return a.getId();
    }

    /** 分页查询：先按第43课收口到本院活动池，再按角色决定状态可见性（管理者含草稿；其余只看非草稿非已取消） */
    @Override
    public PageResult<ActivityVO> page(ActivityQuery query) {
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(uid);
        if (!seesDrafts(roles)) {
            // 学生 / 管理岗（只读）统一走"学生可见范围"：status IN (1,2,3,4)
            query.setStudentVisibleOnly(true);
        } else if (roles.contains("club_leader")
                && !roles.contains("admin")
                && !roles.contains("student_admin")) {
            // club_leader 的"草稿工作台"：已发布活动全院可浏览，草稿/已取消只认自己发布的
            // （SQL 侧用 publisherId 收口，既保证能继续发布自己的草稿，也不暴露同院其他人的工作台）
            query.setPublisherId(uid);
        }
        applyScope(query, uid, roles);   // 学院数据范围：admin 全量，其他一律本院
        applyPaging(query);
        long total = actActivityMapper.findCountByQuery(query);
        List<ActivityVO> records = actActivityMapper.findByQuery(query);
        records.forEach(this::fillTexts);
        return new PageResult<>(total, records);
    }

    /** 活动详情：非管理者看不到草稿/已取消（返回 404 而不是 403，避免被拿来探测 ID 是否存在） */
    @Override
    public ActivityVO findById(Long id) {
        ActivityVO vo = actActivityMapper.findById(id);
        if (vo == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + id);
        }
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(uid);
        ActActivityStatus st = ActActivityStatus.of(vo.getStatus());
        if (!seesDrafts(roles) && (st == ActActivityStatus.DRAFT || st == ActActivityStatus.CANCELED)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + id);
        }
        // 第43课院级收口：跨院活动同样按"活动不存在"处理（防探测，口径与上面一致）
        assertCollegeScope(uid, id, vo.getCollegeId());
        // club_leader 的草稿/已取消记录只对发布人本人可见：
        // 同院其他负责人能浏览已发布活动，但不能借列表/详情探测别人的工作台。
        if (roles.contains("club_leader")
                && !roles.contains("admin")
                && !roles.contains("student_admin")
                && (st == ActActivityStatus.DRAFT || st == ActActivityStatus.CANCELED)
                && !uid.equals(vo.getPublisherId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + id);
        }
        fillTexts(vo);

        // 学生视角：回显"我报名了吗、什么状态"（管理视角不填，保持 null）
        if (roles.contains("student") || roles.contains("student_admin")) {
            StuStudent stu = stuStudentService.findByUserId(uid);
            if (stu != null) {
                Integer myStatus = actActivityMapper.findMySignupStatus(id, stu.getId());
                vo.setMySignupStatus(myStatus);
                vo.setSignedUp(myStatus != null && ActSignupStatus.of(myStatus).isActive());
            }
        }
        return vo;
    }

    /**
     * 发布活动（草稿 → 报名中）。
     *
     * <p>草稿是"管理者的工作台"，发布 = 把它推到学生面前；
     * 状态流转问枚举的转移表，另外拦住"报名截止时间已过"的草稿。
     */
    @Override
    @Transactional
    public void publish(Long id) {
        // ─────────────── 你来写：发布活动（草稿 → 报名中）───────────────
        //
        // 【要做什么】草稿是"管理者的工作台"，发布 = 把它推到学生面前。
        //
        // 【分步说明】
        // 第 1 步｜角色闸：requireManager(StpUtil.getLoginIdAsLong());
        //          少了这一步，任何登录用户都能发布活动。
        Long uid = StpUtil.getLoginIdAsLong();
        requireManager(uid);
        // 第 2 步｜取实体：ActActivity a = actActivityMapper.findByIdAny(id);
        //          a == null → throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + id)
        //          （为什么用 findByIdAny 而不是 findById？后者返回的是 VO，
        //            这里要做状态判断，用实体更直接——列表/展示层才用 VO。）
        ActActivity a = actActivityMapper.findByIdAny(id);
        if (a == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + id);
        }
        // 第 2.5 步｜第43课院级收口（踩坑 #22：过了功能权限 ≠ 能动别人学院的数据）：
        //            只能发布本院活动；跨院按"活动不存在"404 处理（防探测）
        //            第 60 课再加一层：club_leader 只能动自己发布、且绑定本人负责组织的活动
        assertWriteScope(uid, sysUserService.findRoleCodes(uid), a);
        // 第 3 步｜状态机校验（本课核心，务必用枚举而不是 if (status == 0)）：
        //          ActActivityStatus cur = ActActivityStatus.of(a.getStatus());
        //          if (!cur.canTransitTo(ActActivityStatus.OPEN)) {
        //              throw new BusinessException(ErrorCode.BAD_REQUEST, "当前状态（" + cur.getText() + "）不允许发布");
        //          }
        //          这样写的好处：合法/非法流转的规则只存在于枚举的转移表里，
        //          以后加"报名结束/进行中/已结束"同样一句话搞定，Service 不会攒出一堆 if。
        //
        ActActivityStatus cur =  ActActivityStatus.of(a.getStatus());
        if (!cur.canTransitTo(ActActivityStatus.OPEN)){
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前状态（" + cur.getText() + "）不允许发布");
        }
        // 第 4 步｜补一条业务校验：报名截止时间必须还没过。
        //          草稿可能放很久才发布，如果 deadline 已经是过去时间，
        //          发布出去学生一秒都报不了名——这种数据要在发布时拦下：
        //          if (LocalDateTime.now().isAfter(a.getSignupDeadline())) {
        //              throw new BusinessException(ErrorCode.BAD_REQUEST, "报名截止时间已过，请先编辑活动时间");
        //          }
        //
        if (LocalDateTime.now().isAfter(a.getSignupDeadline())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "报名截止时间已过，请先编辑活动时间");
        }
        if (a.getAcademicYear() == null || a.getAcademicYear().isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请先编辑活动并选择所属学年");
        }
        // 第 5 步｜落库（只改状态，别顺手改别的字段）：
        //          actActivityMapper.updateStatus(id, ActActivityStatus.OPEN.getCode());
        //
        // 【自测】
        //  · 发布成功后，学生调 GET /activity/page 能看到它（status=1 在可见范围 1,2,3,4 内）；
        //  · 再调一次发布 → 应返回 400：转移表里"报名中"没有指向"报名中"的边。
        // ────────────────────────────────────────────────────────────────
        // M-16：状态推进带 fromStatus 前置（草稿→报名中），0 行 = 已被并发发布/取消
        if (actActivityMapper.updateStatusIf(id, ActActivityStatus.DRAFT.getCode(),
                ActActivityStatus.OPEN.getCode()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录已被处理，请刷新后重试");
        }
    }

    /** 编辑活动：仅草稿 / 报名中可改；收窄名额时不能少于已报名人数 */
    @Override
    @Transactional
    public void update(Long id, ActivityCreate dto) {
        Long uid = StpUtil.getLoginIdAsLong();
        requireManager(uid);
        ActActivity old = actActivityMapper.findByIdAny(id);
        if (old == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + id);
        }
        // 第43课院级收口：只能编辑本院活动（跨院 404 防探测）；第 60 课：club_leader 限本组织
        assertWriteScope(uid, sysUserService.findRoleCodes(uid), old);
        ActActivityStatus st = ActActivityStatus.of(old.getStatus());
        if (st != ActActivityStatus.DRAFT && st != ActActivityStatus.OPEN) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有草稿或报名中的活动可以编辑");
        }
        validateTimes(dto);

        int newCapacity = dto.getCapacity() == null ? 0 : dto.getCapacity();
        // H-19：收窄名额必须用"带前置条件的原子 UPDATE"（capacity=0 不限 或 signup_count <= 新名额），
        // "先读 signup_count 再独立改容量"存在 TOCTOU——并发报名会让 signup_count 反超 capacity
        if (actActivityMapper.updateCapacityIf(id, newCapacity) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "名额不能小于已报名人数");
        }

        ActActivity upd = new ActActivity();
        upd.setId(id);
        upd.setTitle(dto.getTitle().trim());
        upd.setCategory(dto.getCategory());
        upd.setContent(dto.getContent());
        upd.setLocation(dto.getLocation());
        upd.setStartTime(dto.getStartTime());
        upd.setEndTime(dto.getEndTime());
        upd.setSignupDeadline(dto.getSignupDeadline());
        // 学年：草稿可改；已发布只读（已产生 PU 的归属不能被事后挪走）
        String requestedYear = dto.getAcademicYear();
        if (requestedYear != null && !requestedYear.isBlank()) {
            String normalized = AcademicYearUtils.normalize(requestedYear);
            if (st != ActActivityStatus.DRAFT && !normalized.equals(old.getAcademicYear())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "活动已发布，不能修改所属学年");
            }
            upd.setAcademicYear(normalized);
        } else {
            upd.setAcademicYear(old.getAcademicYear() == null
                    ? AcademicYearUtils.current() : old.getAcademicYear());
        }
        upd.setRemark(dto.getRemark());
        // 第 60 课：主办组织 + PU + 签到/签退窗口可随编辑调整（改分值只影响**之后**的签到，
        // 已产生的待发放流水按签到时的快照走，不回改）
        upd.setOrgUnitId(resolveOrgUnit(uid, sysUserService.findRoleCodes(uid),
                dto.getOrgUnitId() == null ? old.getOrgUnitId() : dto.getOrgUnitId()));
        BigDecimal newPuScore = dto.getPuScore() == null ? old.getPuScore() : dto.getPuScore();
        upd.setPuScore(newPuScore == null
                ? BigDecimal.ZERO : PuScoreRule.normalize(newPuScore, "兜底 PU 分值"));
        upd.setNeedCheckout(dto.getNeedCheckout() == null
                ? old.getNeedCheckout() : normalizeFlag(dto.getNeedCheckout()));
        upd.setCheckinAdvanceMinutes(dto.getCheckinAdvanceMinutes() == null
                ? old.getCheckinAdvanceMinutes() : dto.getCheckinAdvanceMinutes());
        upd.setCheckinDelayMinutes(dto.getCheckinDelayMinutes() == null
                ? old.getCheckinDelayMinutes() : dto.getCheckinDelayMinutes());
        upd.setCheckoutAdvanceMinutes(dto.getCheckoutAdvanceMinutes() == null
                ? old.getCheckoutAdvanceMinutes() : dto.getCheckoutAdvanceMinutes());
        upd.setCheckoutDelayMinutes(dto.getCheckoutDelayMinutes() == null
                ? old.getCheckoutDelayMinutes() : dto.getCheckoutDelayMinutes());
        // 主办学院不随编辑变更（upd 没带 collegeId，XML 也不更新该列）：活动归属以创建时为准；
        // capacity 已由上面的原子 UPDATE 写完，这里不再重复写（H-19）
        actActivityMapper.update(upd);
    }

    /** 跨模块：某学生某学年已签到/签退的活动次数（评奖活动经历资格线）。 */
    @Override
    public int countCheckin(Long studentId, String academicYear, Integer category) {
        if (studentId == null) {
            return 0;
        }
        return actSignupMapper.countCheckinByYearAndCategory(
                studentId, AcademicYearUtils.normalizeOrDefault(academicYear), category);
    }

    /** 取消活动：任意非终态都能一步跳到"已取消"（转移表里已声明） */
    @Override
    @Transactional
    public void cancel(Long id) {
        Long uid = StpUtil.getLoginIdAsLong();
        requireManager(uid);
        ActActivity a = actActivityMapper.findByIdAny(id);
        if (a == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + id);
        }
        // 第43课院级收口：只能取消本院活动（跨院 404 防探测）；第 60 课：club_leader 限本组织
        assertWriteScope(uid, sysUserService.findRoleCodes(uid), a);
        ActActivityStatus cur = ActActivityStatus.of(a.getStatus());
        if (!cur.canTransitTo(ActActivityStatus.CANCELED)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前状态（" + cur.getText() + "）不允许取消");
        }
        // M-16：带 fromStatus 前置，0 行 = 已被并发取消/推进
        if (actActivityMapper.updateStatusIf(id, a.getStatus(), ActActivityStatus.CANCELED.getCode()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录已被处理，请刷新后重试");
        }
        // H-18：取消结果站内通知已报名学生（无登录账号的收件人跳过）
        for (Long receiver : actSignupMapper.findActiveStudentUserIdsByActivity(id)) {
            if (receiver != null) {
                sysMessageService.sendMessage(receiver, "活动已取消",
                        truncate500("你报名的活动「" + a.getTitle() + "」已取消，请知悉。"));
            }
        }
    }

    /** 删除活动：草稿或已取消可删（软删入回收站）；其他已发布状态请先取消，避免学生报名记录指向不存在的活动 */
    @Override
    @Transactional
    public void delete(Long id) {
        Long uid = StpUtil.getLoginIdAsLong();
        requireManager(uid);
        ActActivity a = actActivityMapper.findByIdAny(id);
        if (a == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + id);
        }
        // 第43课院级收口：只能删本院草稿（跨院 404 防探测）；第 60 课：club_leader 限本组织
        assertWriteScope(uid, sysUserService.findRoleCodes(uid), a);
        ActActivityStatus status = ActActivityStatus.of(a.getStatus());
        if (status != ActActivityStatus.DRAFT && status != ActActivityStatus.CANCELED) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有草稿或已取消的活动可以删除；已发布的活动请先取消");
        }
        actActivityMapper.softDeleteById(id);
    }

    // =======================================================================
    // 二、学生报名
    // =======================================================================

    /**
     * 学生报名。
     *
     * <p>本课最"硬"的一个方法：资格校验 + 原子占名额 + 并发兜底（唯一键 + 事务回滚）。
     */
    @Override
    @Transactional
    public void signup(Long activityId, Long puRoleId) {
        // ─────────────── 你来写：学生报名 ───────────────
        //
        // 【要做什么】当前登录学生报名一个"报名中"的活动；名额满了要拒绝，重复报名要拒绝。
        //
        // 【分步说明】
        // 第 1 步｜确认"我是谁"（学生档案 ID，不是登录账号 ID！）：
        //          Long uid = StpUtil.getLoginIdAsLong();
        //          StuStudent stu = stuStudentService.findByUserId(uid);
        //          if (stu == null) throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生可报名活动");
        //          注意：stuStudentService 是跨模块面门（只能调 Service 接口，不能碰 stu_student 的 Mapper），
        //          这是全项目铁律，第 11 课就定下了。
        //
        Long uid = StpUtil.getLoginIdAsLong();
        StuStudent stu = stuStudentService.findByUserId(uid);
        if (stu == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生可报名活动");
        }
        // 第 2 步｜取活动实体：
        //          ActActivity a = actActivityMapper.findByIdAny(activityId);
        //          a == null → 404（"活动不存在: id=" + activityId）
        //
        ActActivity a = actActivityMapper.findByIdAny(activityId);
        if (a == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + activityId);
        }
        // 第 2.5 步｜第43课院级收口：学生只能报本院活动。
        //            跨院一律 404"活动不存在"——连"这个活动存在但不让你报"都不透露（防探测）。
        assertCollegeScope(uid, activityId, a.getCollegeId());
        // 第 3 步｜状态校验：只有"报名中"能报名。
        //          ActActivityStatus st = ActActivityStatus.of(a.getStatus());
        //          if (st != ActActivityStatus.OPEN) → 400 "活动当前状态（xxx）不可报名"
        //          这里不是"流转"，而是"当前状态是否允许这个动作"，所以直接 != 比较即可，
        //          不必用 canTransitTo（那是给状态变更用的）。
        //
        ActActivityStatus st = ActActivityStatus.of(a.getStatus());
        if (st != ActActivityStatus.OPEN) {
            // 用 getText() 而不是 st 本身：枚举直接拼接会输出 "OPEN" 这种英文枚举名，前端提示会很难看
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前活动状态（" + st.getText() + "）不可报名");
        }
        // 第 4 步｜截止时间校验：
        //          if (LocalDateTime.now().isAfter(a.getSignupDeadline())) → 400 "报名已截止"
        //          状态是 OPEN 但时间已过，也要拦住（手动关报名之前的时间窗保护）。
        //
        if (LocalDateTime.now().isAfter(a.getSignupDeadline())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "报名已截止！");
        }
        // 第 5 步｜重复报名校验（先查，为了给出友好提示）：
        //          ActSignup old = actSignupMapper.findByActivityAndStudent(activityId, stu.getId());
        //          · old != null && ActSignupStatus.of(old.getStatus()).isActive()
        //              → 已报名（1已报名/3已签到）→ 400 "你已报名该活动"
        //          · old != null && 已取消（2）
        //              → 走"恢复报名"：old.setStatus(SIGNED.getCode());
        //                 old.setCancelTime(null); old.setRemark(null);
        //                 actSignupMapper.updateStatus(old);
        //                 （注意：这条路径不需要 insert，但**同样要占名额**——见第 6 步）
        //          · old == null → 走"新增报名"（第 7 步）
        //
        // 第 5.5 步｜第 60 课：身份档位（PU 分档的入口，必须在写库前定下来）——
        //          活动开放了档位就**必选一个**，不选不给报名；没开放档位时忽略入参，
        //          计分回落到活动兜底单值。
        Long roleToUse = resolveSignupPuRole(activityId, puRoleId);
        ActSignup old = actSignupMapper.findHistoryForUpdate(activityId, stu.getId());
        if (old != null && old.getDeleted() == 0 && ActSignupStatus.of(old.getStatus()).isActive()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "你已经报名该活动，不能重复报名！");
        } else if (old != null && (old.getDeleted() == 1 || ActSignupStatus.of(old.getStatus()) == ActSignupStatus.CANCELED)) {
            // 第 36 课：恢复报名走 CAS（只有"当前仍是已取消"才改得动）。
            // 两个并发的恢复请求只有一方拿到 1 行；拿到 0 行说明已被别人恢复 → 按"重复报名"拒绝，
            // 这样后面第 6 步的"占名额"只会执行一次（否则一个座位会被计成两人）。
            if (actSignupMapper.revive(old.getId(), roleToUse) == 0) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "你已经报名该活动，不能重复报名！");
            }
            // 复报允许换身份（先报"观众"后改"参赛者"）：档位是这一行的属性，跟着复报一起更新
        } else if (old != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该活动报名已完成，不能重复报名");
        }
        // 第 6 步｜★ 原子占名额（本课最关键的工程点，顺序不能颠倒）：
        //          int got = actActivityMapper.increaseSignupCountIfAvailable(activityId);
        //          if (got == 0) throw new BusinessException(ErrorCode.BAD_REQUEST, "名额已满");
        //          为什么必须用这个方法而不是"先查 signup_count 再 +1"？
        //            因为两个学生同时报名时，双方都读到 49/50，双双放行 → 变成 51 人，超卖。
        //            这一条 UPDATE 把"判断 + 自增"放进同一条 SQL，由 InnoDB 行锁保证原子性：
        //            UPDATE ... SET signup_count = signup_count + 1
        //            WHERE id = ? AND (capacity = 0 OR signup_count < capacity)
        //            返回 1 = 抢到，0 = 满了。
        //          放在第 5 步之后、第 7 步之前：先确认自己有资格，再去抢名额。
        //
        int got = actActivityMapper.increaseSignupCountIfAvailable(activityId);
        if (got == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "名额已满");
        }
        // 第 7 步｜写报名记录（仅"新增报名"这条路需要；恢复报名的在第 5 步已改完状态）：
        //          ActSignup sg = new ActSignup();
        //          sg.setActivityId(activityId);
        //          sg.setStudentId(stu.getId());
        //          sg.setStatus(ActSignupStatus.SIGNED.getCode());
        //          sg.setSignupTime(LocalDateTime.now());
        //          actSignupMapper.insert(sg);
        //          并用 try-catch 兜住并发（第 5 步的"先查"只是友好提示，不是并发安全保证）：
        //            try { actSignupMapper.insert(sg); }
        //            catch (DuplicateKeyException e) {
        //                // 撞唯一键 uk_activity_student：两个请求几乎同时通过了第 5 步
        //                throw new BusinessException(ErrorCode.BAD_REQUEST, "你已报名该活动");
        //            }
        //          为什么抛异常就安全？——本方法有 @Transactional，
        //          异常会让整个事务回滚，第 6 步占掉的名额会自动"还回去"，不会漏名额。
        //
        // 只有"从未报过名"（old == null）才需要插新记录；
        // "取消过再报名"在上面 else if 分支里已经改好状态了，再插一条会撞唯一键 uk_activity_student。
        if (old == null) {
            ActSignup sg = new ActSignup();
            sg.setActivityId(activityId);          // 报名表靠 activity_id + student_id 定位，别把活动 ID 当主键
            sg.setStudentId(stu.getId());
            sg.setStatus(ActSignupStatus.SIGNED.getCode());
            sg.setSignupTime(LocalDateTime.now());
            sg.setPuRoleId(roleToUse);             // 第 60 课：所选身份档位（未开放档位时为 null）
            try {
                actSignupMapper.insert(sg);
            } catch (DuplicateKeyException e) {
                // 只捕唯一键冲突：两个请求几乎同时通过了第 5 步的"先查"（先查只是友好提示，不是并发保证）。
                // 抛业务异常 → @Transactional 回滚 → 第 6 步占掉的名额自动"还回去"，不会漏名额。
                // 注意不要 catch (Exception)：那会把"列不能为空""SQL 写错"这类真 bug 也伪装成"你已报名"。
                throw new BusinessException(ErrorCode.BAD_REQUEST, "你已报名该活动");
            }
        }
        // 【自测】（写完把 ActivityServiceTest 里对应用例的 @Disabled 去掉）
        //  · 正常报名：signup_count +1，报名表新增一条 status=1；
        //  · 报名满（capacity=1 已有 1 人）：返回 400 且计数仍是 1；
        //  · 重复报名：返回 400，且报名表仍只有一条、计数不变；
        //  · 取消后再报名：复用同一条记录（不新增行），名额重新 +1。
        // ────────────────────────────────────────────────
    }

    /**
     * 学生取消报名。
     *
     * <p>要点：活动一旦开始（进行中/已结束）就不能取消；取消改状态不删行，并原子释放名额。
     */
    @Override
    @Transactional
    public void cancelSignup(Long activityId) {
        // ─────────────── 你来写：取消报名 ───────────────
        //
        // 【要做什么】学生撤回报名，把名额让给别人。
        //
        // 【分步说明】
        // 第 1 步｜确认"我是谁"：与 signup 第 1 步相同——
        //          Long uid = StpUtil.getLoginIdAsLong();
        //          StuStudent stu = stuStudentService.findByUserId(uid);
        //          stu == null → 403 "仅学生可取消报名"
        //
        Long uid = StpUtil.getLoginIdAsLong();
        StuStudent stu = stuStudentService.findByUserId(uid);
        if (stu == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生可取消报名");
        }
        // 第 2 步｜查我的报名记录：
        //          ActSignup old = actSignupMapper.findByActivityAndStudent(activityId, stu.getId());
        //          if (old == null || !ActSignupStatus.of(old.getStatus()).isActive())
        //              → 400 "你还没有报名该活动"
        //          （isActive() 已封装"1已报名或3已签到"，不用自己写 == 1 || == 3）
        //
        ActSignup old = actSignupMapper.findByActivityAndStudent(activityId, stu.getId());
        // 判断方向：只有"没记录"或"记录不是有效状态（已取消）"才该拒绝。
        // 写成 old != null && isActive() 就反了——那等于"报过名的人不许取消"。
        if (old == null || !ActSignupStatus.of(old.getStatus()).isActive()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "你还没有报名该活动");
        }

        // 第 3 步｜时间窗校验：活动开始之后不允许退。
        //          ActActivity a = actActivityMapper.findByIdAny(activityId);
        //          ActActivityStatus st = ActActivityStatus.of(a.getStatus());
        //          if (st == ActActivityStatus.ONGOING || st == ActActivityStatus.FINISHED)
        //              → 400 "活动已开始，无法取消报名"
        //          （想一想：为什么"已取消"的活动反而要允许退？—— 报名记录留着不影响，
        //            但让学生能清掉自己的待办更合理，取舍写进注释即可。）
        //
        ActActivity a = actActivityMapper.findByIdAny(activityId);
        if (a == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + activityId);
        }
        // 第 3 步之后｜第43课院级收口：取消报名同样复核数据范围（踩坑 #22，功能闸之外动作也要过院级闸）
        assertCollegeScope(uid, activityId, a.getCollegeId());
        ActActivityStatus st = ActActivityStatus.of(a.getStatus());
        if (st == ActActivityStatus.ONGOING || st == ActActivityStatus.FINISHED){
            throw new BusinessException(ErrorCode.BAD_REQUEST, "活动已开始，无法取消报名");
        }
        // 第 4 步｜改报名状态（不删行！保留行为痕迹）：
        //          old.setStatus(ActSignupStatus.CANCELED.getCode());
        //          old.setCancelTime(LocalDateTime.now());
        //          actSignupMapper.updateStatus(old);
        //
        // ⚠️ 这里必须是 ActSignupStatus（报名状态，取消=2），
        //    不能写成 ActActivityStatus.CANCELED（活动状态，取消=5）——
        //    那会把报名行写成 status=5 这种"不存在的报名状态"，之后 ActSignupStatus.of(5) 直接抛异常。
        // 第 36 课：取消也走 CAS（只有"已报名/已签到"能取消），拿到 1 行才释放名额——
        // 否则两个并发取消会各减一次计数，计数低于实际在册人数，
        // 之后 increaseSignupCountIfAvailable 就会多放人进来（护栏只防负数，不防重复递减）。
        if (actSignupMapper.updateStatusCas(old.getId(),
                List.of(ActSignupStatus.SIGNED.getCode(), ActSignupStatus.CHECKED_IN.getCode()),
                ActSignupStatus.CANCELED.getCode(), LocalDateTime.now()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该报名已被取消，请勿重复操作");
        }
        // 第 5 步｜★ 释放名额（与 signup 的占名额对称）：
        //          它内部带 signup_count > 0 的护栏，返回 0 说明计数本来就是 0（数据异常），
        //          记一条日志观察即可，不用抛异常打断学生操作。
        //          ⚠️ 有副作用的 SQL 只能调一次！用返回值判断，别"先调一次再判断一次"——那会减两次。
        if (actActivityMapper.decreaseSignupCount(activityId) == 0) {
            log.warn("活动名额计数异常：activityId={} 释放时计数已为 0", activityId);
        }
        // 第 6 步｜思考题（写在注释里回答）：第 4、5 步都在同一个事务里，
        //          如果第 5 步之后又抛了异常，会怎样？—— 两步一起回滚，
        //          不会出现"报名取消了但名额没还"的不一致状态。
        //
        // 【自测】
        //  · 取消成功：signup_count -1，报名行 status=2 且 cancel_time 有值；
        //  · 再取消一次 → 400（已经不是有效报名）；
        //  · 活动进入"进行中"后取消 → 400。
        // ────────────────────────────────────────────────
    }

    // =======================================================================
    // 三、名单与"我的报名"
    // =======================================================================

    /** 报名名单（管理者）：activityId 必传，分页返回学号/姓名/班级 */
    @Override
    public PageResult<SignupVO> signupPage(SignupQuery query) {
        Long uid = StpUtil.getLoginIdAsLong();
        requireManager(uid);
        if (query.getActivityId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请指定活动");
        }
        ActActivity a = actActivityMapper.findByIdAny(query.getActivityId());
        if (a == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + query.getActivityId());
        }
        // 第43课院级收口：名单是管理动作，同样只能看本院活动的名单（跨院 404 防探测）
        // 第 60 课：club_leader 只能看自己办的活动的名单
        assertWriteScope(uid, sysUserService.findRoleCodes(uid), a);
        int pageNum = (query.getPageNum() == null || query.getPageNum() < 1) ? 1 : query.getPageNum();
        int pageSize = (query.getPageSize() == null || query.getPageSize() < 1) ? 10 : Math.min(query.getPageSize(), 100);
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setOffset((long) (pageNum - 1) * pageSize);

        long total = actSignupMapper.findCountByActivity(query);
        List<SignupVO> records = actSignupMapper.findByActivity(query);
        records.forEach(r -> r.setStatusText(ActSignupStatus.textOf(r.getStatus())));
        return new PageResult<>(total, records);
    }

    /** 我的报名（学生本人）：按学生档案 ID 关联报名表，每行带本人报名状态 */
    @Override
    public PageResult<ActivityVO> mySignups(ActivityQuery query) {
        Long uid = StpUtil.getLoginIdAsLong();
        List<String> roles = sysUserService.findRoleCodes(uid);
        if (!roles.contains("student") && !roles.contains("student_admin")) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生可查看自己的报名");
        }
        StuStudent stu = stuStudentService.findByUserId(uid);
        if (stu == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "当前账号没有学生档案");
        }
        query.setStudentId(stu.getId());     // 数据范围：只查自己的报名，不接受前端传 studentId
        applyScope(query, uid, roles);       // 第43课院级收口：浏览范围同样限本院活动池
        applyPaging(query);

        long total = actActivityMapper.findCountBySignupStudent(query);
        List<ActivityVO> records = actActivityMapper.findBySignupStudent(query);
        records.forEach(v -> {
            fillTexts(v);
            Integer my = v.getMySignupStatus();
            v.setSignedUp(my != null && ActSignupStatus.of(my).isActive());
        });
        return new PageResult<>(total, records);
    }

    // =======================================================================
    // 私有助手
    // =======================================================================

    /**
     * 解析主办组织（第 60 课）。
     *
     * <p>为什么发布者不能随便绑组织：`act_activity.org_unit_id` 是"这活动归谁办"的唯一真相来源，
     * 后面的签到码与 PU 发放都按它做"限本组织"复核。若谁都能把活动挂到别人的社团名下，
     * 那 club_leader 就能拿别组织的名义发分。
     *
     * <p>规则：不传 → 不绑（学院/校级活动）；教师侧（admin/dean/secretary）可绑任意组织；
     * 学生侧必须**本人是该组织的正职/副职/团委副书记**（走 OrgService 的跨模块判定）。
     *
     * @param uid      操作人账号 ID
     * @param roles    操作人角色编码
     * @param orgUnitId 前端传入的组织 ID（可空）
     * @return 实际落库的组织 ID；null = 不绑组织
     */
    private Long resolveOrgUnit(Long uid, List<String> roles, Long orgUnitId) {
        if (orgUnitId == null) {
            return null;
        }
        boolean teacherSide = roles.stream()
                .anyMatch(r -> List.of("admin", "dean", "secretary").contains(r));
        if (teacherSide) {
            return orgUnitId;
        }
        if (!orgService.isMyManagedUnit(orgUnitId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "组织不存在: id=" + orgUnitId);
        }
        return orgUnitId;
    }

    /** 0/1 开关兜底：其它值一律按 0 处理（防前端传 2 这种脏值写进库） */
    private int normalizeFlag(Integer value) {
        return Integer.valueOf(1).equals(value) ? 1 : 0;
    }

    /**
     * 校验并规范化报名时选择的 PU 身份档位（第 60 课）。
     *
     * <p>规则：
     * ① 活动开放了档位 → 必须选其中一个（`puRoleId` 为空按 400 拦下，
     *    否则学生会以"没身份的报名"入场，签到时代码只能给他 0 分，事后还得人工改）；
     * ② 所选档位必须在**本活动开放列表**里（不能拿别的活动的档位，也不能用管理员停用后未开放的档位）；
     * ③ 活动没开放任何档位（历史/兜底活动）→ 入参一律忽略，返回 null，计分回落到活动兜底单值。
     *
     * @param activityId 活动 ID
     * @param puRoleId   前端传入的档位 ID（可空）
     * @return 实际要落库的档位 ID；null = 不记档位
     */
    private Long resolveSignupPuRole(Long activityId, Long puRoleId) {
        List<Long> openRoleIds = actActivityPuRoleMapper.findOpenRoleIds(activityId);
        if (openRoleIds == null || openRoleIds.isEmpty()) {
            return null;
        }
        if (puRoleId == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择参加身份");
        }
        if (!openRoleIds.contains(puRoleId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "所选参加身份不在本活动开放范围内");
        }
        return puRoleId;
    }

    /**
     * 是否"活动管理者"（写路径角色闸）：admin 恒放行，或持有 student_admin / club_leader。
     *
     * <p>注意 club_leader 只是"能办活动"，不等于"能看全院草稿"——草稿可见性另由 seesDrafts 判定，
     * 数据范围再由 assertWriteScope 收口。三道闸各管一段，别合成一个 boolean。
     */
    private boolean isManager(List<String> roles) {
        if (roles.contains("admin")) {
            return true;
        }
        for (String r : MANAGER_ROLES) {
            if (roles.contains(r)) {
                return true;
            }
        }
        return false;
    }

    /** 是否能看到"别人建的草稿"：admin 与 student_admin（管理岗）；club_leader 只看自己的草稿（由 publisherId 过滤） */
    private boolean seesDrafts(List<String> roles) {
        if (roles.contains("admin")) {
            return true;
        }
        if (roles.contains("club_leader")) {
            return true;
        }
        return roles.stream().anyMatch(DRAFT_VISIBLE_ROLES::contains);
    }

    /** 角色闸：非管理者一律 403（写路径的入口都先过这道闸） */
    private void requireManager(Long userId) {
        if (!isManager(sysUserService.findRoleCodes(userId))) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生管理员可管理活动");
        }
    }

    /**
     * 推出操作人所属学院（第43课院级收口，链路参照 OrgServiceImpl / StuStudentServiceImpl）。
     *
     * <p>学生 / 学生管理员：本人档案所在班级的学院（stu_student → edu_class.college_id，班级链是"学籍真相"）；
     * 教师岗（dean/secretary/counselor 等，无学生档案）：sys_user.college_id（管理员在用户编辑里维护）；
     * 两边都拿不到 → EMPTY_SCOPE（-1，恒不匹配）。
     * 【踩坑 #22】"空范围"绝不能退化成"全范围"，所以这里宁可给 -1 也不给 null。
     */
    private Long resolveCollegeOf(Long userId) {
        StuStudent stu = stuStudentService.findByUserId(userId);
        if (stu != null && stu.getClassId() != null) {
            EduClassVO clazz = eduClassService.findById(stu.getClassId());
            if (clazz != null && clazz.getCollegeId() != null) {
                return clazz.getCollegeId();
            }
        }
        SysUser me = sysUserService.findById(userId);
        if (me != null && me.getCollegeId() != null) {
            return me.getCollegeId();
        }
        return EMPTY_SCOPE;
    }

    /**
     * 发布时确定主办学院（第43课）：admin 不归属任何学院，必须显式传（系统兜底场景）；
     * 其他角色一律强制本院、dto 传什么都忽略——否则 stuadmin 就能把活动挂到别的学院去（越权指定）。
     */
    private Long resolvePublishCollege(Long uid, List<String> roles, Long dtoCollegeId) {
        if (roles.contains("admin")) {
            if (dtoCollegeId == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择主办学院");
            }
            return dtoCollegeId;
        }
        Long mine = resolveCollegeOf(uid);
        if (mine == EMPTY_SCOPE) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号未归属学院，无法确定主办学院");
        }
        return mine;
    }

    /**
     * 读范围（第43课院级收口）：admin = 系统兜底看全量；其余角色（院长/书记/学生管理员/学生/管理岗）
     * 一律收进"本院活动池"。写入 query.filterCollegeId 后由 XML 拼 AND a.college_id = #{...}。
     */
    private void applyScope(ActivityQuery query, Long uid, List<String> roles) {
        if (roles.contains("admin")) {
            return;
        }
        query.setFilterCollegeId(resolveCollegeOf(uid));
    }

    /**
     * 写路径/管理动作的数据范围复核（第43课；踩坑 #22：过了角色闸 ≠ 能动别院的数据）。
     *
     * <p>admin 放行；其他角色要求"活动主办学院 = 操作人学院"。不一致返回 404 而不是 403
     * ——与"活动不存在"同口径，别让外人通过状态码探测别院有没有这场活动。
     */
    private void assertCollegeScope(Long userId, Long activityId, Long activityCollegeId) {
        if (sysUserService.findRoleCodes(userId).contains("admin")) {
            return;
        }
        if (!resolveCollegeOf(userId).equals(activityCollegeId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + activityId);
        }
    }

    /**
     * 写路径的数据范围复核（第 60 课，在院级闸之上再加一层组织闸）。
     *
     * <p>为什么光有院级闸不够：一个学院里有十几个社团，club_leader 之间是同院关系，
     * 院级闸对他们是"全员放行"——甲社团负责人能改乙社团的活动、发乙社团的 PU。
     * 因此对 club_leader 追加组织归属校验：**必须是自己发布的、且绑定了本人负责组织**的活动。
     * 不满足时与"活动不存在"同口径返回 404（防探测，与全项目一致）。
     *
     * @param userId 操作人账号 ID
     * @param roles  操作人角色编码（调用方已查过，避免重复查库）
     * @param a      活动实体
     */
    private void assertWriteScope(Long userId, List<String> roles, ActActivity a) {
        assertCollegeScope(userId, a.getId(), a.getCollegeId());
        if (roles.contains("admin") || roles.contains("student_admin")) {
            return;
        }
        if (userId.equals(a.getPublisherId()) && orgService.isMyManagedUnit(a.getOrgUnitId())) {
            return;
        }
        throw new BusinessException(ErrorCode.NOT_FOUND, "活动不存在: id=" + a.getId());
    }

    /** sys_message.content 是 VARCHAR(500)：超长会 1406 报错并回滚业务，发送前统一截断（H-18） */
    private static String truncate500(String content) {
        if (content == null || content.length() <= 500) {
            return content;
        }
        return content.substring(0, 500);
    }

    /** 跨字段时间校验：报名截止 ≤ 开始时间 &lt; 结束时间（注解只能校验单字段，字段之间的关系要手写） */
    private void validateTimes(ActivityCreate dto) {
        if (!dto.getStartTime().isBefore(dto.getEndTime())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "活动结束时间必须晚于开始时间");
        }
        if (dto.getSignupDeadline().isAfter(dto.getStartTime())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "报名截止时间不能晚于活动开始时间");
        }
    }

    /** 分页兜底：页码 &lt;1 归 1；每页条数默认 10，上限 100（架构文档 9.2 防超大分页） */
    private void applyPaging(ActivityQuery query) {
        int pageNum = (query.getPageNum() == null || query.getPageNum() < 1) ? 1 : query.getPageNum();
        int pageSize = (query.getPageSize() == null || query.getPageSize() < 1) ? 10 : Math.min(query.getPageSize(), 100);
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setOffset((long) (pageNum - 1) * pageSize);
    }

    /** 组装展示文案：编码入库、文案出库（前端不写死中文映射，改文案只改枚举） */
    private void fillTexts(ActivityVO vo) {
        vo.setCategoryText(ActCategory.textOf(vo.getCategory()));
        vo.setStatusText(ActActivityStatus.textOf(vo.getStatus()));
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<ActActivity> recycleActActivityPage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = actActivityMapper.countRecycle();
        List<ActActivity> records = actActivityMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreActActivity(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        if (actActivityMapper.restoreById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
    }

    @Override
    @Transactional
    public void hardDeleteRecycledActivity(Long id) {
        ActActivity activity = actActivityMapper.findByIdAny(id);
        if (activity == null || activity.getDeleted() != 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "已删除活动不存在: id=" + id);
        }
        if (actPuLedgerMapper.countActivitySource(id) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "活动已有 PU 审计流水，不能彻底删除；请保留活动并使用取消流程");
        }
        actSignupMapper.hardDeleteByActivity(id);
        actActivityPuRoleMapper.deleteByActivity(id);
        // 活动专属身份随活动一起清理：全局模板不受影响
        actPuRoleMapper.deleteScopedByActivity(id);
        actCheckinTokenMapper.hardDeleteByActivity(id);
        actActivityMapper.hardDeleteById(id);
    }

}
