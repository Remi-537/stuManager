package com.kk.stumanager.modules.activity.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.utils.AcademicYearUtils;
import com.kk.stumanager.modules.activity.dto.PuIssueRequest;
import com.kk.stumanager.modules.activity.entity.ActActivity;
import com.kk.stumanager.modules.activity.entity.ActActivityStatus;
import com.kk.stumanager.modules.activity.entity.ActPuLedger;
import com.kk.stumanager.modules.activity.entity.ActSignupStatus;
import com.kk.stumanager.modules.activity.entity.PuLedgerStatus;
import com.kk.stumanager.modules.activity.mapper.ActPuLedgerMapper;
import com.kk.stumanager.modules.activity.mapper.ActSignupMapper;
import com.kk.stumanager.modules.activity.service.ActivityAccessGuard;
import com.kk.stumanager.modules.activity.service.ActivityPuService;
import com.kk.stumanager.modules.activity.vo.PuLedgerVO;
import com.kk.stumanager.modules.activity.vo.PuMyVO;
import com.kk.stumanager.modules.activity.vo.PuPendingVO;
import com.kk.stumanager.modules.assess.entity.AssessMappingVersion;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 活动 PU 发放实现（第 60 课）。
 *
 * 【发放是写动作，所以三层防线都要有】
 *   ① 权限注解在 Controller（能否调用接口）；
 *   ② ActivityAccessGuard.assertCanManage（能否动这个活动的数据，club_leader 限本组织）；
 *   ③ SQL 里的 `status = 0` 前置条件（并发点击时只有一次成功）。
 * 少任何一层，都会出现"越权发分别人的活动"或"重复发分"。
 */
@Slf4j
@Service
public class ActivityPuServiceImpl implements ActivityPuService {

    /** 来源类型：活动 */
    private static final int SOURCE_ACTIVITY = 1;

    /** 签到/签退方式：1扫码 2教师补签 */
    private static final int TYPE_SCAN = 1;
    private static final int TYPE_MANUAL = 2;

    private final ActSignupMapper signupMapper;
    private final ActPuLedgerMapper puLedgerMapper;
    private final ActivityAccessGuard accessGuard;
    private final SysUserService sysUserService;

    public ActivityPuServiceImpl(ActSignupMapper signupMapper,
                                 ActPuLedgerMapper puLedgerMapper,
                                 ActivityAccessGuard accessGuard,
                                 SysUserService sysUserService) {
        this.signupMapper = signupMapper;
        this.puLedgerMapper = puLedgerMapper;
        this.accessGuard = accessGuard;
        this.sysUserService = sysUserService;
    }

    @Override
    public List<PuPendingVO> pendingList(Long activityId) {
        ActActivity activity = requireManageableActivity(activityId);
        boolean needCheckout = Integer.valueOf(1).equals(activity.getNeedCheckout());
        List<PuPendingVO> rows = signupMapper.findPuPendingByActivity(activity.getId());
        rows.forEach(row -> fillPending(row, needCheckout));
        return rows;
    }

