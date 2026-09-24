package com.kk.stumanager.modules.activity.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.activity.dto.ActivityCreate;
import com.kk.stumanager.modules.activity.dto.PuRoleAssign;
import com.kk.stumanager.modules.activity.entity.ActPuLedger;
import com.kk.stumanager.modules.activity.entity.PuLedgerStatus;
import com.kk.stumanager.modules.activity.mapper.ActPuLedgerMapper;
import com.kk.stumanager.modules.activity.vo.CheckinCodeVO;
import com.kk.stumanager.modules.activity.vo.CheckinResultVO;
import com.kk.stumanager.modules.activity.vo.PuPendingVO;
import com.kk.stumanager.modules.activity.vo.PuRoleVO;
import com.kk.stumanager.modules.org.service.OrgService;
import com.kk.stumanager.modules.org.vo.MyOrgVO;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 活动签到/签退 + PU 发放测试（第 60 课）。
 *
 * 【本文件守住的五条口径】（对应设计文档 §13 的三条口径与 §11.4 的签退规则）
 * ① 签到只产生"待发放"，重复扫码幂等不重复计分；
 * ② 时间窗外的签到被拒（活动没开始/已结束都不行）；
 * ③ 开签退的活动：只签到**不计分**，签退成功才产生待发放；
 * ④ 生成新码即作废旧码（60 秒 TTL 的落地形态：泄露出去的旧码立刻失效）；
 * ⑤ 越权 404 防探测：非发布人的 club_leader 连"这场活动存在"都探测不到。
 *
 * 【为什么用 @Transactional】与全项目一致：用例跑在事务里，结束自动回滚，
 * 不会把测试的签到流水留在开发库里污染"我的 PU"。
 */
@SpringBootTest
@Transactional
@DisplayName("活动签到签退与 PU 发放测试")
class ActivityCheckinServiceTest {

    @Autowired private ActivityService activityService;
    @Autowired private ActivityCheckinService activityCheckinService;
    @Autowired private ActivityPuService activityPuService;
    @Autowired private PuRoleService puRoleService;
    @Autowired private ActPuLedgerMapper puLedgerMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private SysUserService sysUserService;
    @Autowired private OrgService orgService;

    /** 唯一后缀：同一毫秒内多次建档也不会撞学号 */
    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContext() {
        // Sa-Token 依赖 Web 请求上下文，纯 Service 测试没有请求——用官方 mock 手动初始化（全项目同款）
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        loginByUsername("stuadmin");
    }

    @AfterEach
    void logoutAndClearContext() {
        StpUtil.logout();
        SaHolder.getContext().clearContext();
    }

    /** 最小可用的响应 mock（Cookie 写入等操作全部空实现，够 Sa-Token 内部调用即可） */
    private static class MockSaResponse implements SaResponse {
        @Override public Object getSource() { return null; }
        @Override public SaResponse setStatus(int sc) { return this; }
        @Override public SaResponse setHeader(String name, String value) { return this; }
        @Override public SaResponse addHeader(String name, String value) { return this; }
        @Override public Object redirect(String url) { return null; }
    }

    // ==================== 用例 ====================

    @Test
    @DisplayName("签到-产生待发放流水；重复扫码幂等不重复计分")
    void checkin_shouldCreatePendingOnceAndBeIdempotent() {
        Long roleId = roleIdOf("player");
        Long activityId = createOpenActivity(false, List.of(roleId), 60, 120, null);
        String studentNo = createStudentAccount();
        signupAs(studentNo, activityId, roleId);

        CheckinCodeVO code = generateCheckinCode(activityId);
        loginByUsername(studentNo);
        CheckinResultVO first = activityCheckinService.checkin(code.getToken());
        assertThat(first.getStatusText()).isEqualTo("已签到");
        // 到账说明必须说清"待发放"，因为 PU 要组织管理员确认后才到账（第 60 课新口径）
        assertThat(first.getPuNote()).contains("待发放");

        Long studentId = studentIdOf(studentNo);
        ActPuLedger ledger = puLedgerMapper.findBySource(1, activityId, studentId);
        assertThat(ledger).isNotNull();
        assertThat(ledger.getStatus()).isEqualTo(PuLedgerStatus.PENDING.getCode());
        assertThat(ledger.getPuScore()).isEqualByComparingTo("2.0");

        // 再扫一次：CAS 拦在"已报名→已签到"之外，给出幂等文案而不是第二条流水
        BusinessException again = assertThrows(BusinessException.class,
                () -> activityCheckinService.checkin(code.getToken()));
        assertThat(again.getMessage()).contains("已签到");
    }

