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
import com.kk.stumanager.modules.activity.dto.ActivityQuery;
import com.kk.stumanager.modules.activity.entity.ActActivity;
import com.kk.stumanager.modules.activity.entity.ActActivityStatus;
import com.kk.stumanager.modules.activity.mapper.ActActivityMapper;
import com.kk.stumanager.modules.activity.mapper.ActSignupMapper;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 活动服务测试（第 32 课）。
 *
 * 【本文件的分工】
 *   · 第一个用例（创建即草稿 + 学生看不见）我已经写好，直接可跑；
 *   · 后面三个 @Disabled 用例，对应你要实现的 publish / signup / cancelSignup——
 *     你写完把那三个方法后，把方法上的 @Disabled 删掉，再跑 mvn test 验收。
 *
 * 【为什么要用 Admin 身份建档】学生档案要跨模块建（StuStudentService.create 会同时建登录账号），
 * 这条链路只有 admin / 学生管理岗能走；建完之后再切换登录态到学生本人，模拟真实报名场景。
 */
@SpringBootTest
@Transactional
@DisplayName("活动服务测试")
class ActivityServiceTest {

    @Autowired private ActivityService activityService;
    @Autowired private ActActivityMapper actActivityMapper;
    @Autowired private ActSignupMapper actSignupMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private SysUserService sysUserService;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsStudentAdmin() {
        // Sa-Token 依赖 Web 请求上下文，纯 Service 测试没有请求——用官方 mock 手动初始化（全项目同款）
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        // 默认以学生管理员（stuadmin 种子账号）身份跑：他既是学生、又能管理活动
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

    // ===== 已实现部分的用例 =====

    @Test
    @DisplayName("创建活动-落库即草稿，且学生视角看不见")
    void create_shouldBeDraftAndInvisibleToStudent() {
        // 学生管理员建活动
        Long id = activityService.create(newActivity(10));

        // 断言：状态是草稿、报名计数为 0、发布人是当前登录账号
        ActActivity saved = actActivityMapper.findByIdAny(id);
        assertThat(saved.getStatus()).isEqualTo(ActActivityStatus.DRAFT.getCode());
        assertThat(saved.getSignupCount()).isZero();

        // 切到学生视角：列表里没有这条草稿，详情直接 404（用 404 而不是 403，避免被拿来探测 ID）
        String studentNo = createStudentAccount();
        loginByUsername(studentNo);

        ActivityQuery q = new ActivityQuery();
        q.setPageSize(100);
        assertThat(activityService.page(q).getRecords())
                .noneMatch(v -> v.getId().equals(id));

        BusinessException ex = assertThrows(BusinessException.class, () -> activityService.findById(id));
        assertThat(ex.getMessage()).contains("活动不存在");
    }

    // ===== 下面三个用例等你实现 Service 三个方法后启用 =====

    @Test
    @Disabled("等你实现 ActivityServiceImpl#publish 后，删掉这一行")
    @DisplayName("发布活动-草稿→报名中；重复发布被状态机拦下")
    void publish_shouldOpenThenRejectSecondTime() {
        // 【你来写】步骤：
        // 1) Long id = activityService.create(newActivity(10));
        // 2) activityService.publish(id);
        // 3) 断言 actActivityMapper.findByIdAny(id).getStatus() == ActActivityStatus.OPEN.getCode()
        // 4) 再调一次 publish → 期望抛 BusinessException 且消息含"不允许发布"
        //    （提示：assertThrows 的用法见上面的用例）
    }

    @Test
    @Disabled("等你实现 ActivityServiceImpl#signup 后，删掉这一行")
    @DisplayName("报名-成功占名额；名额满/重复报名被拒")
    void signup_shouldTakeSeatAndRejectWhenFullOrDuplicate() {
        // 【你来写】步骤：
        // 1) 建一个"报名中"活动：先 create(newActivity(1))（名额 1 人）再 publish(id)
        //    （这个助手 createAndPublishActivity(1) 已备好，直接调）
        // 2) 切到学生 A：String noA = createStudentAccount(); loginByUsername(noA);
        //    activityService.signup(id);
        //    → 断言 actActivityMapper.findByIdAny(id).getSignupCount() == 1
        //    → 断言 actSignupMapper.findByActivityAndStudent(id, studentIdOf(noA)).getStatus()
        //       == ActSignupStatus.SIGNED.getCode()
        // 3) 同一个学生再报一次 → 期望 BusinessException 且消息含"已报名"
        // 4) 切到学生 B 报名（名额已满）→ 期望 BusinessException 且消息含"名额已满"，
        //    并断言 signup_count 仍然是 1（没被撑破）
    }

    @Test
    @Disabled("等你实现 ActivityServiceImpl#cancelSignup 后，删掉这一行")
    @DisplayName("取消报名-释放名额，且名额可被其他学生抢到")
    void cancelSignup_shouldReleaseSeat() {
        // 【你来写】步骤：
        // 1) Long id = createAndPublishActivity(1);
        // 2) 学生 A 报名成功后，调用 activityService.cancelSignup(id);
        //    → 断言 signup_count == 0
        //    → 断言报名记录 status == ActSignupStatus.CANCELED.getCode() 且 cancelTime 不为 null
        // 3) 同一个学生再取消一次 → 期望 BusinessException（已经不是有效报名）
        // 4) 学生 B 现在应该能报名成功（名额被让出来了）
    }

    // ===== 工具方法 =====

    private String uniqueNo() {
        return "ACT" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    private void loginByUsername(String username) {
        StpUtil.login(sysUserService.findByUsername(username).getId());
    }

    /** 活动入参：时间三兄弟满足"报名截止 ≤ 开始 < 结束"，且都在未来 */
    private ActivityCreate newActivity(Integer capacity) {
        LocalDateTime now = LocalDateTime.now();
        ActivityCreate dto = new ActivityCreate();
        dto.setTitle("测试活动" + SEQ.incrementAndGet());
        dto.setCategory(1);
        dto.setLocation("测试地点");
        dto.setSignupDeadline(now.plusHours(12));
        dto.setStartTime(now.plusDays(1));
        dto.setEndTime(now.plusDays(3));
        dto.setCapacity(capacity);
        return dto;
    }

    /** 以 admin 身份建一个学生档案（账号名 = 学号），返回学号；建档成功后登录态会变成 admin，记得切回来 */
    private String createStudentAccount() {
        String studentNo = uniqueNo();
        loginByUsername("admin");
        StuStudentCreate d = new StuStudentCreate();
        d.setStudentNo(studentNo);
        d.setName("活动测试学生");
        d.setGender(1);
        d.setClassId(1L);          // 种子班级 1（SE2401，计算机学院）
        d.setEnrollYear("2025");
        stuStudentService.create(d);
        return studentNo;
    }

    /** 学号 → 学生档案 ID（报名表存的是档案 ID，不是登录账号 ID） */
    private Long studentIdOf(String studentNo) {
        return stuStudentService.findByStudentNo(studentNo).getId();
    }

    /**
     * 建一个"报名中"的活动 —— 依赖你实现的 publish()。
     *
     * @param capacity 名额上限，0=不限
     * @return 活动 ID
     */
    private Long createAndPublishActivity(int capacity) {
        loginByUsername("stuadmin");
        Long id = activityService.create(newActivity(capacity));
        activityService.publish(id);
        return id;
    }
}
