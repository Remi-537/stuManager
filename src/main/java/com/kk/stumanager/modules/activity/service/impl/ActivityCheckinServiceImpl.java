package com.kk.stumanager.modules.activity.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.common.utils.QrCodeUtils;
import com.kk.stumanager.modules.activity.entity.ActActivity;
import com.kk.stumanager.modules.activity.entity.ActCheckinToken;
import com.kk.stumanager.modules.activity.entity.ActPuRole;
import com.kk.stumanager.modules.activity.entity.ActSignup;
import com.kk.stumanager.modules.activity.mapper.ActCheckinTokenMapper;
import com.kk.stumanager.modules.activity.mapper.ActPuRoleMapper;
import com.kk.stumanager.modules.activity.mapper.ActSignupMapper;
import com.kk.stumanager.modules.activity.service.ActivityAccessGuard;
import com.kk.stumanager.modules.activity.service.ActivityCheckinService;
import com.kk.stumanager.modules.activity.service.PuLedgerWriter;
import com.kk.stumanager.modules.activity.vo.CheckinCodeVO;
import com.kk.stumanager.modules.activity.vo.CheckinPreviewVO;
import com.kk.stumanager.modules.activity.vo.CheckinResultVO;
import com.kk.stumanager.modules.file.service.FileService;
import com.kk.stumanager.modules.student.entity.StuStudent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 签到 / 签退实现（第 60 课）。
 *
 * 【三道校验，缺一不可】
 *   ① 二维码 token 有效且未过期（60 秒，生成新码即作废旧码）；
 *   ② 活动未取消 + 当前时间落在签到/签退时间窗内；
 *   ③ 本人有未取消的报名 —— 身份一律由 **Sa-Token 登录态**认定，不接受任何"帮我签一下"的参数，
 *      因此二维码被拍照外传也替不了别人签到。
 *
 * 【计分口径跟着"是否签退"走】
 *   need_checkout=0：签到成功即产生 PU **待发放**；
 *   need_checkout=1：签退成功才产生 —— 否则"签到就走"也能拿分，签退形同虚设。
 *
 * 【到账口径】签到/签退只写 status=0（待发放），必须由主办组织管理员在后台确认发放才到账
 * （见 ActivityPuService），学生端因此分开展示"已到账 / 待发放"。
 */
@Slf4j
@Service
public class ActivityCheckinServiceImpl implements ActivityCheckinService {

    /** 签到码有效期（秒）：按用户要求 1 分钟自动刷新 */
    private static final long CODE_TTL_SECONDS = 60;

    /** 二维码用途：签到 */
    private static final int PURPOSE_CHECKIN = 1;

    /** 二维码用途：签退 */
    private static final int PURPOSE_CHECKOUT = 2;

    /** 签到方式：扫码 */
    private static final int TYPE_SCAN = 1;

    /** 签到方式：教师补签 */
    private static final int TYPE_MANUAL = 2;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ActSignupMapper signupMapper;
    private final ActCheckinTokenMapper tokenMapper;
    private final ActPuRoleMapper puRoleMapper;
    private final ActivityAccessGuard accessGuard;
    private final PuLedgerWriter puLedgerWriter;
    private final FileService fileService;

    /** 签到二维码里编的前端地址（{base}/#/checkin?t=token），生产用环境变量覆盖 */
    private final String checkinBaseUrl;

    public ActivityCheckinServiceImpl(ActSignupMapper signupMapper,
                                      ActCheckinTokenMapper tokenMapper,
                                      ActPuRoleMapper puRoleMapper,
                                      ActivityAccessGuard accessGuard,
                                      PuLedgerWriter puLedgerWriter,
                                      FileService fileService,
                                      @Value("${app.checkin-base-url:http://localhost:5173}") String checkinBaseUrl) {
        this.signupMapper = signupMapper;
        this.tokenMapper = tokenMapper;
        this.puRoleMapper = puRoleMapper;
        this.accessGuard = accessGuard;
        this.puLedgerWriter = puLedgerWriter;
        this.fileService = fileService;
        this.checkinBaseUrl = checkinBaseUrl;
    }

