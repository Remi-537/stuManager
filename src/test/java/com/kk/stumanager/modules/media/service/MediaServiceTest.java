package com.kk.stumanager.modules.media.service;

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
import com.kk.stumanager.modules.media.dto.MediaInfoCreate;
import com.kk.stumanager.modules.media.dto.MediaInfoQuery;
import com.kk.stumanager.modules.media.dto.MediaInfoUpdate;
import com.kk.stumanager.modules.media.entity.MediaInfo;
import com.kk.stumanager.modules.media.mapper.MediaInfoMapper;
import com.kk.stumanager.modules.media.vo.MediaInfoVO;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.service.StuStudentService;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysRole;
import com.kk.stumanager.modules.system.service.SysRoleService;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 媒体信息服务测试（第 39 课）。
 *
 * 覆盖本课核心知识点：
 * ① 登记：三列冗余同源、辅导员本班范围校验、学生无权限 403；
 * ② 数据范围：辅导员本班、未带班辅导员 0 条、学生不可见管理列表；
 * ③ 编辑：字段覆盖成功、越权 403；
 * ④ 删除：书记可删、辅导员不可删 403、软删除后列表不可见。
 */
@SpringBootTest
@Transactional
@DisplayName("媒体信息服务测试")
class MediaServiceTest {