    @Override
    @Transactional
    public int issue(Long activityId, PuIssueRequest dto) {
        ActActivity activity = requireManageableActivity(activityId);
        assertNotCanceled(activity);
        // 去重：同一个 signupId 传两次不会多发（SQL 的 IN 天然去重，这里只是让返回人数准确）
        List<Long> signupIds = dto.getSignupIds() == null ? List.of()
                : dto.getSignupIds().stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (signupIds.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择要发放的成员");
        }
        int issued = puLedgerMapper.issueBySignupIds(activity.getId(), signupIds,
                StpUtil.getLoginIdAsLong(), LocalDateTime.now(), dto.getRemark(),
                AssessMappingVersion.CURRENT);
        if (issued == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "所选成员当前没有可发放的 PU（可能已发放过，或活动的签退尚未完成）");
        }
        log.info("活动[{}] 批量发放 PU：选中 {} 人，实际发放 {} 笔，操作人[{}]",
                activity.getId(), signupIds.size(), issued, StpUtil.getLoginIdAsString());
        return issued;
    }

    @Override
    @Transactional
    public int issueAll(Long activityId, String remark) {
        ActActivity activity = requireManageableActivity(activityId);
        assertNotCanceled(activity);
        int issued = puLedgerMapper.issueAll(activity.getId(),
                StpUtil.getLoginIdAsLong(), LocalDateTime.now(), remark,
                AssessMappingVersion.CURRENT);
        if (issued == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "本活动当前没有待发放的 PU");
        }
        log.info("活动[{}] 一键发放 PU：共 {} 笔，操作人[{}]",
                activity.getId(), issued, StpUtil.getLoginIdAsString());
        return issued;
    }

    @Override
    @Transactional
    public void revoke(Long ledgerId, String remark) {
        ActPuLedger origin = ledgerId == null ? null : puLedgerMapper.findById(ledgerId);
        if (origin == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "PU 流水不存在: id=" + ledgerId);
        }
        assertCanRevoke(origin);
        if (origin.getStatus() == null || origin.getStatus() != PuLedgerStatus.ISSUED.getCode()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "只有「已到账」的 PU 可以撤销，当前状态：" + PuLedgerStatus.textOf(origin.getStatus()));
        }
        // CAS：两个管理员同时撤销同一笔，只有一次成功（否则会插出两条冲正，负数扣两次）
        if (puLedgerMapper.markRevoked(origin.getId()) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该笔 PU 已被撤销，请刷新后重试");
        }
        puLedgerMapper.insert(reversalOf(origin, remark));
        log.info("撤销 PU 流水[{}]（学生 {}，{} 分），操作人[{}]",
                origin.getId(), origin.getStudentId(), origin.getPuScore(), StpUtil.getLoginIdAsString());
    }

    @Override
    public PuMyVO mySummary(String academicYear) {
        StuStudent stu = accessGuard.requireCurrentStudent();
        return summaryOf(stu.getId(), academicYear);
    }

    @Override
    public PuMyVO studentSummary(Long studentId, String academicYear) {
        accessGuard.assertStudentInScope(studentId);
        return summaryOf(studentId, academicYear);
    }

    @Override
    public BigDecimal issuedPu(Long studentId, String academicYear) {
        return nvl(puLedgerMapper.sumIssued(studentId, normalizeYear(academicYear)));
    }

    @Override
    public BigDecimal pendingPu(Long studentId, String academicYear) {
        return nvl(puLedgerMapper.sumPending(studentId, normalizeYear(academicYear)));
    }

    // ==================== 私有助手 ====================

    /** 汇总某学生某学年的 PU（已到账 / 待发放分开，明细一并返回）；学年为空 = 全部学年累计 */
    private PuMyVO summaryOf(Long studentId, String academicYear) {
        String year = normalizeYear(academicYear);
        List<PuLedgerVO> items = puLedgerMapper.findByStudent(studentId, year);
        items.forEach(PuLedgerVO::fillTexts);

        PuMyVO vo = new PuMyVO();
        vo.setAcademicYear(year);
        vo.setScopeLabel(year == null ? "全部学年" : year);
        vo.setAvailableYears(availableYears(studentId, year));
        vo.setTotalPu(nvl(puLedgerMapper.sumIssued(studentId, year)));
        vo.setPendingPu(nvl(puLedgerMapper.sumPending(studentId, year)));
        vo.setIssuedCount((int) items.stream()
                .filter(i -> i.getStatus() != null && i.getStatus() == PuLedgerStatus.ISSUED.getCode()).count());
        vo.setPendingCount((int) items.stream()
                .filter(i -> i.getStatus() != null && i.getStatus() == PuLedgerStatus.PENDING.getCode()).count());
        vo.setItems(items);
        return vo;
    }

    /**
     * 可切换的学年列表：流水里出现过的学年 + 当前学年，倒序去重。
     * 当前学年即使尚无流水也放进去，学生切到"本学年"能看到 0 分而不是空下拉。
     */
    private List<String> availableYears(Long studentId, String requestedYear) {
        List<String> years = new java.util.ArrayList<>(puLedgerMapper.findAcademicYears(studentId));
        String current = AcademicYearUtils.current();
        if (!years.contains(current)) {
            years.add(current);
        }
        if (requestedYear != null && !years.contains(requestedYear)) {
            years.add(requestedYear);
        }
        years.sort(java.util.Comparator.reverseOrder());
        return years;
    }

    /**
     * 学年参数规范化：
     *  - 空 → 当前学年；
     *  - all（忽略大小写）→ null（表示跨学年累计）；
     *  - 其他 → 必须是 xxxx-xxxx。
     */
    private String normalizeYear(String academicYear) {
        if (academicYear == null || academicYear.isBlank()) {
            return AcademicYearUtils.current();
        }
        String year = academicYear.trim();
        if ("all".equalsIgnoreCase(year)) {
            return null;
        }
        return AcademicYearUtils.normalize(year);
    }

    /** 撤销权限：活动来源走活动管理闸；其他来源（任职/其他）只留给教师侧兜底 */
    private void assertCanRevoke(ActPuLedger ledger) {
        if (SOURCE_ACTIVITY == ledger.getSourceType()) {
            ActActivity activity = accessGuard.requireActivity(ledger.getSourceId());
            accessGuard.assertCanManage(activity);
            return;
        }
        List<String> roles = sysUserService.findRoleCodes(StpUtil.getLoginIdAsLong());
        boolean teacherSide = roles.stream().anyMatch(r -> List.of("admin", "dean", "secretary").contains(r));
        if (!teacherSide) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "PU 流水不存在: id=" + ledger.getId());
        }
    }

    /**
     * 构造冲正行。
     *
     * 【为什么 source_id 置 NULL】act_pu_ledger 有唯一键 uk_source(source_type, source_id, student_id)，
     * 冲正行与原记录同源同人，留着 source_id 会直接撞键插不进去；
     * MySQL 的唯一键允许多个 NULL，置空既避开冲突，又靠 reverse_of 精确指回原记录（可追溯不丢）。
     *
     * 【为什么冲正行也标 status=2】学年汇总只累加 status=1：
     * 原记录已从汇总里剔除，冲正行若还留 1 就会变成"扣两次"。
     * 冲正行的价值是**审计留痕**（谁在什么时候、因为什么撤销了哪一笔），不参与金额计算。
     */
    private ActPuLedger reversalOf(ActPuLedger origin, String remark) {
        ActPuLedger reversal = new ActPuLedger();
        reversal.setStudentId(origin.getStudentId());
        reversal.setSourceType(origin.getSourceType());
        reversal.setSourceId(null);
        reversal.setPuRoleId(null);
        reversal.setPuScore(origin.getPuScore().negate());
        reversal.setStatus(PuLedgerStatus.REVOKED.getCode());
        reversal.setOccurDate(LocalDate.now());
        reversal.setAcademicYear(origin.getAcademicYear());
        reversal.setReverseOf(origin.getId());
        reversal.setRemark(buildReversalRemark(origin, remark));
        // 审计快照随原行复制；冲正行本身不参与综测聚合（status=2），mapping_status=4 只作留痕
        reversal.setPuCategory(origin.getPuCategory());
        reversal.setAssessDimensionCode(origin.getAssessDimensionCode());
        reversal.setMappingVersion(origin.getMappingVersion());
        reversal.setMappingStatus(4);
        reversal.setSnapshotTime(LocalDateTime.now());
        reversal.setCreateTime(LocalDateTime.now());
        return reversal;
    }

    /** 冲正备注：带上原流水号与撤销原因，复盘时不用再去翻两条记录对照 */
    private String buildReversalRemark(ActPuLedger origin, String remark) {
        StringBuilder sb = new StringBuilder("撤销冲正：原流水 #").append(origin.getId());
        if (remark != null && !remark.isBlank()) {
            sb.append("，原因：").append(remark.trim());
        }
        // remark 列是 VARCHAR(255)：宁可截断也不要 1406 报错把撤销整个回滚掉
        return sb.length() > 255 ? sb.substring(0, 255) : sb.toString();
    }

    private ActActivity requireManageableActivity(Long activityId) {
        ActActivity activity = accessGuard.requireActivity(activityId);
        accessGuard.assertCanManage(activity);
        return activity;
    }

    /** 已取消的活动不再允许发放：取消意味着"这场不算数"，继续发分自相矛盾 */
    private void assertNotCanceled(ActActivity activity) {
        if (ActActivityStatus.of(activity.getStatus()) == ActActivityStatus.CANCELED) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "活动已取消，不能发放 PU");
        }
    }

    /**
     * 补全名单行的文案与可发放判定。
     *
     * @param row          名单行
     * @param needCheckout 本活动是否需签退（决定"只签到"的行能不能发）
     */
    private void fillPending(PuPendingVO row, boolean needCheckout) {
        row.setSignupStatusText(ActSignupStatus.textOf(row.getSignupStatus()));
        row.setCheckinTypeText(typeText(row.getCheckinType()));
        row.setCheckoutTypeText(typeText(row.getCheckoutType()));
        row.setPuStatusText(row.getPuStatus() == null ? "—" : PuLedgerStatus.textOf(row.getPuStatus()));
        if (row.getLedgerId() == null) {
            row.setEligible(false);
            row.setReason(needCheckout && ActSignupStatus.CHECKED_IN.getCode() == row.getSignupStatus()
                    ? "该活动需签退：待其签退后才计分"
                    : "无可发放的 PU（未选身份档位或该档位在本活动为 0 分）");
            return;
        }
        if (row.getPuStatus() != null && row.getPuStatus() == PuLedgerStatus.PENDING.getCode()) {
            row.setEligible(true);
            return;
        }
        row.setEligible(false);
        row.setReason(row.getPuStatus() != null && row.getPuStatus() == PuLedgerStatus.ISSUED.getCode()
                ? "已到账" : "已撤销");
    }

    private String typeText(Integer type) {
        if (type == null) {
            return null;
        }
        if (type == TYPE_SCAN) {
            return "扫码";
        }
        return type == TYPE_MANUAL ? "教师补签" : "未知";
    }

    /** null → 0（前端拿到 null 会显示空白，不如直接给 0.0） */
    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