    @Override
    @Transactional
    public CheckinCodeVO generateCode(Long activityId, Integer purpose) {
        Long userId = StpUtil.getLoginIdAsLong();
        ActActivity activity = accessGuard.requireActivity(activityId);
        accessGuard.assertCanManage(activity);
        int realPurpose = purpose == null ? PURPOSE_CHECKIN : purpose;
        if (realPurpose != PURPOSE_CHECKIN && realPurpose != PURPOSE_CHECKOUT) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "二维码用途只能是 1（签到）或 2（签退）");
        }
        if (realPurpose == PURPOSE_CHECKOUT && !needCheckout(activity)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "本活动未开启签退，无需签退二维码");
        }
        // 生成即作废旧码：任何时刻同活动同用途只有最新一张可用（防拍照外传）
        tokenMapper.invalidatePrevious(activity.getId(), realPurpose);
        ActCheckinToken row = new ActCheckinToken();
        row.setActivityId(activity.getId());
        row.setToken(UUID.randomUUID().toString().replace("-", ""));
        row.setPurpose(realPurpose);
        row.setExpireTime(LocalDateTime.now().plusSeconds(CODE_TTL_SECONDS));
        row.setCreatedBy(userId);
        row.setCreateTime(LocalDateTime.now());
        tokenMapper.insert(row);

        String content = checkinUrl(row.getToken());
        CheckinCodeVO vo = new CheckinCodeVO();
        vo.setToken(row.getToken());
        vo.setExpireTime(row.getExpireTime().toString());
        vo.setQrContent(content);
        vo.setQrImageUrl(renderQrImage(activity, realPurpose, content));
        return vo;
    }

    @Override
    public CheckinPreviewVO preview(String token) {
        ActCheckinToken code = requireValidToken(token);
        ActActivity activity = accessGuard.requireActivity(code.getActivityId());
        ActSignup signup = mySignupOrNull(activity.getId());
        CheckinPreviewVO vo = new CheckinPreviewVO();
        vo.setActivityId(activity.getId());
        vo.setTitle(activity.getTitle());
        vo.setLocation(activity.getLocation());
        vo.setStartTime(format(activity.getStartTime()));
        vo.setEndTime(format(activity.getEndTime()));
        vo.setNeedCheckout(needCheckout(activity));
        vo.setPurpose(code.getPurpose());
        vo.setMyStatus(signup == null ? null : signup.getStatus());
        vo.setMyStatusText(signup == null ? "未报名" : signupStatusText(signup.getStatus()));
        vo.setMyRoleName(roleNameOf(signup));
        vo.setMyPuScore(signup == null ? null : puScoreText(signup));
        return vo;
    }

    @Override
    @Transactional
    public CheckinResultVO checkin(String token) {
        ActCheckinToken code = requireValidToken(token);
        requirePurpose(code, PURPOSE_CHECKIN, "该二维码是签退码，请使用签到码");
        ActActivity activity = accessGuard.requireActivity(code.getActivityId());
        // 签到窗口以 start_time 为锚点（可提前/延后各若干分钟，由发布者配置）
        assertInWindow(activity.getStartTime(), activity.getCheckinAdvanceMinutes(),
                activity.getCheckinDelayMinutes(), "当前不在签到时间内");
        ActSignup signup = requireMySignup(activity);
        if (signupMapper.updateCheckin(signup.getId(), LocalDateTime.now(), TYPE_SCAN) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, signupStatusText(signup.getStatus()) + "，无需重复签到");
        }
        boolean needCheckout = needCheckout(activity);
        // 需签退的活动：签到这一步不计分，等签退成功（否则"签到就走"也能拿分）
        BigDecimal pu = needCheckout ? BigDecimal.ZERO : puLedgerWriter.createPending(activity, signup);
        return result(activity, signup, "已签到", pu,
                needCheckout ? "本活动需签退：签退成功后才产生 PU 待发放" : pendingNote(pu));
    }

    @Override
    @Transactional
    public CheckinResultVO checkout(String token) {
        ActCheckinToken code = requireValidToken(token);
        requirePurpose(code, PURPOSE_CHECKOUT, "该二维码是签到码，请使用签退码");
        ActActivity activity = accessGuard.requireActivity(code.getActivityId());
        if (!needCheckout(activity)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "本活动未开启签退");
        }
        assertInWindow(activity.getEndTime(), activity.getCheckoutAdvanceMinutes(),
                activity.getCheckoutDelayMinutes(), "当前不在签退时间内");
        ActSignup signup = requireMySignup(activity);
        if (signupMapper.updateCheckout(signup.getId(), LocalDateTime.now(), TYPE_SCAN) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    signup.getStatus() == 4 ? "你已签退" : "请先签到再签退");
        }
        BigDecimal pu = puLedgerWriter.createPending(activity, signup);
        return result(activity, signup, "已签退", pu, pendingNote(pu));
    }

    @Override
    @Transactional
    public void manualCheckin(Long activityId, Long signupId, String remark) {
        ActActivity activity = requireManageableActivity(activityId);
        ActSignup signup = requireSignupOfActivity(activity, signupId);
        // 补签同样不校验时间窗（语义就是"没扫上码"），但方式字段写 2 留痕
        if (signupMapper.updateCheckin(signupId, LocalDateTime.now(), TYPE_MANUAL) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "当前报名状态（" + signupStatusText(signup.getStatus()) + "）不允许补签");
        }
        appendRemark(signup, remark);
        if (!needCheckout(activity)) {
            puLedgerWriter.createPending(activity, signup);
        }
        log.info("教师[{}] 为报名[{}] 补签（活动 {}）", StpUtil.getLoginIdAsString(), signupId, activityId);
    }

    @Override
    @Transactional
    public void manualCheckout(Long activityId, Long signupId, String remark) {
        ActActivity activity = requireManageableActivity(activityId);
        if (!needCheckout(activity)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "本活动未开启签退，无需补签退");
        }
        ActSignup signup = requireSignupOfActivity(activity, signupId);
        if (signupMapper.updateCheckout(signupId, LocalDateTime.now(), TYPE_MANUAL) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    signup.getStatus() == 4 ? "该生已签退" : "该生尚未签到，请先补签");
        }
        appendRemark(signup, remark);
        puLedgerWriter.createPending(activity, signup);
        log.info("教师[{}] 为报名[{}] 补签退（活动 {}）", StpUtil.getLoginIdAsString(), signupId, activityId);
    }

    // ==================== 私有助手 ====================

    /**
     * 生成二维码 PNG 并落到文件存储，返回可访问地址。
     *
     * <p>图片生成失败**不能**让整个发码失败：组织者现场等着出码，前端已经能用 qrContent 文本兜底。
     * 所以这里吞掉异常只记日志，qrImageUrl 返回 null。
     *
     * @param activity 活动（仅用于日志）
     * @param purpose  用途（仅用于文件名/日志，便于运维排查是哪张码）
     * @param content  二维码内容
     * @return 图片可访问地址；生成失败为 null
     */
    private String renderQrImage(ActActivity activity, int purpose, String content) {
        try {
            byte[] png = QrCodeUtils.toPng(content);
            return fileService.storeGenerated(png, "png",
                    "checkin-" + activity.getId() + "-" + purpose + ".png");
        } catch (RuntimeException e) {
            log.warn("生成签到二维码图片失败，前端可用 qrContent 兜底: activityId={} purpose={}",
                    activity.getId(), purpose, e);
            return null;
        }
    }

    /** 二维码内容：编成 H5 链接，手机相机/微信扫一扫可直接跳到签到页 */
    private String checkinUrl(String token) {
        String base = checkinBaseUrl == null || checkinBaseUrl.isBlank()
                ? "" : checkinBaseUrl.replaceAll("/+$", "");
        return base + "/#/checkin?t=" + token;
    }

    /** 取活动并过"管理闸"（生成码/补签都走这里） */
    private ActActivity requireManageableActivity(Long activityId) {
        ActActivity activity = accessGuard.requireActivity(activityId);
        accessGuard.assertCanManage(activity);
        return activity;
    }

    /** 校验报名行确实属于本活动（防拿别活动的 signupId 来补签） */
    private ActSignup requireSignupOfActivity(ActActivity activity, Long signupId) {
        ActSignup signup = signupId == null ? null : signupMapper.findByIdAny(signupId);
        if (signup == null || Integer.valueOf(1).equals(signup.getDeleted())
                || !activity.getId().equals(signup.getActivityId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "报名记录不存在: id=" + signupId);
        }
        return signup;
    }

    private ActCheckinToken requireValidToken(String token) {
        ActCheckinToken code = token == null || token.isBlank() ? null : tokenMapper.findValid(token.trim());
        if (code == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "二维码已过期或已失效，请扫描最新二维码");
        }
        return code;
    }

    private void requirePurpose(ActCheckinToken code, int expected, String message) {
        if (!Integer.valueOf(expected).equals(code.getPurpose())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, message);
        }
    }

    /** 当前登录人的有效报名；非学生或无报名返回 null（预览场景需要容忍 null） */
    private ActSignup mySignupOrNull(Long activityId) {
        StuStudent stu = currentStudentOrNull();
        return stu == null ? null : signupMapper.findActiveByActivityAndStudent(activityId, stu.getId());
    }

    private ActSignup requireMySignup(ActActivity activity) {
        StuStudent stu = currentStudentOrNull();
        if (stu == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生本人可签到");
        }
        ActSignup signup = signupMapper.findActiveByActivityAndStudent(activity.getId(), stu.getId());
        if (signup == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "你还没有报名本活动，请先报名");
        }
        return signup;
    }

    /** 取当前登录人的学生档案；教师/管理岗没有档案时返回 null（生成码不受影响） */
    private StuStudent currentStudentOrNull() {
        return accessGuard.findStudentByUserId(StpUtil.getLoginIdAsLong());
    }

    /**
     * 时间窗：锚点 ± 宽限分钟。
     *
     * @param anchor  锚点（签到锚 start_time，签退锚 end_time）
     * @param advance 可提前分钟（可空按 0）
     * @param delay   可延后分钟（可空按 0）
     */
    private void assertInWindow(LocalDateTime anchor, Integer advance, Integer delay, String message) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = anchor.minusMinutes(advance == null ? 0 : advance);
        LocalDateTime to = anchor.plusMinutes(delay == null ? 0 : delay);
        if (now.isBefore(from) || now.isAfter(to)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, message);
        }
    }

    private CheckinResultVO result(ActActivity activity, ActSignup signup, String statusText,
                                   BigDecimal pu, String puNote) {
        CheckinResultVO vo = new CheckinResultVO();
        vo.setTitle(activity.getTitle());
        vo.setRoleName(roleNameOf(signup));
        // 分值文案优先用"本次实际计分的值"：签退那一刻才产生流水，此时 signup 上的快照是旧对象，
        // 用 pu 直接给结论最准（0 = 本活动不计分）
        vo.setPuScore(pu.compareTo(BigDecimal.ZERO) > 0 ? pu.toPlainString() : puScoreText(signup));
        vo.setStatusText(statusText);
        vo.setPuNote(puNote);
        return vo;
    }

    /**
     * 到账说明文案：0 分要说清"不计分"，有分要说清"待发放"。
     *
     * 【为什么参数是 BigDecimal 不是 int】PU 支持 0.5 步进，`score.intValue()` 会把 0.5 抹成 0 ——
     * 学生签退拿到 0.5 分却看到"本活动不计 PU 分"，是实打实的误导（实测踩到过）。
     */
    private String pendingNote(BigDecimal pu) {
        return pu != null && pu.compareTo(BigDecimal.ZERO) > 0
                ? "PU 已进入待发放，等主办组织管理员确认后到账"
                : "本活动不计 PU 分";
    }

    /** 报名所选档位名称（未选档位返回 null，前端不显示该行） */
    private String roleNameOf(ActSignup signup) {
        if (signup == null || signup.getPuRoleId() == null) {
            return null;
        }
        ActPuRole role = puRoleMapper.findById(signup.getPuRoleId());
        return role == null ? null : role.getRoleName();
    }

    /** 分值文案：优先用已定格的快照，未定格则按当前生效分值预估；均无则为 null */
    private String puScoreText(ActSignup signup) {
        if (signup == null) {
            return null;
        }
        if (signup.getPuScore() != null) {
            return signup.getPuScore().toPlainString();
        }
        if (signup.getPuRoleId() == null) {
            return null;
        }
        BigDecimal score = signupMapper.findEffectivePuScore(signup.getActivityId(), signup.getPuRoleId());
        return score == null ? null : score.toPlainString();
    }

    /** 补签备注：追加到报名行 remark（不覆盖学生自己的备注语义，只做留痕） */
    private void appendRemark(ActSignup signup, String remark) {
        if (remark == null || remark.isBlank()) {
            return;
        }
        // 只写 remark，不碰 status：上面刚用 CAS 把状态改成"已签到/已签退"，
        // 拿旧实体整行回写会把状态改回去（读-改-写事故）
        signupMapper.updateRemark(signup.getId(), "补签备注：" + remark.trim());
    }

    private boolean needCheckout(ActActivity activity) {
        return Integer.valueOf(1).equals(activity.getNeedCheckout());
    }

    private String signupStatusText(Integer status) {
        if (status == null) {
            return "未报名";
        }
        return switch (status) {
            case 1 -> "已报名";
            case 2 -> "已取消";
            case 3 -> "已签到";
            case 4 -> "已签退";
            default -> "未知";
        };
    }

    private String format(LocalDateTime time) {
        return time == null ? null : time.format(TIME_FMT);
    }
}