    @Test
    @DisplayName("签到-时间窗外的扫码被拒绝")
    void checkin_outOfWindowShouldReject() {
        Long roleId = roleIdOf("audience");
        // 活动 1 天后才开始、只允许提前 30 分钟签到 → 现在必然在窗外
        Long activityId = createOpenActivity(false, List.of(roleId), 24 * 60, 30, null);
        String studentNo = createStudentAccount();
        signupAs(studentNo, activityId, roleId);

        CheckinCodeVO code = generateCheckinCode(activityId);
        loginByUsername(studentNo);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> activityCheckinService.checkin(code.getToken()));
        assertThat(ex.getMessage()).contains("不在签到时间");
        // 被拒就不该留下任何流水（事务回滚 + 校验前置）
        assertThat(puLedgerMapper.findBySource(1, activityId, studentIdOf(studentNo))).isNull();
    }

    @Test
    @DisplayName("开签退的活动-只签到不计分，签退成功才产生待发放")
    void needCheckout_shouldScoreOnlyAfterCheckout() {
        Long roleId = roleIdOf("volunteer");
        Long activityId = createOpenActivity(true, List.of(roleId), 60, 120, null);
        String studentNo = createStudentAccount();
        signupAs(studentNo, activityId, roleId);
        Long studentId = studentIdOf(studentNo);

        loginByUsername("stuadmin");
        CheckinCodeVO checkinCode = activityCheckinService.generateCode(activityId, 1);
        loginByUsername(studentNo);
        CheckinResultVO checkedIn = activityCheckinService.checkin(checkinCode.getToken());
        assertThat(checkedIn.getStatusText()).isEqualTo("已签到");
        assertThat(checkedIn.getPuNote()).contains("需签退");
        // 关键断言：只签到**没有**流水 —— 否则"签到就走"也能拿分，签退形同虚设
        assertThat(puLedgerMapper.findBySource(1, activityId, studentId)).isNull();

        loginByUsername("stuadmin");
        CheckinCodeVO checkoutCode = activityCheckinService.generateCode(activityId, 2);
        loginByUsername(studentNo);
        CheckinResultVO checkedOut = activityCheckinService.checkout(checkoutCode.getToken());
        assertThat(checkedOut.getStatusText()).isEqualTo("已签退");

        ActPuLedger ledger = puLedgerMapper.findBySource(1, activityId, studentId);
        assertThat(ledger).isNotNull();
        assertThat(ledger.getStatus()).isEqualTo(PuLedgerStatus.PENDING.getCode());
        assertThat(ledger.getPuScore()).isEqualByComparingTo("1.0");
    }

    @Test
    @DisplayName("二维码-60 秒有效，且生成新码立即作废旧码")
    void generateCode_shouldExpireIn60sAndInvalidatePrevious() {
        Long activityId = createOpenActivity(false, List.of(roleIdOf("audience")), 60, 120, null);

        LocalDateTime before = LocalDateTime.now();
        CheckinCodeVO first = activityCheckinService.generateCode(activityId, 1);
        LocalDateTime expire = LocalDateTime.parse(first.getExpireTime());
        // 有效期 1 分钟（给 5 秒浮动的容差，避免慢机器上偶发红灯）
        long seconds = ChronoUnit.SECONDS.between(before, expire);
        assertThat(seconds).isBetween(55L, 65L);
        // 二维码内容是可扫的 H5 链接，且带得走 token（小程序/相机扫开都能回填）
        assertThat(first.getQrContent()).contains("#/checkin?t=" + first.getToken());

        CheckinCodeVO second = activityCheckinService.generateCode(activityId, 1);
        assertThat(second.getToken()).isNotEqualTo(first.getToken());
        // 旧码立刻失效：防"拍照外传后再慢慢用"
        BusinessException ex = assertThrows(BusinessException.class,
                () -> activityCheckinService.preview(first.getToken()));
        assertThat(ex.getMessage()).contains("已过期或已失效");
    }

    @Test
    @DisplayName("越权-非发布人的 club_leader 生成签到码按 404 防探测")
    void generateCode_byOtherClubLeaderShould404() {
        // stuadmin 发布的活动（未绑定组织）
        Long activityId = createOpenActivity(false, List.of(roleIdOf("audience")), 60, 120, null);

        loginByUsername("clubleader");
        BusinessException ex = assertThrows(BusinessException.class,
                () -> activityCheckinService.generateCode(activityId, 1));
        assertThat(ex.getMessage()).contains("活动不存在");
    }

    @Test
    @DisplayName("club_leader-绑定本组织后可发布活动并生成签到码")
    void clubLeader_shouldManageOwnOrgActivity() {
        loginByUsername("clubleader");
        List<MyOrgVO> myOrgs = orgService.myOrgs();
        assertThat(myOrgs).as("clubleader 种子账号应当至少在一个组织里任职").isNotEmpty();
        Long myUnitId = myOrgs.get(0).getUnitId();

        Long activityId = createOpenActivity(false, List.of(roleIdOf("audience")), 60, 120, myUnitId);
        CheckinCodeVO code = activityCheckinService.generateCode(activityId, 1);
        assertThat(code.getToken()).isNotBlank();
    }

    @Test
    @DisplayName("PU 发放-学年汇总只在确认发放后才 +分")
    void issue_shouldRaiseAcademicTotalOnlyAfterIssue() {
        Long roleId = roleIdOf("player");
        Long activityId = createOpenActivity(false, List.of(roleId), 60, 120, null);
        String studentNo = createStudentAccount();
        signupAs(studentNo, activityId, roleId);
        Long studentId = studentIdOf(studentNo);

        CheckinCodeVO code = generateCheckinCode(activityId);
        loginByUsername(studentNo);
        activityCheckinService.checkin(code.getToken());

        // 发之前：待发放 2.0，已到账 0 —— 评奖资格线只认"已到账"，所以 0 就是正确答案
        String year = activityPuService.mySummary(null).getAcademicYear();
        assertThat(activityPuService.mySummary(null).getTotalPu()).isEqualByComparingTo("0.0");
        assertThat(activityPuService.mySummary(null).getPendingPu()).isEqualByComparingTo("2.0");

        // 组织者确认发放（多选：按报名记录 ID）
        loginByUsername("stuadmin");
        List<PuPendingVO> pending = activityPuService.pendingList(activityId);
        assertThat(pending).hasSize(1);
        assertThat(pending.get(0).getEligible()).isTrue();
        assertThat(pending.get(0).getRoleName()).isEqualTo("参赛者");
        assertThat(activityPuService.issue(activityId,
                issueRequest(pending.get(0).getSignupId()))).isEqualTo(1);

        // 发之后：已到账 2.0、待发放 0
        loginByUsername(studentNo);
        assertThat(activityPuService.mySummary(year).getTotalPu()).isEqualByComparingTo("2.0");
        assertThat(activityPuService.mySummary(year).getPendingPu()).isEqualByComparingTo("0.0");

        // 学生不能自己发放（越权按"活动不存在"处理）
        loginByUsername("clubleader");
        BusinessException ex = assertThrows(BusinessException.class,
                () -> activityPuService.issueAll(activityId, null));
        assertThat(ex.getMessage()).contains("活动不存在");
        assertThat(studentId).isNotNull();
    }

    // ==================== 工具方法 ====================

    private void loginByUsername(String username) {
        StpUtil.login(sysUserService.findByUsername(username).getId());
    }

    /** 按角色编码取档位 ID（种子数据：audience/player/volunteer/organizer） */
    private Long roleIdOf(String roleCode) {
        return puRoleService.listEnabled().stream()
                .filter(r -> roleCode.equals(r.getRoleCode()))
                .map(PuRoleVO::getId)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("缺少种子 PU 档位: " + roleCode));
    }

    /**
     * 建一个"报名中"的活动。
     *
     * <p>时间的取值是本测试的关键：报名要求"未过截止"、签到要求"落在窗口内"，
     * 而窗口是 start ± 宽限分钟 —— 所以用 **start 在 1 小时后 + 允许提前 2 小时签到**，
     * 让"现在"同时满足两条（真实场景里学生也是提前到场扫码）。
     *
     * @param needCheckout  是否开启签退
     * @param roleIds       开放的 PU 档位（第一个按默认分，其余同）
     * @param startInMinutes 距现在多少分钟开始（负数=已经开始）
     * @param checkinAdvance 可提前签到分钟
     * @param orgUnitId     主办组织（null = 不绑）
     * @return 活动 ID
     */
    private Long createOpenActivity(boolean needCheckout, List<Long> roleIds,
                                    int startInMinutes, int checkinAdvance, Long orgUnitId) {
        LocalDateTime now = LocalDateTime.now();
        ActivityCreate dto = new ActivityCreate();
        dto.setTitle("签到测试活动" + SEQ.incrementAndGet());
        dto.setCategory(1);
        dto.setLocation("测试地点");
        dto.setSignupDeadline(now.plusMinutes(startInMinutes - 10L));   // 截止早于开始，且尚未到点
        dto.setStartTime(now.plusMinutes(startInMinutes));
        dto.setEndTime(now.plusMinutes(startInMinutes + 120L));
        dto.setCapacity(0);
        dto.setPuScore(new BigDecimal("0"));
        dto.setNeedCheckout(needCheckout ? 1 : 0);
        dto.setCheckinAdvanceMinutes(checkinAdvance);
        dto.setCheckinDelayMinutes(60);
        dto.setCheckoutAdvanceMinutes(240);   // 签退窗同样放宽，让"只签到/已签退"的差异只来自业务规则
        dto.setCheckoutDelayMinutes(60);
        dto.setOrgUnitId(orgUnitId);

        Long activityId = activityService.create(dto);
        if (!roleIds.isEmpty()) {
            PuRoleAssign assign = new PuRoleAssign();
            assign.setRoles(roleIds.stream().map(rid -> {
                PuRoleAssign.Item item = new PuRoleAssign.Item();
                item.setPuRoleId(rid);
                // 参赛者固定覆盖为 2.0：让"档位覆盖值优先于默认值"也被这组用例顺带守住
                item.setPuScore("player".equals(roleCodeOf(rid)) ? new BigDecimal("2.0") : null);
                return item;
            }).toList());
            puRoleService.assignActivityRoles(activityId, assign);
        }
        activityService.publish(activityId);
        return activityId;
    }

    private String roleCodeOf(Long roleId) {
        return puRoleService.listEnabled().stream()
                .filter(r -> r.getId().equals(roleId))
                .map(PuRoleVO::getRoleCode)
                .findFirst()
                .orElse("");
    }

    /** 以 admin 身份建档（会顺带建登录账号），返回学号 */
    private String createStudentAccount() {
        String studentNo = "CHK" + System.currentTimeMillis() + SEQ.incrementAndGet();
        loginByUsername("admin");
        StuStudentCreate d = new StuStudentCreate();
        d.setStudentNo(studentNo);
        d.setName("签到测试学生");
        d.setGender(1);
        d.setClassId(1L);                 // 班级 1 = SE2401（计算机学院），与 stuadmin 同院
        d.setEnrollYear("2025");
        stuStudentService.create(d);
        return studentNo;
    }

    private Long studentIdOf(String studentNo) {
        return stuStudentService.findByStudentNo(studentNo).getId();
    }

    /** 学生报名 + 选身份（报名接口后置到登录态，故先切换身份再调） */
    private void signupAs(String studentNo, Long activityId, Long puRoleId) {
        loginByUsername(studentNo);
        activityService.signup(activityId, puRoleId);
    }

    /** 以当前登录人（应为组织者）身份生成签到码 */
    private CheckinCodeVO generateCheckinCode(Long activityId) {
        loginByUsername("stuadmin");
        return activityCheckinService.generateCode(activityId, 1);
    }

    private com.kk.stumanager.modules.activity.dto.PuIssueRequest issueRequest(Long signupId) {
        com.kk.stumanager.modules.activity.dto.PuIssueRequest req =
                new com.kk.stumanager.modules.activity.dto.PuIssueRequest();
        req.setSignupIds(List.of(signupId));
        req.setRemark("单元测试发放");
        return req;
    }
}
