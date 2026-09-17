package com.kk.stumanager.modules.award.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.award.dto.AwardApplicationCreate;
import com.kk.stumanager.modules.award.dto.AwardApplicationQuery;
import com.kk.stumanager.modules.award.dto.AwardItemCreate;
import com.kk.stumanager.modules.award.dto.AwardItemQuery;
import com.kk.stumanager.modules.award.dto.AwardResultQuery;
import com.kk.stumanager.modules.award.dto.AwardReviewCreate;
import com.kk.stumanager.modules.award.entity.AwardApplication;
import com.kk.stumanager.modules.award.entity.AwardApplicationStatus;
import com.kk.stumanager.modules.award.entity.AwardItem;
import com.kk.stumanager.modules.award.entity.AwardItemStatus;
import com.kk.stumanager.modules.award.entity.AwardResult;
import com.kk.stumanager.modules.award.entity.AwardResultStatus;
import com.kk.stumanager.modules.award.entity.AwardReview;
import com.kk.stumanager.modules.award.entity.AwardReviewLevel;
import com.kk.stumanager.modules.award.entity.AwardReviewResult;
import com.kk.stumanager.modules.award.mapper.AwardApplicationMapper;
import com.kk.stumanager.modules.award.mapper.AwardItemMapper;
import com.kk.stumanager.modules.award.mapper.AwardResultMapper;
import com.kk.stumanager.modules.award.mapper.AwardReviewMapper;
import com.kk.stumanager.modules.award.service.AwardService;
import com.kk.stumanager.modules.award.vo.AwardApplicationVO;
import com.kk.stumanager.modules.award.vo.AwardItemVO;
import com.kk.stumanager.modules.award.vo.AwardResultVO;
import com.kk.stumanager.modules.assess.entity.AssessResult;
import com.kk.stumanager.modules.assess.service.AssessService;
import com.kk.stumanager.modules.aid.service.AidService;
import com.kk.stumanager.modules.disc.service.DiscService;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 评奖评优业务实现（第 25 课 · 业务规则类模块）。
 *
 * 【本课核心一：跨模块资格校验】（apply 方法）
 *   评奖的三条资格线，全部来自别的模块：
 *     ① 综测排名线 → assessService.findResult(schemeId, studentId) 查总分/排名；
 *     ② 违纪线     → discService.hasActiveDiscipline(studentId) 查未解除处分；
 *     ③ 困难认定线 → aidService.findApprovedDifficultyLevel(studentId) 查认定等级。
 *   【铁律】跨模块只依赖对方的 **Service 接口**，绝不注入对方的 Mapper/表——
 *   接口是契约，表是私产；对方换实现时本模块完全无感（高内聚低耦合）。
 *
 * 【本课核心二：名额竞争】（itemStartPublicity 方法）
 *   候选池（学院复审通过）→ 排序（综测总分降序，无结果排最后；同分先申请优先）→ 取前 quota
 *   → 获奖者置"已获奖"、落选者置"未获奖" → 落 award_result（rank_no=1..N）→ 奖项进公示。
 *   【顺序铁律】先把获奖者改掉，再按"剩余候选态"批量改落选者——反了会把获奖者一起打成未获奖。
 */
@Slf4j
@Service
public class AwardServiceImpl implements AwardService {

    private final AwardItemMapper awardItemMapper;
    private final AwardApplicationMapper awardApplicationMapper;
    private final AwardReviewMapper awardReviewMapper;
    private final AwardResultMapper awardResultMapper;
    private final StuStudentService stuStudentService;   // 跨模块只走接口
    private final EduClassService eduClassService;       // 班级/学院归属
    private final SysUserService sysUserService;         // 角色/学院归属
    private final AssessService assessService;           // 跨模块：综测结果
    private final DiscService discService;               // 跨模块：未解除处分
    private final AidService aidService;                 // 跨模块：困难认定等级
    private final SysMessageService sysMessageService;   // 第 47 课 H-18：评奖通知链（审核/获奖站内信）

    public AwardServiceImpl(AwardItemMapper awardItemMapper,
                            AwardApplicationMapper awardApplicationMapper,
                            AwardReviewMapper awardReviewMapper,
                            AwardResultMapper awardResultMapper,
                            StuStudentService stuStudentService,
                            EduClassService eduClassService,
                            SysUserService sysUserService,
                            AssessService assessService,
                            DiscService discService,
                            AidService aidService,
                            SysMessageService sysMessageService) {
        this.awardItemMapper = awardItemMapper;
        this.awardApplicationMapper = awardApplicationMapper;
        this.awardReviewMapper = awardReviewMapper;
        this.awardResultMapper = awardResultMapper;
        this.stuStudentService = stuStudentService;
        this.eduClassService = eduClassService;
        this.sysUserService = sysUserService;
        this.assessService = assessService;
        this.discService = discService;
        this.aidService = aidService;
        this.sysMessageService = sysMessageService;
    }