    @Autowired private MediaService mediaService;
    @Autowired private MediaInfoMapper mediaInfoMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private SysUserService sysUserService;
    @Autowired private SysRoleService sysRoleService;
    @Autowired private JdbcTemplate jdbcTemplate;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        loginDean();
    }

    @AfterEach
    void logoutAndClearContext() {
        StpUtil.logout();
        SaHolder.getContext().clearContext();
    }

    private static class MockSaResponse implements SaResponse {
        @Override public Object getSource() { return null; }
        @Override public SaResponse setStatus(int sc) { return this; }
        @Override public SaResponse setHeader(String name, String value) { return this; }
        @Override public SaResponse addHeader(String name, String value) { return this; }
        @Override public Object redirect(String url) { return null; }
    }

    // ===== 工具方法 =====

    private String uniqueNo() {
        return "MD" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    private void loginDean() {
        StpUtil.login(sysUserService.findByUsername("dean").getId());
    }

    private Long roleId(String code) {
        return sysRoleService.findAll().stream()
                .filter(r -> code.equals(r.getRoleCode()))
                .map(SysRole::getId).findFirst().orElseThrow();
    }

    private Long createAccount(String roleCode, Integer userType, Long collegeId) {
        loginDean();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername("mdc" + uniqueNo());
        reg.setPassword("123456");
        reg.setRealName("媒体测试教师");
        Long uid = sysUserService.register(reg);
        SysUserUpdate upd = new SysUserUpdate();
        upd.setUserType(userType);
        if (collegeId != null) upd.setCollegeId(collegeId);
        sysUserService.update(uid, upd);
        if (roleCode != null) sysUserService.assignRoles(uid, List.of(roleId(roleCode)));
        return uid;
    }

    private void assignCounselorClass(Long counselorId, Long classId) {
        jdbcTemplate.update("UPDATE edu_class SET counselor_id = ? WHERE id = ?", counselorId, classId);
    }

    private Long createStudent(Long classId) {
        loginDean();
        String no = uniqueNo();
        StuStudentCreate sc = new StuStudentCreate();
        sc.setStudentNo(no);
        sc.setName("媒体测试学生");
        sc.setGender(1);
        sc.setClassId(classId);
        sc.setEnrollYear("2025");
        return stuStudentService.create(sc);
    }

    private MediaInfoCreate createDto(Long studentId) {
        MediaInfoCreate d = new MediaInfoCreate();
        d.setStudentId(studentId);
        d.setPlatform(2);
        d.setAccountName("测试账号");
        d.setAccountUrl("https://example.com/test");
        d.setContentType(2);
        d.setFollowerCount(100);
        d.setRemark("测试备注");
        return d;
    }

    private MediaInfoQuery pageQuery() {
        MediaInfoQuery q = new MediaInfoQuery();
        q.setPageNum(1);
        q.setPageSize(50);
        return q;
    }

    private Long loginCounselorWithClass() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        StpUtil.login(counselorId);
        return counselorId;
    }

    private Long loginSecretary() {
        Long secretaryId = createAccount("secretary", 1, 1L);
        StpUtil.login(secretaryId);
        return secretaryId;
    }

    // ===== 一、登记 =====

    @Test
    @DisplayName("登记-成功：三列冗余同源、状态默认在运营")
    void create_shouldFillScopeColumnsFromStudent() {
        Long studentId = createStudent(1L);
        loginCounselorWithClass();

        Long id = mediaService.create(createDto(studentId));

        MediaInfo info = mediaInfoMapper.findById(id);
        assertThat(info).isNotNull();
        assertThat(info.getStudentId()).isEqualTo(studentId);
        assertThat(info.getClassId()).isEqualTo(1L);
        assertThat(info.getCollegeId()).isEqualTo(1L);
        assertThat(info.getStatus()).isEqualTo(0);
        assertThat(info.getCreatorId()).isEqualTo(StpUtil.getLoginIdAsLong());
    }

    @Test
    @DisplayName("登记-辅导员越权为他班学生登记 403")
    void create_shouldRejectCounselorOutOfScope() {
        Long studentId = createStudent(1L);
        Long counselorId = createAccount("counselor", 1, 1L);
        StpUtil.login(counselorId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> mediaService.create(createDto(studentId)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    @Test
    @DisplayName("登记-学生无权限 403")
    void create_shouldRejectStudent() {
        Long studentId = createStudent(1L);
        Long stuUserId = stuStudentService.findByIdAny(studentId).getUserId();
        StpUtil.login(stuUserId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> mediaService.create(createDto(studentId)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    // ===== 二、列表与数据范围 =====

    @Test
    @DisplayName("列表-辅导员本班可见")
    void page_shouldShowCounselorOwnClass() {
        Long studentId = createStudent(1L);
        loginCounselorWithClass();
        Long id = mediaService.create(createDto(studentId));

        PageResult<MediaInfoVO> page = mediaService.page(pageQuery());
        assertThat(page.getRecords()).anyMatch(r -> r.getId().equals(id));
    }

    @Test
    @DisplayName("列表-未带班辅导员 0 条")
    void page_shouldGiveEmptyToCounselorWithoutClass() {
        Long studentId = createStudent(1L);
        loginSecretary();
        mediaService.create(createDto(studentId));

        Long counselorId = createAccount("counselor", 1, 1L);
        StpUtil.login(counselorId);
        PageResult<MediaInfoVO> page = mediaService.page(pageQuery());
        assertThat(page.getTotal()).isEqualTo(0);
    }

    @Test
    @DisplayName("列表-学生无权限 403")
    void page_shouldRejectStudent() {
        Long studentId = createStudent(1L);
        Long stuUserId = stuStudentService.findByIdAny(studentId).getUserId();
        StpUtil.login(stuUserId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> mediaService.page(pageQuery()));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    @Test
    @DisplayName("列表-文案翻译正确")
    void page_shouldTranslateTexts() {
        Long studentId = createStudent(1L);
        loginSecretary();
        Long id = mediaService.create(createDto(studentId));

        PageResult<MediaInfoVO> page = mediaService.page(pageQuery());
        MediaInfoVO vo = page.getRecords().stream().filter(r -> r.getId().equals(id)).findFirst().orElseThrow();
        assertThat(vo.getPlatformText()).isEqualTo("抖音");
        assertThat(vo.getStatusText()).isEqualTo("在运营");
    }

    // ===== 三、我的媒体信息 =====

    @Test
    @DisplayName("我的媒体信息-仅返回本人记录")
    void myPage_shouldReturnOnlyOwnRecords() {
        Long studentId1 = createStudent(1L);
        loginSecretary();
        Long id1 = mediaService.create(createDto(studentId1));

        Long studentId2 = createStudent(1L);
        mediaService.create(createDto(studentId2));

        Long stuUserId1 = stuStudentService.findByIdAny(studentId1).getUserId();
        StpUtil.login(stuUserId1);
        PageResult<MediaInfoVO> page = mediaService.myPage(pageQuery());
        assertThat(page.getRecords()).allMatch(r -> r.getStudentId().equals(studentId1));
        assertThat(page.getRecords()).anyMatch(r -> r.getId().equals(id1));
    }

    // ===== 四、编辑 =====

    @Test
    @DisplayName("编辑-字段覆盖成功")
    void update_shouldPatchFields() {
        Long studentId = createStudent(1L);
        loginCounselorWithClass();
        Long id = mediaService.create(createDto(studentId));

        MediaInfoUpdate upd = new MediaInfoUpdate();
        upd.setAccountName("新账号名");
        upd.setStatus(1);
        upd.setFollowerCount(500);
        mediaService.update(id, upd);

        MediaInfo info = mediaInfoMapper.findById(id);
        assertThat(info.getAccountName()).isEqualTo("新账号名");
        assertThat(info.getStatus()).isEqualTo(1);
        assertThat(info.getFollowerCount()).isEqualTo(500);
        assertThat(info.getUpdateTime()).isNotNull();
    }

    @Test
    @DisplayName("编辑-辅导员越权他班 403")
    void update_shouldRejectCounselorOutOfScope() {
        Long studentId = createStudent(1L);
        loginSecretary();
        Long id = mediaService.create(createDto(studentId));

        Long counselorId = createAccount("counselor", 1, 1L);
        StpUtil.login(counselorId);
        MediaInfoUpdate upd = new MediaInfoUpdate();
        upd.setAccountName("hack");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> mediaService.update(id, upd));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    // ===== 五、删除 =====

    @Test
    @DisplayName("删除-书记成功（软删除）")
    void delete_shouldSoftDeleteBySecretary() {
        Long studentId = createStudent(1L);
        loginSecretary();
        Long id = mediaService.create(createDto(studentId));

        mediaService.delete(id);

        assertThat(mediaInfoMapper.findById(id)).isNull();
        PageResult<MediaInfoVO> page = mediaService.page(pageQuery());
        assertThat(page.getRecords()).noneMatch(r -> r.getId().equals(id));
    }

    @Test
    @DisplayName("删除-辅导员无权限 403")
    void delete_shouldRejectCounselor() {
        Long studentId = createStudent(1L);
        loginSecretary();
        Long id = mediaService.create(createDto(studentId));

        loginCounselorWithClass();
        BusinessException ex = assertThrows(BusinessException.class,
                () -> mediaService.delete(id));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    // ===== 六、详情 =====

    @Test
    @DisplayName("详情-返回完整字段")
    void detail_shouldReturnFullFields() {
        Long studentId = createStudent(1L);
        loginSecretary();
        Long id = mediaService.create(createDto(studentId));

        MediaInfoVO vo = mediaService.detail(id);
        assertThat(vo.getId()).isEqualTo(id);
        assertThat(vo.getStudentId()).isEqualTo(studentId);
        assertThat(vo.getPlatformText()).isEqualTo("抖音");
        assertThat(vo.getStatusText()).isEqualTo("在运营");
    }
}