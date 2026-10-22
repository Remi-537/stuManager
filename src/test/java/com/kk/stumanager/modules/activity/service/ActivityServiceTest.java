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
import com.kk.stumanager.modules.activity.entity.ActSignup;
import com.kk.stumanager.modules.activity.entity.ActSignupStatus;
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
import org.springframework.jdbc.core.JdbcTemplate;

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
 *
 * 【第 43 课院级收口后】建活动的身份要"推得出学院"：默认用 stuadmin（sys_user.college_id=1，
 * 建的活动自动落计算机学院）；admin 建则必须显式传 collegeId。学生账号挂班级 1（本院）报名可过，
 * 挂班级 4（外国语学院）即跨院——两个新用例分别守住"归属规则"和"跨院 404 防探测"。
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
    @Autowired private JdbcTemplate jdbcTemplate;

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
        // 学生管理员建活动（stuadmin 归属学院 1 → 第43课院级收口后 college_id 由服务端自动落本院）
        Long id = activityService.create(newActivity(10));

        // 断言：状态是草稿、报名计数为 0、发布人是当前登录账号
        ActActivity saved = actActivityMapper.findByIdAny(id);
        assertThat(saved.getStatus()).isEqualTo(ActActivityStatus.DRAFT.getCode());
        assertThat(saved.getSignupCount()).isZero();
        // 主办学院 = 发布者学院（种子 stuadmin 归计算机学院 id=1）
        assertThat(saved.getCollegeId()).isEqualTo(1L);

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
    @DisplayName("发布活动-草稿→报名中；重复发布被状态机拦下")
    void publish_shouldOpenThenRejectSecondTime() {
        Long id = activityService.create(newActivity(10));
        activityService.publish(id);
        assertThat(actActivityMapper.findByIdAny(id).getStatus()).isEqualTo(ActActivityStatus.OPEN.getCode());
        BusinessException ex = assertThrows(BusinessException.class, () -> activityService.publish(id));
        assertThat(ex.getMessage()).contains("不允许发布");
    }

    @Test
    @DisplayName("报名-成功占名额；名额满/重复报名被拒")
    void signup_shouldTakeSeatAndRejectWhenFullOrDuplicate() {
        Long id = createAndPublishActivity(1);
        String noA = createStudentAccount();
        loginByUsername(noA);
        activityService.signup(id, null);
        assertThat(actActivityMapper.findByIdAny(id).getSignupCount()).isEqualTo(1);
        assertThat(actSignupMapper.findByActivityAndStudent(id, studentIdOf(noA)).getStatus())
                .isEqualTo(ActSignupStatus.SIGNED.getCode());

        BusinessException dup = assertThrows(BusinessException.class, () -> activityService.signup(id, null));
        assertThat(dup.getMessage()).contains("报名");
        // 重复报名不能改变计数，也不能多出一条记录
        assertThat(actActivityMapper.findByIdAny(id).getSignupCount()).isEqualTo(1);

        String noB = createStudentAccount();
        loginByUsername(noB);
        BusinessException full = assertThrows(BusinessException.class, () -> activityService.signup(id, null));
        assertThat(full.getMessage()).contains("名额已满");
        assertThat(actActivityMapper.findByIdAny(id).getSignupCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("取消报名-释放名额，且名额可被其他学生抢到")
    void cancelSignup_shouldReleaseSeat() {
        Long id = createAndPublishActivity(1);
        String noA = createStudentAccount();
        loginByUsername(noA);
        activityService.signup(id, null);

        activityService.cancelSignup(id);
        assertThat(actActivityMapper.findByIdAny(id).getSignupCount()).isZero();
        ActSignup sg = actSignupMapper.findByActivityAndStudent(id, studentIdOf(noA));
        assertThat(sg.getStatus()).isEqualTo(ActSignupStatus.CANCELED.getCode());
        assertThat(sg.getCancelTime()).isNotNull();

        assertThrows(BusinessException.class, () -> activityService.cancelSignup(id));
        // 第 36 课：重复取消必须被 CAS 拦下，且**不能**再释放一次名额
        // （否则计数会变负，后续 increaseSignupCountIfAvailable 会多放人进来 —— 护栏只防负数不防重复递减）
        assertThat(actActivityMapper.findByIdAny(id).getSignupCount()).isZero();

        String noB = createStudentAccount();
        loginByUsername(noB);
        activityService.signup(id, null);
        assertThat(actActivityMapper.findByIdAny(id).getSignupCount()).isEqualTo(1);
        assertThat(actSignupMapper.findByActivityAndStudent(id, studentIdOf(noA)).getId()).isEqualTo(sg.getId());
    }

    @Test
    @DisplayName("软删历史报名复报时复用原关系并清理上一轮状态")
    void signupAfterSoftDelete_revivesSameRow() {
        Long activityId = createAndPublishActivity(5);
        String studentNo = createStudentAccount();
        loginByUsername(studentNo);
        activityService.signup(activityId, null);
        Long studentId = studentIdOf(studentNo);
        ActSignup first = actSignupMapper.findByActivityAndStudent(activityId, studentId);
        activityService.cancelSignup(activityId);
        jdbcTemplate.update("UPDATE act_signup SET deleted = 1 WHERE id = ?", first.getId());

        activityService.signup(activityId, null);
        ActSignup revived = actSignupMapper.findByActivityAndStudent(activityId, studentId);
        assertThat(revived.getId()).isEqualTo(first.getId());
        assertThat(revived.getDeleted()).isZero();
        assertThat(revived.getStatus()).isEqualTo(ActSignupStatus.SIGNED.getCode());
        assertThat(revived.getCancelTime()).isNull();
        assertThat(actActivityMapper.findByIdAny(activityId).getSignupCount()).isEqualTo(1);
    }

    // ===== 第 43 课：院级收口（全校活动池 → 本院活动池） =====

    @Test
    @DisplayName("创建活动-主办学院归属规则")
    void create_collegeOwnershipRules() {
        // ① admin 不归属任何学院：必须显式传 collegeId，缺失 400"请选择主办学院"
        loginByUsername("admin");
        ActivityCreate noCollege = newActivity(5);
        BusinessException ex = assertThrows(BusinessException.class, () -> activityService.create(noCollege));
        assertThat(ex.getMessage()).contains("请选择主办学院");

        // ② admin 传了 collegeId → 按指定学院落库（系统兜底场景）
        ActivityCreate asAdmin = newActivity(5);
        asAdmin.setCollegeId(1L);
        Long id1 = activityService.create(asAdmin);
        assertThat(actActivityMapper.findByIdAny(id1).getCollegeId()).isEqualTo(1L);

        // ③ 学生管理员传别院 id → 一律忽略、强制本院（防越权指定主办学院）
        loginByUsername("stuadmin");
        ActivityCreate sneaky = newActivity(5);
        sneaky.setCollegeId(999L);
        Long id2 = activityService.create(sneaky);
        assertThat(actActivityMapper.findByIdAny(id2).getCollegeId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("报名-跨院活动按 404 防探测")
    void signup_crossCollegeShould404() {
        // stuadmin（计算机学院）建并发布活动
        Long id = createAndPublishActivity(10);

        // 外国语学院的来报名：他不在本院活动池里看到它，直接调接口也按"活动不存在"拒绝——
        // 用 404 而不是 403，连"这场活动存在但你不许报"都不透露（防探测，第 32 课详情接口的老口径）
        String foreignNo = createStudentAccount(4L);   // 种子班级 4 = EN2401（外国语学院）
        loginByUsername(foreignNo);

        BusinessException ex = assertThrows(BusinessException.class, () -> activityService.signup(id, null));
        assertThat(ex.getMessage()).contains("活动不存在");

        // 列表/详情同口径：这场活动对该学生整体不可见
        ActivityQuery q = new ActivityQuery();
        q.setPageSize(100);
        assertThat(activityService.page(q).getRecords()).noneMatch(v -> v.getId().equals(id));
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
        return createStudentAccount(1L);
    }

    /** 指定班级建档（第 43 课跨院反例用）：班级 1 = SE2401 计算机学院，班级 4 = EN2401 外国语学院 */
    private String createStudentAccount(Long classId) {
        String studentNo = uniqueNo();
        loginByUsername("admin");
        StuStudentCreate d = new StuStudentCreate();
        d.setStudentNo(studentNo);
        d.setName("活动测试学生");
        d.setGender(1);
        d.setClassId(classId);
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