    // ============================================================
    // 方法 1：itemPage —— 奖项分页
    // ============================================================
    @Override
    public PageResult<AwardItemVO> itemPage(AwardItemQuery query) {

        // ── ① 分页兜底 + 偏移量（全项目统一口径）──────────────────
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
        if (query.getPageSize() > 100) {
            query.setPageSize(100);
        }
        // 【知识点】offset 必须强转 long：级个 int 相乘在大页码时溢出成负数，LIMIT 负数直接报错
        query.setOffset((long) (query.getPageNum() - 1) * query.getPageSize());

        // ── ①.5 学院范围（第 43 课"奖项院级化"）────────────────────
        // 奖项不再全校共享：admin=全量（系统兜底），其余角色（院长/书记/辅导员/学生）只见本院奖项。
        // 拿不到归属学院一律落 -1（恒不匹配）——空范围绝不放行全量（踩坑 #22 口径）。
        Long pageUserId = StpUtil.getLoginIdAsLong();
        if (!sysUserService.findRoleCodes(pageUserId).contains("admin")) {
            SysUser pageMe = sysUserService.findById(pageUserId);
            query.setFilterCollegeId(pageMe.getCollegeId() != null ? pageMe.getCollegeId() : -1L);
        }

        // ── ② 总数 ────────────────────────────────────────────────
        long total = awardItemMapper.findCountByQuery(query);

        // ── ③ 当前页 + 三个文案翻译（类型/级别/状态）──────────────
        // appliedCount 已由 XML 相关子查询带出；文案用私有助手翻译（code 进库、text 出库）
        List<AwardItemVO> records = awardItemMapper.findByQuery(query).stream()
                .map(vo -> {
                    vo.setItemTypeText(itemTypeText(vo.getItemType()));
                    vo.setAwardLevelText(awardLevelText(vo.getAwardLevel()));
                    vo.setStatusText(itemStatusText(vo.getStatus()));
                    return vo;
                }).toList();
        return new PageResult<>(total, records);
    }

    // ============================================================
    // 方法 2：itemSave —— 新建/编辑奖项（id null=新建，否则编辑）
    // ============================================================
    // 【知识点：一处入口级种语义】"新建或编辑"合成一个方法很常见（前端一个表单），
    // 用 id 是否为空分流；但**校验不同**：编辑多一条"必须还是草稿"（已发布的奖项不许改规则）。
    @Override
    @Transactional
    public Long itemSave(AwardItemCreate dto) {

        // ── ① 角色闸：奖项管理（dean 恒放行 + admin 兜底）──────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "dean", "奖项管理由院长操作");

        // ── ② 日期合法性：截止不能早于开始 ────────────────────────
        if (dto.getApplyEnd().isBefore(dto.getApplyStart())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "申报截止日期不能早于开始日期");
        }

