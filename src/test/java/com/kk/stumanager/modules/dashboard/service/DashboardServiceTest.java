package com.kk.stumanager.modules.dashboard.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.modules.dashboard.vo.DashboardChartItemVO;
import com.kk.stumanager.modules.dashboard.vo.DashboardVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 仪表盘学院口径测试。
 *
 * 【守住的口径】
 * ① 普通账号只统计本人学院（师生/党员/图表一致），别院数据不可见；
 * ② admin 不限学院，保持全校口径；
 * ③ 学生账号 sys_user.college_id 为空时回退到"档案→班级→学院"，本院仪表盘仍可见。
 */
@SpringBootTest
@Transactional
@DisplayName("仪表盘学院口径测试")
class DashboardServiceTest {

    @Autowired private DashboardService dashboardService;
    @Autowired private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void initSaContext() {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
    }

    @AfterEach
    void logoutAndClearContext() {
        StpUtil.logout();
        SaHolder.getContext().clearContext();
    }

    @Test
    @DisplayName("admin-统计全校，不受学院限制")
    void admin_shouldSeeWholeSchool() {
        StpUtil.login(1L);

        DashboardVO vo = dashboardService.summary();

        assertThat(vo.getStudentCount()).isEqualTo(countStudentsOfCollege(null));
        assertThat(vo.getTeacherCount()).isEqualTo(countTeachersOfCollege(null));
        assertThat(sum(vo.getStudentGenderStats())).isEqualTo(vo.getStudentCount());
        assertThat(sum(vo.getPartyBranchStats())).isEqualTo(vo.getPartyMemberCount());
    }

    @Test
    @DisplayName("普通账号-只统计本学院，别院学生不可见")
    void collegeUser_shouldOnlySeeOwnCollege() {
        // 班级 4 属于学院 2；造一名该学院学生，验证过滤不是"一律 0"
        // 先建账号再建档案：stu_student.user_id 有外键，档案不能指向不存在的账号
        jdbcTemplate.update("INSERT INTO sys_user (username, password, real_name, status, user_type, college_id) VALUES (?, ?, ?, ?, ?, ?)",
                "dash_college2", "x", "仪表盘二院账号", 0, 1, 2L);
        Long userId = jdbcTemplate.queryForObject(
                "SELECT id FROM sys_user WHERE username = 'dash_college2'", Long.class);
        jdbcTemplate.update("INSERT INTO stu_student (user_id, name, gender, class_id, status, deleted) VALUES (?, ?, ?, ?, ?, ?)",
                userId, "跨院测试生", 2, 4L, 0, 0);

        StpUtil.login(userId);
        DashboardVO vo = dashboardService.summary();

        assertThat(vo.getStudentCount()).isEqualTo(1L);
        assertThat(vo.getTeacherCount()).isZero();
        assertThat(vo.getPartyMemberCount()).isZero();
        assertThat(sum(vo.getStudentGenderStats())).isEqualTo(1L);
        assertThat(vo.getStudentGenderStats())
                .extracting(DashboardChartItemVO::getValue)
                .containsExactly(1L);
    }

    @Test
    @DisplayName("学生账号未存学院-回退班级学院，仍能看到本院仪表盘")
    void studentWithoutUserCollege_shouldFallBackToClassCollege() {
        // 用例独立建立无账号学院、但档案归属班级的学生，不依赖固定用户ID。
        String username = "dash_fallback_" + java.util.UUID.randomUUID().toString().replace("-", "");
        jdbcTemplate.update("INSERT INTO sys_user (username,password,real_name,status,user_type,college_id) VALUES (?,?,?,?,?,?)",
                username, "test-only", "仪表盘回退测试学生", 0, 2, null);
        Long userId = jdbcTemplate.queryForObject("SELECT id FROM sys_user WHERE username=?", Long.class, username);
        jdbcTemplate.update("INSERT INTO stu_student (user_id,name,gender,class_id,status,deleted) VALUES (?,?,?,?,?,?)",
                userId, "仪表盘回退测试学生", 1, 1L, 0, 0);
        StpUtil.login(userId);
        DashboardVO vo = dashboardService.summary();

        long college1Students = countStudentsOfCollege(1L);
        assertThat(college1Students).isPositive();
        assertThat(vo.getStudentCount()).isEqualTo(college1Students);
        assertThat(vo.getTeacherCount()).isEqualTo(countTeachersOfCollege(1L));
    }

    // ==================== 工具方法 ====================

    private long countStudentsOfCollege(Long collegeId) {
        if (collegeId == null) {
            return jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM stu_student WHERE deleted = 0 AND status = 0", Long.class);
        }
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM stu_student s JOIN edu_class c ON c.id = s.class_id AND c.deleted = 0 "
                        + "WHERE s.deleted = 0 AND s.status = 0 AND c.college_id = ?", Long.class, collegeId);
    }

    private long countTeachersOfCollege(Long collegeId) {
        String sql = "SELECT COUNT(DISTINCT ur.user_id) FROM sys_user u "
                + "JOIN sys_user_role ur ON ur.user_id = u.id "
                + "JOIN sys_role r ON r.id = ur.role_id AND r.deleted = 0 "
                + "WHERE u.deleted = 0 AND u.status = 0 AND r.role_code IN ('dean', 'secretary', 'counselor')";
        if (collegeId == null) {
            return jdbcTemplate.queryForObject(sql, Long.class);
        }
        return jdbcTemplate.queryForObject(sql + " AND u.college_id = ?", Long.class, collegeId);
    }

    private long sum(java.util.List<DashboardChartItemVO> items) {
        return items.stream().mapToLong(DashboardChartItemVO::getValue).sum();
    }

    /** 最小可用的响应 mock（Cookie 写入等操作全部空实现，够 Sa-Token 内部调用即可） */
    private static class MockSaResponse implements SaResponse {
        @Override public Object getSource() { return null; }
        @Override public SaResponse setStatus(int sc) { return this; }
        @Override public SaResponse setHeader(String name, String value) { return this; }
        @Override public SaResponse addHeader(String name, String value) { return this; }
        @Override public Object redirect(String url) { return null; }
    }
}
