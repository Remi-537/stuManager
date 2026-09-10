package com.kk.stumanager.modules.leave.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.leave.dto.LeaveApplyCreate;
import com.kk.stumanager.modules.leave.entity.LeaveApply;
import com.kk.stumanager.modules.leave.entity.LeaveStatus;
import com.kk.stumanager.modules.leave.mapper.LeaveApplyMapper;
import com.kk.stumanager.modules.leave.vo.LeaveApplyVO;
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
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 请假申请服务测试（第 11 课）。
 *
 * 覆盖本课四个知识点：
 * ① 状态机初始流转：提交即"待辅导员审批"；
 * ② 天数计算：0.5 步进向上取整（BigDecimal 精度）；
 * ③ 校验分层：时间先后/类型字典是 Service 的业务规则；
 * ④ 数据权限：身份从登录态推导，非学生一律 403，且只能查到自己。
 */
@SpringBootTest
@Transactional
@DisplayName("请假申请服务测试")
class LeaveApplyServiceTest {

    @Autowired private LeaveApplyService leaveApplyService;
    @Autowired private LeaveApplyMapper leaveApplyMapper;   // 断言落库结果用
    @Autowired private StuStudentService stuStudentService;
    @Autowired private SysUserService sysUserService;

    /** 学号唯一后缀（同一毫秒内多次调用也不会撞） */
    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        // Sa-Token 依赖 Web 请求上下文，纯 Service 测试没有请求——
        // 用官方 mock 手动初始化上下文（与 StuStudentServiceTest 同款，刻意保留：测试类自包含）
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        // 默认以院长（dean）身份跑（建档等准备动作需要业务全量权限）；用例内部自行切换登录态
        loginDean();
    }

    /** 切换到 dean（院长）登录态——业务数据权限全放行（admin 只做系统管理，不参与业务） */
    private void loginDean() {
        StpUtil.login(sysUserService.findByUsername("dean").getId());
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

    // ===== 工具方法 =====

    private String uniqueNo() {
        return "UT" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    /**
     * 学生身份 + 档案的一对 ID（Java 17 record：不可变数据载体，替代手写 getter 的小类）。
     */
    private record StudentPair(Long userId, Long studentId) {
    }

    /** 建一个测试学生（事务双写：登录账号 + 档案），并把登录态切换成该学生 */
    private StudentPair createStudent() {
        String no = uniqueNo();
        // ★ 建档走"写路径数据权限"（踩坑 #22）：学生不能把档案建进班级——
        //   上一个用例可能已把登录态切成学生，所以建档前必须先切回院长
        loginDean();
        StuStudentCreate sc = new StuStudentCreate();
        sc.setStudentNo(no);        // 学号 = 登录账号
        sc.setName("测试学生");
        sc.setGender(1);
        sc.setClassId(1L);          // 种子班级 1（SE2401，计算机学院/软件工程）
        sc.setEnrollYear("2025");
        Long studentId = stuStudentService.create(sc);          // dean 建档放行
        Long userId = sysUserService.findByUsername(no).getId();
        StpUtil.login(userId);                                  // 切换登录态：以该学生身份操作
        return new StudentPair(userId, studentId);
    }

    /** 快捷构造申请入参：默认病假 24 小时 */
    private LeaveApplyCreate dto(String type, LocalDateTime start, LocalDateTime end) {
        LeaveApplyCreate d = new LeaveApplyCreate();
        d.setLeaveType(type);
        d.setStartTime(start);
        d.setEndTime(end);
        d.setReason("身体不适需要休息");
        return d;
    }

    // ===== 用例 =====

    @Test
    @DisplayName("提交-24小时整=1.0天，初始状态待辅导员审批")
    void apply_shouldCreatePendingCounselorWithFullDay() {
        StudentPair s = createStudent();
        LocalDateTime start = LocalDateTime.of(2026, 9, 1, 8, 0);

        Long id = leaveApplyService.apply(dto("sick", start, start.plusDays(1)));

        assertThat(id).isNotNull();
        LeaveApply row = leaveApplyMapper.findById(id);
        assertThat(row).isNotNull();
        assertThat(row.getStudentId()).isEqualTo(s.studentId());
        assertThat(row.getStatus()).isEqualTo(LeaveStatus.PENDING_COUNSELOR.getCode());
        assertThat(row.getDays()).isEqualByComparingTo(new BigDecimal("1.0"));   // 精确小数用 compareTo 断言
    }

    @Test
    @DisplayName("提交-6小时按0.5天向上取整")
    void apply_shouldRoundUpToHalfDay() {
        StudentPair s = createStudent();
        LocalDateTime start = LocalDateTime.of(2026, 9, 1, 8, 0);

        Long id = leaveApplyService.apply(dto("personal", start, start.plusHours(6)));

        LeaveApply row = leaveApplyMapper.findById(id);
        assertThat(row.getDays()).isEqualByComparingTo(new BigDecimal("0.5"));
    }

    @Test
    @DisplayName("提交-结束时间不晚于开始时间应抛业务异常")
    void apply_endNotAfterStart_shouldThrow() {
        createStudent();
        LeaveApplyCreate bad = dto("sick",
                LocalDateTime.of(2026, 9, 1, 10, 0),
                LocalDateTime.of(2026, 9, 1, 9, 0));

        BusinessException ex = assertThrows(BusinessException.class, () -> leaveApplyService.apply(bad));
        assertThat(ex.getMessage()).contains("晚于开始时间");
    }

    @Test
    @DisplayName("提交-请假类型不在字典里应抛业务异常")
    void apply_invalidLeaveType_shouldThrow() {
        createStudent();
        LeaveApplyCreate bad = dto("vacation",
                LocalDateTime.of(2026, 9, 1, 8, 0),
                LocalDateTime.of(2026, 9, 2, 8, 0));

        BusinessException ex = assertThrows(BusinessException.class, () -> leaveApplyService.apply(bad));
        assertThat(ex.getMessage()).contains("请假类型不存在");
    }

    @Test
    @DisplayName("提交-非学生（院长无档案）应抛 403 业务异常")
    void apply_notStudent_shouldThrow() {
        loginDean();   // 院长：有业务权限，但没有学生档案
        LeaveApplyCreate dto = dto("sick",
                LocalDateTime.of(2026, 9, 1, 8, 0),
                LocalDateTime.of(2026, 9, 2, 8, 0));

        BusinessException ex = assertThrows(BusinessException.class, () -> leaveApplyService.apply(dto));
        assertThat(ex.getMessage()).contains("仅学生可申请请假");
    }

    @Test
    @DisplayName("我的申请-只看到自己的，最新在前，状态/类型翻译成文案")
    void myPage_shouldReturnOnlyOwnWithTranslatedText() {
        StudentPair a = createStudent();
        leaveApplyService.apply(dto("sick",
                LocalDateTime.of(2026, 9, 1, 8, 0),
                LocalDateTime.of(2026, 9, 2, 8, 0)));   // A 的第一条
        Long aSecond = leaveApplyService.apply(dto("personal",
                LocalDateTime.of(2026, 10, 1, 8, 0),
                LocalDateTime.of(2026, 10, 3, 8, 0)));  // A 的第二条（最新）

        // 换一个学生 B，只申一条——验证"我的"范围
        StudentPair b = createStudent();
        leaveApplyService.apply(dto("official",
                LocalDateTime.of(2026, 9, 1, 8, 0),
                LocalDateTime.of(2026, 9, 2, 8, 0)));

        // A 的视角：2 条，全部是 A 自己的，最新在前
        StpUtil.login(a.userId());
        PageResult<LeaveApplyVO> pageA = leaveApplyService.myPage(1, 10);
        assertThat(pageA.getTotal()).isEqualTo(2);
        assertThat(pageA.getRecords()).hasSize(2);
        assertThat(pageA.getRecords()).allMatch(v -> v.getStudentId().equals(a.studentId()));
        assertThat(pageA.getRecords().get(0).getId()).isEqualTo(aSecond);          // ORDER BY id DESC
        assertThat(pageA.getRecords().get(0).getStatusText()).isEqualTo("待辅导员审批"); // 枚举翻译
        assertThat(pageA.getRecords().get(0).getLeaveTypeText()).isEqualTo("事假");     // 字典 JOIN 翻译

        // B 的视角：只有自己的 1 条
        StpUtil.login(b.userId());
        PageResult<LeaveApplyVO> pageB = leaveApplyService.myPage(1, 10);
        assertThat(pageB.getTotal()).isEqualTo(1);
        assertThat(pageB.getRecords().get(0).getStudentId()).isEqualTo(b.studentId());
    }

    @Test
    @DisplayName("我的申请-非学生应抛 403 业务异常")
    void myPage_notStudent_shouldThrow() {
        loginDean();
        BusinessException ex = assertThrows(BusinessException.class, () -> leaveApplyService.myPage(1, 10));
        assertThat(ex.getMessage()).contains("仅学生可查看请假记录");
    }
}