        // ── ③ 条件自洽性：配了排名要求就必须指定综测方案 ───────────
        // 【知识点】这是"条件之间的依赖校验"——单字段都合法，组合起来无意义。
        // 不做这层校验，申请时那条综测线会静默跳过，老师会以为"排名要求没生效"。
        boolean needRank = dto.getMaxClassRank() != null || dto.getMaxCollegeRank() != null;
        if (needRank && dto.getAssessSchemeId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "配置了排名要求就必须指定综测方案");
        }

        // ── ④ 新建：组装实体落库（status 由 SQL 写死 0 草稿）────────
        if (dto.getId() == null) {
            AwardItem item = new AwardItem();
            copyItemFields(item, dto);
            // 第 43 课"奖项院级化"：学院归属由服务端决定，前端说了不算——
            //   admin（系统兜底）必须显式指定主办学院；dean 恒落本院（防"替别的学院建奖"越权）。
            List<String> itemRoles = sysUserService.findRoleCodes(userId);
            if (itemRoles.contains("admin")) {
                if (dto.getCollegeId() == null) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "admin 建奖项必须指定主办学院");
                }
                item.setCollegeId(dto.getCollegeId());
            } else {
                SysUser me = sysUserService.findById(userId);
                if (me.getCollegeId() == null) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST, "当前账号未配置归属学院，无法建奖项");
                }
                item.setCollegeId(me.getCollegeId());
            }
            item.setCreateTime(LocalDateTime.now());
            awardItemMapper.insert(item);
            log.info("用户[{}] 新建奖项[{}] id={}", userId, item.getItemName(), item.getId());
            return item.getId();
        }

        // ── ⑤ 编辑：存在性 + 学院归属 + 仅草稿可改 ──────────────────
        AwardItem exist = awardItemMapper.findById(dto.getId());
        if (exist == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + dto.getId());
        }
        assertItemCollege(userId, exist);   // 第 43 课：跨院编辑拦截（防探测口径）
        if (exist.getStatus() != AwardItemStatus.DRAFT.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有草稿状态的奖项可以编辑");
        }
        AwardItem item = new AwardItem();
        item.setId(dto.getId());
        copyItemFields(item, dto);
        awardItemMapper.update(item);
        log.info("用户[{}] 编辑奖项[{}] id={}", userId, dto.getItemName(), dto.getId());
        return dto.getId();
    }

    // ============================================================
    // 方法 3：itemDelete —— 删除奖项（引用保护）
    // ============================================================
    // 【知识点：删除的三层安全阀】
    //   ① 状态阀：只有草稿能删（已申报的奖项承载了申请数据）；
    //   ② 引用阀：有申请就禁止删（否则申请成了孤儿）；
    //   ③ 软删：deleted=1，不物理删除（数据可追溯）。
    @Override
    @Transactional
    public void itemDelete(Long id) {

        // ── ① 角色闸 ──────────────────────────────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "dean", "奖项管理由院长操作");

        // ── ② 存在性 + 状态阀 ─────────────────────────────────────
        // 【为什么允许"草稿"和"已取消"级种】已取消的奖项可能从未产生申请（可以清掉），
        // 也可能已经有申请（被下面的引用阀拦住）——状态阀放开、引用阀兜底，
        // 否则"取消后想删除"永远做不到（申请态又不许删）。
        AwardItem item = awardItemMapper.findById(id);
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + id);
        }
        assertItemCollege(userId, item);   // 第 43 课：跨院删除拦截
        if (item.getStatus() != AwardItemStatus.DRAFT.getCode()
                && item.getStatus() != AwardItemStatus.CANCELED.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有草稿或已取消的奖项可以删除");
        }

        // ── ③ 引用阀：已有申请则拒绝 ──────────────────────────────
        if (awardApplicationMapper.countByItemId(id) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该奖项已有申请记录，不能删除");
        }

        // ── ④ 软删 ────────────────────────────────────────────────
        awardItemMapper.softDelete(id);
        log.info("用户[{}] 删除奖项 id={}", userId, id);
    }

    // ============================================================
    // 方法 4~6：奖项状态流转（发布/开始审核/取消 三个动作共用私有助手 transitItem）
    // ============================================================
    // 【知识点：把"重复的校验"抽成 helper】
    //   各动作的校验骨架完全一样（角色闸 → 存在性 → 状态机合法性 → 改状态），
    //   差别只在"目标状态"和"额外前置校验"。所以抽 transitItem(id, target) 当零件，
    //   业务方法只剩"语义 + 额外校验"——**方法名讲业务，helper 管流程**。
    @Override
    public void itemPublish(Long id) {

        // ── ① 额外前置校验：申报截止日期已过就不许发布 ─────────────
        AwardItem item = awardItemMapper.findById(id);
        if (item != null && item.getApplyEnd().isBefore(LocalDate.now())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "申报截止日期已过，无法发布");
        }

        // ── ② 状态机流转：草稿(0) → 申报中(1) ─────────────────────
        transitItem(id, AwardItemStatus.APPLYING, "发布奖项");
    }

    @Override
    public void itemStartReview(Long id) {

        // ── 状态机流转：申报中(1) → 学院复审中(3)（第 44 课项 9 单级审核）──
        // 【第 44 课项 9】原"开始学院审核(1→2) + 开始学院复审(2→3)"两步合并为这一个动作；
        // 历史停在"学院初审中(2)"的奖项走同一条旧边 2→3 也能推进（转移表新旧边并存）。
        transitItem(id, AwardItemStatus.FINAL_REVIEW, "开始审核");
    }

    @Override
    public void itemCancel(Long id) {

        // ── 状态机流转：申报中/学院审核中/学院复审中 → 已取消(6) ───
        // 公示后不可取消由状态机转移表兜底（PUBLICITY 的出边只有 FINISHED）
        transitItem(id, AwardItemStatus.CANCELED, "取消奖项");
    }

    // ============================================================
    // 方法 7：itemStartPublicity —— ★定名单 + 进公示（名额竞争）
    // ============================================================
    // 【知识点：名额竞争的三步】
    //   ① 候选池：本项目下"学院复审通过(status=3)"的申请（可能多于名额）；
    //   ② 排序键：综测总分降序（无综测结果排最后）→ 申请 id 升序（先申请优先）；
    //   ③ 取前 quota：获奖者写 award_result + 置"已获奖"，其余置"未获奖"。
    // 【性能】综测结果用 assessService.findResults(schemeId) **一次查全**建 Map，
    //   绝不在排序比较器里逐个调 findResult——那是 N+1（候选 100 人 = 100 次查库）。
    @Override
    @Transactional
    public void itemStartPublicity(Long id) {

        // ── ① 角色闸：定名单（dean/secretary；admin 兜底）──────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("dean", "secretary"), "定名单由院长/书记操作");

        // ── ② 存在性 + 状态机校验（必须处于学院复审中(3)）──────────
        // 【第 47 课 H-03】用 SELECT ... FOR UPDATE 锁住奖项行：并发"定名单"在此串行化，
        // 后到者拿到的是已推进后的状态，会被下面的状态机/CAS 拦下，不会重复落 award_result。
        AwardItem item = awardItemMapper.findByIdForUpdate(id);
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + id);
        }
        assertItemCollege(userId, item);   // 第 43 课：跨院定名单拦截
        if (!AwardItemStatus.of(item.getStatus()).canTransitTo(AwardItemStatus.PUBLICITY)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "当前状态不能定名单（须处于审核中）");
        }

        // ── ③ 候选池：学院复审通过的申请 ───────────────────────────
        List<AwardApplication> candidates = awardApplicationMapper
                .findByItemAndStatus(id, AwardApplicationStatus.FINAL_PASS.getCode());
        if (candidates.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有审核通过的申请，无法定名单");
        }

        // ── ④ 排序键：先一次查全综测结果，建 Map<studentId, 总分> ───
        // 【知识点】跨模块批量取数 + 内存建索引：一次查询换掉 N 次查询。
        Map<Long, BigDecimal> scoreMap = new HashMap<>();
        if (item.getAssessSchemeId() != null) {
            for (AssessResult r : assessService.findResults(item.getAssessSchemeId())) {
                if (r.getStatus() != null && r.getStatus() >= 1) {   // 只用已发布以上的结果
                    scoreMap.put(r.getStudentId(), r.getTotalScore());
                }
            }
        }

        // ── ⑤ 排序 + 取前 quota（比较器链：总分降序 → id 升序）─────
        // 【知识点】Comparator.comparing(取键, nullsLast(reverseOrder()))：
        // 无综测结果（null）永远排最后，不会因为 null 抛 NPE、也不会误排到第一。
        candidates.sort(Comparator
                .comparing((AwardApplication a) -> scoreMap.get(a.getStudentId()),
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(AwardApplication::getId));
        int quota = Math.min(item.getQuota(), candidates.size());
        List<AwardApplication> winners = candidates.subList(0, quota);

        // ── ⑥ 清旧 + 落获奖结果（幂等：重复定名单不会叠加）─────────
        awardResultMapper.deleteByItemId(id);
        List<AwardResult> results = new ArrayList<>();
        for (int i = 0; i < winners.size(); i++) {
            AwardApplication app = winners.get(i);
            AwardResult result = new AwardResult();
            result.setItemId(id);
            result.setApplicationId(app.getId());
            result.setStudentId(app.getStudentId());
            result.setRankNo(i + 1);
            result.setCreateTime(LocalDateTime.now());
            results.add(result);
        }
        if (!results.isEmpty()) {
            awardResultMapper.insertBatch(results);
        }

        // ── ⑦ 状态推进：先获奖者、再落选者（顺序铁律，反了全成未获奖）─
        // 【第 47 课 H-04】获奖者批量置状态必须带 fromStatus=FINAL_PASS：
        // 并发下已被别人改走状态的申请不会被二次覆盖；影响行数与获奖人数不符 → 400 回滚整单。
        List<Long> winnerIds = winners.stream().map(AwardApplication::getId).toList();
        if (!winnerIds.isEmpty()) {
            int winnersUpdated = awardApplicationMapper.updateStatusByIds(winnerIds,
                    AwardApplicationStatus.FINAL_PASS.getCode(),
                    AwardApplicationStatus.AWARDED.getCode());
            if (winnersUpdated != winnerIds.size()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "获奖名单已变更，请刷新后重试");
            }
        }
        // 落选者：按"仍是候选态"批量改（获奖者已不在 fromStatus，不会误伤）
        awardApplicationMapper.updateStatusByItemAndStatus(id,
                AwardApplicationStatus.FINAL_PASS.getCode(),
                AwardApplicationStatus.NOT_AWARDED.getCode());

        // ── ⑧ 奖项进公示（3 → 4；CAS，0 行说明已被并发处理）─────────
        // 【第 47 课 H-03】用读取时的 status 作前置条件，并发定名单只有一个能推进奖项状态。
        if (awardItemMapper.updateStatusIf(id, item.getStatus(),
                AwardItemStatus.PUBLICITY.getCode()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录已被处理，请刷新后重试");
        }

        // ── ⑨ 通知链（第 47 课 H-18）：获奖者发"获奖公示"、落选者发"未获奖" ──
        // 与业务同事务；学生没有登录账号（userId 为空）则跳过——绝不因 NOT NULL 打回滚主事务。
        notifyPublicityResult(item.getItemName(), candidates, winnerIds);
        log.info("奖项[{}]定名单完成：候选 {} 人，获奖 {} 人", id, candidates.size(), winners.size());
    }

    /**
     * 定名单通知链（第 47 课 H-18）：获奖者"获奖公示"、落选者"未获奖"。
     *
     * 批量查档案建 studentId → userId 索引（避免循环查库的 N+1）；
     * userId 为空（档案未绑登录账号）直接跳过，不让站内信的 NOT NULL 约束把主事务打回滚。
     */
    private void notifyPublicityResult(String itemName, List<AwardApplication> candidates, List<Long> winnerIds) {
        List<Long> studentIds = candidates.stream().map(AwardApplication::getStudentId).distinct().toList();
        Map<Long, Long> userIdByStudent = new HashMap<>();
        for (StuStudent s : stuStudentService.findByIds(studentIds)) {
            if (s.getUserId() != null) {
                userIdByStudent.put(s.getId(), s.getUserId());
            }
        }
        Set<Long> winnerApplicationIds = new HashSet<>(winnerIds);
        for (AwardApplication app : candidates) {
            Long studentUserId = userIdByStudent.get(app.getStudentId());
            if (studentUserId == null) {
                continue;   // 无登录账号：跳过通知，不阻断业务
            }
            if (winnerApplicationIds.contains(app.getId())) {
                sysMessageService.sendMessage(studentUserId, "获奖公示",
                        "你申报的奖项「" + itemName + "」已进入公示，恭喜获奖。");
            } else {
                sysMessageService.sendMessage(studentUserId, "未获奖",
                        "你申报的奖项「" + itemName + "」未获得名额，感谢参与。");
            }
        }
    }

    // ============================================================
    // 方法 8：itemFinish —— 发文结束（公示中→已结束，结果生效）
    // ============================================================
    @Override
    @Transactional
    public void itemFinish(Long id, String docNo) {

        // ── ① 角色闸：dean/secretary ──────────────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("dean", "secretary"), "发文由院长/书记操作");

        // ── ② 存在性 + 状态机校验（必须处于公示中(4)）──────────────
        AwardItem item = awardItemMapper.findById(id);
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + id);
        }
        assertItemCollege(userId, item);   // 第 43 课：跨院发文拦截
        if (!AwardItemStatus.of(item.getStatus()).canTransitTo(AwardItemStatus.FINISHED)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "只有公示中的奖项可以发文结束");
        }

        // ── ③ 结果生效：公示中(1) → 已生效(2) + 回填发文号 ─────────
        int updated = awardResultMapper.updateEffective(id, docNo);
        if (updated == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有公示中的名单，请先开始公示");
        }

        // ── ④ 奖项 4 → 5 已结束（CAS：带读取时的状态）───────────────
        // 【第 47 课 H-03】并发"发文结束"只有一个能推进，0 行 → 400 回滚。
        if (awardItemMapper.updateStatusIf(id, item.getStatus(),
                AwardItemStatus.FINISHED.getCode()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录已被处理，请刷新后重试");
        }
        log.info("用户[{}] 奖项[{}]发文结束 docNo={}", userId, id, docNo);
    }

    // ============================================================
    // 方法 9：resultPublicize —— 开始公示（结果 0→1，奖项级批量）
    // ============================================================
    @Override
    @Transactional
    public void resultPublicize(Long itemId) {

        // ── ① 角色闸：dean/secretary ──────────────────────────────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("dean", "secretary"), "公示由院长/书记操作");

        // ── ② 奖项存在 + 必须已定名单（公示中(4)）──────────────────
        AwardItem item = awardItemMapper.findById(itemId);
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + itemId);
        }
        assertItemCollege(userId, item);   // 第 43 课：跨院结果公示拦截
        if (item.getStatus() != AwardItemStatus.PUBLICITY.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "奖项尚未进入公示阶段");
        }

        // ── ③ 结果 0→1 + 写公示期（今天起 7 天）────────────────────
        // 【知识点】一条 UPDATE 同时改状态和日期，不会出现"状态变了但日期没写"的中间态。
        LocalDate today = LocalDate.now();
        int updated = awardResultMapper.updatePublicize(itemId, today, today.plusDays(7));
        if (updated == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "没有待公示的名单（可能已公示过）");
        }
        log.info("用户[{}] 奖项[{}]开始公示 {} ~ {}", userId, itemId, today, today.plusDays(7));
    }

    // ============================================================
    // 方法 10：apply —— ★申请/推荐（跨模块资格自动校验）
    // ============================================================
    // 【校验顺序有讲究】角色闸 → 奖项状态/窗口 → 学生范围 → 申请方式匹配 →
    // 重复申请 → 三条资格线。原则：**便宜的先查、贵的后查；普遍的先拦、特定的后拦**。
    @Override
    @Transactional
    public Long apply(AwardApplicationCreate dto) {

        // ── ① 角色闸：学生自荐 / 辅导员推荐（dean 恒放行兜底）──────
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("counselor", "student", "student_admin"), "仅学生自荐或辅导员推荐");

        // ── ② 奖项存在 + 申报中 + 窗口期内 ─────────────────────────
        AwardItem item = awardItemMapper.findById(dto.getItemId());
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + dto.getItemId());
        }
        if (item.getStatus() != AwardItemStatus.APPLYING.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "奖项不在申报期（须为申报中状态）");
        }
        LocalDate today = LocalDate.now();
        if (today.isBefore(item.getApplyStart())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "申报尚未开始");
        }
        if (today.isAfter(item.getApplyEnd())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "申报已截止");
        }

        // ── ③ 学生存在 + 写路径数据范围复核 ────────────────────────
        // 【学生自荐】不传 studentId → 从登录态推导自己的档案；推导不出来说明不是学生
        Long targetStudentId = dto.getStudentId();
        if (targetStudentId == null) {
            StuStudent self = stuStudentService.findByUserId(userId);
            if (self == null) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "学生档案不存在，无法自荐");
            }
            targetStudentId = self.getId();
        }
        StuStudent student = stuStudentService.findByIdAny(targetStudentId);
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在: id=" + targetStudentId);
        }
        assertStudentInScope(userId, student.getUserId(), student.getClassId());

        // ── ③.5 学院一致性（第 43 课"奖项院级化"）────────────────────
        // 学生的学院必须等于奖项的主办学院：列表已按学院过滤，这里防"任意 itemId 直接打接口"跨院申请。
        // 口径=防探测：跨院与不存在同回 404，不给探测者"存在但无权限"的信息。
        Long studentCollegeId = student.getClassId() == null ? null
                : eduClassService.findById(student.getClassId()).getCollegeId();
        if (studentCollegeId == null || !studentCollegeId.equals(item.getCollegeId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + dto.getItemId());
        }

        // ── ④ 申请方式与角色匹配 ──────────────────────────────────
        // 【知识点】"谁能用什么方式申请"是业务规则：学生只能自荐（applyType=1），
        // 推荐（applyType=2）必须教师侧发起。
        List<String> roles = sysUserService.findRoleCodes(userId);
        boolean teacherSide = roles.contains("counselor") || roles.contains("secretary")
                || roles.contains("dean");
        if (dto.getApplyType() == 2 && !teacherSide) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "只有辅导员/书记可以推荐");
        }
        if (dto.getApplyType() == 1 && !student.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "学生只能为自己申请");
        }

        // ── ⑤ 重复申请拦截（唯一键是最后防线）──────────────────────
        if (awardApplicationMapper.findByItemAndStudent(dto.getItemId(), targetStudentId) != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该学生已申请此奖项，不能重复申请");
        }

        // ── ⑥ ★资格线一：无未解除处分（跨模块 disc）────────────────
        if (item.getRequireNoDiscipline() != null && item.getRequireNoDiscipline() == 1
                && discService.hasActiveDiscipline(targetStudentId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该生存在未解除的处分，不符合评选条件");
        }

        // ── ⑦ ★资格线二：已通过困难认定（跨模块 aid）───────────────
        if (item.getRequireDifficulty() != null && item.getRequireDifficulty() == 1
                && aidService.findApprovedDifficultyLevel(targetStudentId) == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该生未通过困难认定，不符合评选条件");
        }

        // ── ⑧ ★资格线三：综测排名（跨模块 assess）──────────────────
        // 【知识点】三种"不满足"要分开报错，否则学生不知道是没算、没发布、还是排名不够。
        if (item.getAssessSchemeId() != null) {
            AssessResult result = assessService.findResult(item.getAssessSchemeId(), targetStudentId);
            if (result == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "该生无综测结果，不符合评选条件");
            }
            if (result.getStatus() == null || result.getStatus() < 1) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "综测结果尚未发布，暂不能评奖");
            }
            if (item.getMaxClassRank() != null && result.getClassRank() != null
                    && result.getClassRank() > item.getMaxClassRank()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST,
                        "班级排名未达要求（要求前 " + item.getMaxClassRank() + " 名）");
            }
            if (item.getMaxCollegeRank() != null && result.getCollegeRank() != null
                    && result.getCollegeRank() > item.getMaxCollegeRank()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST,
                        "学院排名未达要求（要求前 " + item.getMaxCollegeRank() + " 名）");
            }
        }

        // ── ⑨ 落库（推荐人才写 recommendBy）────────────────────────
        AwardApplication application = new AwardApplication();
        application.setItemId(dto.getItemId());
        application.setStudentId(targetStudentId);
        application.setApplyType(dto.getApplyType());
        application.setReason(dto.getReason());
        application.setMaterials(dto.getMaterials());
        application.setRecommendBy(dto.getApplyType() == 2 ? userId : null);
        application.setCreateTime(LocalDateTime.now());
        awardApplicationMapper.insert(application);
        log.info("用户[{}] 申请奖项[{}] 学生={} 申请id={}", userId, dto.getItemId(),
                targetStudentId, application.getId());
        return application.getId();
    }

    // ============================================================
    // 方法 11：applicationPage —— 申请分页（数据范围）
    // ============================================================
    @Override
    public PageResult<AwardApplicationVO> applicationPage(AwardApplicationQuery query) {

        // ── ① 分页兜底 ────────────────────────────────────────────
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

        // ── ② 数据范围（读路径）───────────────────────────────────
        applyApplicationScope(query);

        // ── ③ 总数 + 当前页 + 文案翻译 ─────────────────────────────
        long total = awardApplicationMapper.findCountByQuery(query);
        List<AwardApplicationVO> records = awardApplicationMapper.findByQuery(query).stream()
                .map(vo -> {
                    vo.setApplyTypeText(applyTypeText(vo.getApplyType()));
                    vo.setStatusText(applicationStatusText(vo.getStatus()));
                    return vo;
                }).toList();
        return new PageResult<>(total, records);
    }

    // ============================================================
    // 方法 12：review —— ★单级审核（第 44 课项 9：一次审批定结果）
    // ============================================================
    // 【第 44 课项 9】原"学院审核 + 学院复审"两级合并为一级：学生/辅导员申报后，
    //   书记/院长点一次"通过/驳回"直接定结果——通过→复审通过(3) 进候选池，驳回→复审驳回(4) 终态。
    //   入参 reviewLevel 保留字段但已无效（兼容旧调用，服务端不再据其分流）。
    // 【知识点：两级合并一级怎么改状态机】不动任何码值，只在转移表加 0→3/4 两条新边；
    //   旧边（0→1/2、1→3/4）保留，历史数据仍能被一次审批收尾——见 AwardApplicationStatus 注释。
    @Override
    @Transactional
    public void review(AwardReviewCreate dto) {

        // ── ① 角色闸：单级审核由 dean/secretary 操作（admin/dean 在 requireAnyRole 内恒放行）──
        Long userId = StpUtil.getLoginIdAsLong();
        requireAnyRole(userId, List.of("dean", "secretary"), "评奖审核由院长/书记操作");

        // ── ② 申请存在 ────────────────────────────────────────────
        AwardApplication application = awardApplicationMapper.findById(dto.getApplicationId());
        if (application == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "申请不存在: id=" + dto.getApplicationId());
        }

        // ── ③ 复核学生范围（本院）──────────────────────────────────
        // 【第 35 课修正】数据范围最高到院级：跨院 dean/secretary 也不能审他院申请
        //（admin 在 assertStudentInScope 内部放行）。
        StuStudent student = stuStudentService.findByIdAny(application.getStudentId());
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生档案不存在");
        }
        assertStudentInScope(userId, student.getUserId(), student.getClassId());

        // ── ④ 目标状态 = 审核结论的映射 + 申请状态机校验 ────────────
        // 通过→复审通过(3)、驳回→复审驳回(4)，与层级无关（reviewLevel 入参被忽略）。
        // 可审的前置状态 = 转移表说了算：待审核(0)（新流程）或学院通过(1)（历史数据）。
        AwardReviewResult result = AwardReviewResult.of(dto.getResult());
        AwardApplicationStatus target = result == AwardReviewResult.PASS
                ? AwardApplicationStatus.FINAL_PASS : AwardApplicationStatus.FINAL_REJECT;
        if (!AwardApplicationStatus.of(application.getStatus()).canTransitTo(target)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "当前申请状态不允许审核（仅待审核/学院通过（历史）的申请可审批）");
        }

        // ── ⑤ 奖项必须处于审核阶段 ────────────────────────────────
        // 【知识点】申请状态机与奖项状态机是**两条独立的线**，审核时必须同时满足。
        // 初审中(2) 或 复审中(3) 都允许审批：单级审核产出的奖项恒为 3，
        // 放行 2 只是为了兼容改造时仍停在"学院初审中"的历史奖项。
        AwardItem item = awardItemMapper.findById(application.getItemId());
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + application.getItemId());
        }
        assertItemCollege(userId, item);   // 第 43 课：只能审本院奖项的申请
        if (item.getStatus() != AwardItemStatus.FIRST_REVIEW.getCode()
                && item.getStatus() != AwardItemStatus.FINAL_REVIEW.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "奖项不在审核阶段");
        }

        // ── ⑥ 写审核记录（append-only）+ 推状态 ────────────────────
        // 层级统一落 FINAL(2)：与结论状态 3复审通过/4复审驳回 对齐（入参 reviewLevel 无效）。
        AwardReview review = new AwardReview();
        review.setApplicationId(dto.getApplicationId());
        review.setReviewLevel(AwardReviewLevel.FINAL.getCode());
        review.setReviewerId(userId);
        review.setResult(dto.getResult());
        review.setOpinion(dto.getOpinion());
        review.setCreateTime(LocalDateTime.now());
        awardReviewMapper.insert(review);
        // 状态 CAS（第 36 课）：带读取时的状态做条件，影响行数 0 = 该申请已被并发审核
        // → 抛错回滚（审核记录也不留）。顺序重复审批先被 ④ 的状态机拦下，CAS 兜的是并发场景。
        if (awardApplicationMapper.updateStatusIf(dto.getApplicationId(),
                application.getStatus(), target.getCode()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该申请已被审核，请刷新后重试");
        }

        // ── ⑦ 通知链（第 47 课 H-18）：审核结论站内信通知学生 ─────────
        // 与业务同事务；发送前判 userId 非空（档案未绑账号则跳过，不让 NOT NULL 打回滚主事务）。
        if (student.getUserId() != null) {
            boolean pass = result == AwardReviewResult.PASS;
            sysMessageService.sendMessage(student.getUserId(),
                    pass ? "评奖审核通过" : "评奖审核未通过",
                    pass ? "你申报的奖项「" + item.getItemName() + "」已通过审核，进入候选名单。"
                         : "你申报的奖项「" + item.getItemName() + "」未通过审核。");
        }
        log.info("用户[{}] 审核申请[{}] 结论={} → {}",
                userId, dto.getApplicationId(), result.getText(), target.getText());
    }

    // ============================================================
    // 方法 13：resultPage —— 结果分页（数据范围 + 学生仅见已公示）
    // ============================================================
    @Override
    public PageResult<AwardResultVO> resultPage(AwardResultQuery query) {

        // ── ① 分页兜底 ────────────────────────────────────────────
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

        // ── ② 数据范围（读路径；学生附带 publicizedOnly）───────────
        applyResultScope(query);

        // ── ③ 总数 + 当前页 + 文案翻译 ─────────────────────────────
        long total = awardResultMapper.findCountByQuery(query);
        List<AwardResultVO> records = awardResultMapper.findByQuery(query).stream()
                .map(vo -> {
                    vo.setStatusText(resultStatusText(vo.getStatus()));
                    return vo;
                }).toList();
        return new PageResult<>(total, records);
    }

    // ============================================================
    // 私有助手（第六轮出现的同构零件——aid/disc/leave/party/assess/award 一模一样）
    // ============================================================

    /** 奖项状态流转（发布/开始审核/取消 三个动作共用）：角色闸 → 存在性 → 学院归属 → 状态机合法性 → 改状态 */
    private void transitItem(Long id, AwardItemStatus target, String action) {
        Long userId = StpUtil.getLoginIdAsLong();
        requireRole(userId, "dean", action + "由院长操作");
        AwardItem item = awardItemMapper.findById(id);
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + id);
        }
        assertItemCollege(userId, item);   // 第 43 课：奖项院级化，跨院流转拦截
        AwardItemStatus current = AwardItemStatus.of(item.getStatus());
        if (!current.canTransitTo(target)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "当前状态[" + current.getText() + "]不能流转为[" + target.getText() + "]");
        }
        // 【第 47 课 H-03】CAS：带读取时的状态做前置条件，并发流转只有一方生效（0 行 → 400）
        if (awardItemMapper.updateStatusIf(id, current.getCode(), target.getCode()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该记录已被处理，请刷新后重试");
        }
        log.info("用户[{}] {} id={}：{} → {}", userId, action, id, current.getText(), target.getText());
    }

    /** DTO → 实体字段搬运（新建/编辑共用） */
    private void copyItemFields(AwardItem item, AwardItemCreate dto) {
        item.setItemName(dto.getItemName());
        item.setItemType(dto.getItemType());
        item.setAwardLevel(dto.getAwardLevel());
        item.setAmount(dto.getAmount());
        item.setQuota(dto.getQuota());
        item.setAcademicYear(dto.getAcademicYear());
        item.setApplyStart(dto.getApplyStart());
        item.setApplyEnd(dto.getApplyEnd());
        item.setAssessSchemeId(dto.getAssessSchemeId());
        item.setMaxClassRank(dto.getMaxClassRank());
        item.setMaxCollegeRank(dto.getMaxCollegeRank());
        item.setRequireNoDiscipline(dto.getRequireNoDiscipline());
        item.setRequireDifficulty(dto.getRequireDifficulty());
        item.setRemark(dto.getRemark());
    }

    /**
     * 奖项学院归属复核（第 43 课"奖项院级化"）：admin 放行，其余角色只能动本院奖项。
     *
     * 不一致时按"防探测"口径回 404（与"奖项不存在"同文案）——不告诉越权者"这奖存在但在别的学院"。
     */
    private void assertItemCollege(Long userId, AwardItem item) {
        if (sysUserService.findRoleCodes(userId).contains("admin")) {
            return;
        }
        SysUser me = sysUserService.findById(userId);
        if (me.getCollegeId() == null || !me.getCollegeId().equals(item.getCollegeId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "奖项不存在: id=" + item.getId());
        }
    }

    /** 单角色闸：admin/dean 恒放行；命中 roleCode 即放行 */
    private void requireRole(Long userId, String roleCode, String message) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin") || roles.contains("dean") || roles.contains(roleCode)) return;
        throw new BusinessException(ErrorCode.FORBIDDEN, message);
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

    /** 写路径数据范围复核：dean/书记本院、辅导员本班、学生本人 */
    private void assertStudentInScope(Long userId, Long studentUserId, Long classId) {
        List<String> roles = sysUserService.findRoleCodes(userId);
        if (roles.contains("admin")) return;   // admin = 系统最高权限：全量数据范围
        if (roles.contains("dean") || roles.contains("secretary")) {
            SysUser me = sysUserService.findById(userId);
            if (me.getCollegeId() != null && classId != null) {
                EduClassVO clazz = eduClassService.findById(classId);
                if (clazz != null && me.getCollegeId().equals(clazz.getCollegeId())) return;
            }
        }
        if (roles.contains("counselor")) {
            if (classId != null && eduClassService.findClassIdsByCounselorId(userId).contains(classId)) return;
        }
        if (studentUserId.equals(userId)) return;
        throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作该学生");
    }

    /** 读路径数据范围：申请列表 */
    private void applyApplicationScope(AwardApplicationQuery query) {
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
        StuStudent student = stuStudentService.findByUserId(userId);
        query.setUserId(student != null ? student.getId() : -1L);
    }

    /** 读路径数据范围：结果列表（学生仅见已公示） */
    private void applyResultScope(AwardResultQuery query) {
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
        StuStudent student = stuStudentService.findByUserId(userId);
        query.setUserId(student != null ? student.getId() : -1L);
        query.setPublicizedOnly(true);
    }

    /**
     * 辅导员班级范围：没带班时返回 [-1]（恒不匹配），**不能返回空列表**。
     * 【踩坑 #22 的"空范围 = 全范围"陷阱】XML 里写的是
     * `&lt;if test="classIds != null and classIds.size() &gt; 0"&gt;`——空列表让条件不成立、
     * 整个范围过滤被跳过 = 辅导员看到跨院数据。空范围必须显式变成"不可能匹配的值"。
     */
    private List<Long> classScopeOrNone(Long userId) {
        // 第 36 课：实现收敛到 EduClassService.findClassIdsOrNone（7 个模块曾各抄一份，已出现行为漂移）
        return eduClassService.findClassIdsOrNone(userId);
    }

    /** 奖项类型文案 */
    private String itemTypeText(Integer code) {
        if (code == null) return "";
        return switch (code) {
            case 1 -> "奖学金";
            case 2 -> "荣誉称号";
            case 3 -> "单项奖";
            default -> "未知";
        };
    }

    /** 奖项级别文案 */
    private String awardLevelText(Integer code) {
        if (code == null) return "";
        return switch (code) {
            case 1 -> "国家级";
            case 2 -> "省级";
            case 3 -> "校级";
            case 4 -> "院级";
            default -> "未知";
        };
    }

    /** 申请方式文案 */
    private String applyTypeText(Integer code) {
        if (code == null) return "";
        return switch (code) {
            case 1 -> "自荐";
            case 2 -> "辅导员推荐";
            default -> "未知";
        };
    }

    /** 奖项状态文案（未知码走兜底，不抛异常——列表展示不能因为脏数据整体 500） */
    private String itemStatusText(Integer code) {
        if (code == null) return "";
        try {
            return AwardItemStatus.of(code).getText();
        } catch (IllegalArgumentException e) {
            return "未知";
        }
    }

    /** 申请状态文案 */
    private String applicationStatusText(Integer code) {
        if (code == null) return "";
        try {
            return AwardApplicationStatus.of(code).getText();
        } catch (IllegalArgumentException e) {
            return "未知";
        }
    }

    /** 结果状态文案 */
    private String resultStatusText(Integer code) {
        if (code == null) return "";
        try {
            return AwardResultStatus.of(code).getText();
        } catch (IllegalArgumentException e) {
            return "未知";
        }
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<AwardItem> recycleAwardItemPage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = awardItemMapper.countRecycle();
        List<AwardItem> records = awardItemMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restoreAwardItem(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        if (awardItemMapper.restoreById(id) == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
    }

}