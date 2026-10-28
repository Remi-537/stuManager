package com.kk.stumanager.modules.keyed.service;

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
import com.kk.stumanager.modules.keyed.dto.KeyedAttachmentInput;
import com.kk.stumanager.modules.keyed.dto.KeyedCaseCreate;
import com.kk.stumanager.modules.keyed.dto.KeyedCaseQuery;
import com.kk.stumanager.modules.keyed.dto.KeyedRecordCreate;
import com.kk.stumanager.modules.keyed.dto.KeyedResolveCreate;
import com.kk.stumanager.modules.keyed.entity.KeyedStudent;
import com.kk.stumanager.modules.keyed.mapper.KeyedStudentMapper;
import com.kk.stumanager.modules.keyed.vo.KeyedAttachmentVO;
import com.kk.stumanager.modules.keyed.vo.KeyedCaseDetailVO;
import com.kk.stumanager.modules.keyed.vo.KeyedCaseVO;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 重点关注服务测试（第 37 课）。
 *
 * 覆盖本课核心知识点：
 * ① 建档：三列冗余同源（classId/collegeId 从学生档案带出）、同学生同类别在档查重；
 * ② 数据范围：dean 本院、辅导员本班、未带班辅导员 0 条、学生完全不可见；
 * ③ 状态机：在档 → 已解除（终态不可回退）、重复解除 400、CAS 语义；
 * ④ 跟踪记录 append-only：在档可追加、已解除不可追加、时间线正序；
 * ⑤ 编辑约束：关联学生不可改；换类别时在档查重。
 */
@SpringBootTest
@Transactional
@DisplayName("重点关注服务测试")
class KeyedServiceTest {

    @Autowired private KeyedService keyedService;
    @Autowired private KeyedStudentMapper keyedStudentMapper;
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
        return "KD" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    private void loginDean() {
        StpUtil.login(sysUserService.findByUsername("dean").getId());
    }

    private void loginAdmin() {
        StpUtil.login(sysUserService.findByUsername("admin").getId());
    }

    private Long roleId(String code) {
        return sysRoleService.findAll().stream()
                .filter(r -> code.equals(r.getRoleCode()))
                .map(SysRole::getId).findFirst().orElseThrow();
    }

    /** 建教师账号（角色 + 身份 + 学院归属），返回 userId */
    private Long createAccount(String roleCode, Integer userType, Long collegeId) {
        loginDean();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername("utc" + uniqueNo());
        reg.setPassword("123456");
        reg.setRealName("重点关注测试教师");
        Long uid = sysUserService.register(reg);
        SysUserUpdate upd = new SysUserUpdate();
        upd.setUserType(userType);
        if (collegeId != null) upd.setCollegeId(collegeId);
        sysUserService.update(uid, upd);
        if (roleCode != null) sysUserService.assignRoles(uid, List.of(roleId(roleCode)));
        return uid;
    }

    /** 给辅导员挂班级（带班关系存在 edu_class.counselor_id） */
    private void assignCounselorClass(Long counselorId, Long classId) {
        jdbcTemplate.update("UPDATE edu_class SET counselor_id = ? WHERE id = ?", counselorId, classId);
    }

    /** 建学生档案（dean 建，进班级 1），返回 studentId */
    private Long createStudent(Long classId) {
        loginDean();
        String no = uniqueNo();
        StuStudentCreate sc = new StuStudentCreate();
        sc.setStudentNo(no);
        sc.setName("重点关注测试学生");
        sc.setGender(1);
        sc.setClassId(classId);
        sc.setEnrollYear("2025");
        return stuStudentService.create(sc);
    }

    private KeyedCaseCreate caseDto(Long studentId, int category, int level) {
        KeyedCaseCreate d = new KeyedCaseCreate();
        d.setStudentId(studentId);
        d.setCategory(category);
        d.setLevel(level);
        d.setReason("测试建档原因：需要持续跟踪关注");
        return d;
    }

    private KeyedCaseQuery pageQuery() {
        KeyedCaseQuery q = new KeyedCaseQuery();
        q.setPageNum(1);
        q.setPageSize(50);
        return q;
    }

    /** 以辅导员身份为本班学生建档的完整前置（辅导员 + 挂班 + 学生），返回 studentId */
    private Long prepareCounselorAndStudent() {
        Long counselorId = createAccount("counselor", 1, 1L);
        assignCounselorClass(counselorId, 1L);
        Long studentId = createStudent(1L);
        StpUtil.login(counselorId);
        return studentId;
    }

    // ===== 一、建档 =====

    @Test
    @DisplayName("建档-成功：三列冗余同源、状态为在档、建档人为登录人")
    void create_shouldFillScopeColumnsFromStudent() {
        Long studentId = prepareCounselorAndStudent();
        KeyedCaseCreate dto = caseDto(studentId, 1, 2);

        Long id = keyedService.create(dto);

        KeyedStudent keyed = keyedStudentMapper.findById(id);
        assertThat(keyed).isNotNull();
        assertThat(keyed.getStudentId()).isEqualTo(studentId);
        assertThat(keyed.getClassId()).isEqualTo(1L);
        assertThat(keyed.getCollegeId()).isEqualTo(1L);
        assertThat(keyed.getStatus()).isEqualTo(0);
        assertThat(keyed.getCreatorId()).isEqualTo(StpUtil.getLoginIdAsLong());
    }

    @Test
    @DisplayName("建档-同学生同类别在档查重 400")
    void create_shouldRejectDuplicateActiveCase() {
        Long studentId = prepareCounselorAndStudent();
        keyedService.create(caseDto(studentId, 1, 2));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> keyedService.create(caseDto(studentId, 1, 1)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("建档-同学生不同类别允许（一行 = 一个关注周期）")
    void create_shouldAllowDifferentCategory() {
        Long studentId = prepareCounselorAndStudent();
        Long id1 = keyedService.create(caseDto(studentId, 1, 2));
        Long id2 = keyedService.create(caseDto(studentId, 3, 1));
        assertThat(id1).isNotNull();
        assertThat(id2).isNotNull();
    }

    @Test
    @DisplayName("建档-辅导员越权为他班学生建档 403")
    void create_shouldRejectCounselorOutOfScope() {
        Long counselorId = createAccount("counselor", 1, 1L);
        // 该辅导员不带班：空范围落 [-1]，任何学生都不在范围内（踩坑 #28 语义）
        Long studentId = createStudent(1L);
        StpUtil.login(counselorId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> keyedService.create(caseDto(studentId, 1, 2)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    @Test
    @DisplayName("建档-学生角色无权限 403（模块对学生不可见）")
    void create_shouldRejectStudent() {
        Long studentId = createStudent(1L);
        Long stuUserId = stuStudentService.findByIdAny(studentId).getUserId();
        StpUtil.login(stuUserId);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> keyedService.create(caseDto(studentId, 1, 2)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
    }

    // ===== 二、列表与数据范围 =====

    @Test
    @DisplayName("列表-文案翻译正确（dean 本院）")
    void page_shouldTranslateTexts() {
        Long studentId = createStudent(1L);
        Long id = keyedService.create(caseDto(studentId, 1, 2));

        PageResult<KeyedCaseVO> page = keyedService.page(pageQuery());
        assertThat(page.getTotal()).isGreaterThanOrEqualTo(1);
        KeyedCaseVO vo = page.getRecords().stream().filter(r -> r.getId().equals(id)).findFirst().orElseThrow();
        assertThat(vo.getCategoryText()).isEqualTo("心理健康");
        assertThat(vo.getLevelText()).isEqualTo("重点");
        assertThat(vo.getStatusText()).isEqualTo("在档");
    }

    @Test
    @DisplayName("列表-未带班辅导员 0 条（空范围 ≠ 全范围）")
    void page_shouldGiveEmptyToCounselorWithoutClass() {
        Long studentId = createStudent(1L);
        keyedService.create(caseDto(studentId, 1, 2));

        Long counselorId = createAccount("counselor", 1, 1L);
        StpUtil.login(counselorId);
        PageResult<KeyedCaseVO> page = keyedService.page(pageQuery());
        assertThat(page.getTotal()).isEqualTo(0);
    }

    @Test
    @DisplayName("列表-学生不可见（范围兜底恒不匹配）")
    void page_shouldHideFromStudent() {
        Long studentId = createStudent(1L);
        keyedService.create(caseDto(studentId, 1, 2));

        Long stuUserId = stuStudentService.findByIdAny(studentId).getUserId();
        StpUtil.login(stuUserId);
        PageResult<KeyedCaseVO> page = keyedService.page(pageQuery());
        assertThat(page.getTotal()).isEqualTo(0);
    }

    @Test
    @DisplayName("详情-带出跟踪时间线且正序")
    void detail_shouldReturnTimeline() {
        Long studentId = prepareCounselorAndStudent();
        Long id = keyedService.create(caseDto(studentId, 1, 2));
        keyedService.addRecord(recordDto(id, LocalDateTime.now().minusDays(1)));
        keyedService.addRecord(recordDto(id, LocalDateTime.now()));

        KeyedCaseDetailVO vo = keyedService.detail(id);
        assertThat(vo.getRecords()).hasSize(2);
        assertThat(vo.getRecords().get(0).getRecordTime()).isBefore(vo.getRecords().get(1).getRecordTime());
        assertThat(vo.getRecords().get(0).getHelperName()).isNotBlank();
    }

    // ===== 三、编辑与解除 =====

    @Test
    @DisplayName("编辑-关联学生不可改 400")
    void update_shouldRejectChangingStudent() {
        Long studentId = prepareCounselorAndStudent();
        Long id = keyedService.create(caseDto(studentId, 1, 2));
        Long otherStudentId = createStudent(1L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> keyedService.update(id, caseDto(otherStudentId, 2, 1)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("编辑-换类别/等级/原因成功")
    void update_shouldPatchFields() {
        Long studentId = prepareCounselorAndStudent();
        Long id = keyedService.create(caseDto(studentId, 1, 2));

        keyedService.update(id, caseDto(studentId, 2, 1));
        KeyedStudent keyed = keyedStudentMapper.findById(id);
        assertThat(keyed.getCategory()).isEqualTo(2);
        assertThat(keyed.getLevel()).isEqualTo(1);
        assertThat(keyed.getStudentId()).isEqualTo(studentId);
    }

    @Test
    @DisplayName("解除-成功：状态推到已解除并写解除人与时间")
    void resolve_shouldTransitToResolved() {
        Long studentId = prepareCounselorAndStudent();
        Long id = keyedService.create(caseDto(studentId, 1, 2));

        keyedService.resolve(id, resolveDto());

        KeyedStudent keyed = keyedStudentMapper.findById(id);
        assertThat(keyed.getStatus()).isEqualTo(1);
        assertThat(keyed.getResolveBy()).isEqualTo(StpUtil.getLoginIdAsLong());
        assertThat(keyed.getResolveTime()).isNotNull();
    }

    @Test
    @DisplayName("解除-重复解除 400（终态不可回退）")
    void resolve_shouldRejectResolved() {
        Long studentId = prepareCounselorAndStudent();
        Long id = keyedService.create(caseDto(studentId, 1, 2));
        keyedService.resolve(id, resolveDto());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> keyedService.resolve(id, resolveDto()));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    @Test
    @DisplayName("解除-已解除后不可追加跟踪记录 400（append-only 关闭）")
    void addRecord_shouldRejectResolvedCase() {
        Long studentId = prepareCounselorAndStudent();
        Long id = keyedService.create(caseDto(studentId, 1, 2));
        keyedService.resolve(id, resolveDto());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> keyedService.addRecord(recordDto(id, LocalDateTime.now())));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
    }

    // ===== 四、逻辑删除 =====

    @Test
    @DisplayName("逻辑删除-列表不再展示（dean 操作）")
    void delete_shouldSoftDelete() {
        loginDean();
        Long studentId = createStudent(1L);
        Long id = keyedService.create(caseDto(studentId, 1, 2));

        keyedService.delete(id);

        assertThat(keyedStudentMapper.findById(id)).isNull();
        PageResult<KeyedCaseVO> page = keyedService.page(pageQuery());
        assertThat(page.getRecords()).noneMatch(r -> r.getId().equals(id));
    }

    // ===== 五、附件（第 74 课） =====

    @Test
    @DisplayName("附件-建档随单落库、详情按提交顺序返回；无附件返回空数组")
    void create_shouldSaveAttachments() {
        Long studentId = prepareCounselorAndStudent();
        KeyedCaseCreate dto = caseDto(studentId, 1, 2);
        dto.setAttachments(List.of(
                attachment("心理测评报告.pdf", "/api-dev/file/view/2026/10/" + uniqueNo() + ".pdf", 1024L),
                attachment("面谈照片.png", "/api-dev/file/view/2026/10/" + uniqueNo() + ".png", 2048L)));

        Long id = keyedService.create(dto);

        List<KeyedAttachmentVO> attachments = keyedService.detail(id).getAttachments();
        assertThat(attachments).extracting(KeyedAttachmentVO::getName)
                .containsExactly("心理测评报告.pdf", "面谈照片.png");
        assertThat(attachments.get(0).getSize()).isEqualTo(1024L);
        assertThat(attachments.get(0).getUrl()).startsWith("/api-dev/file/view/");

        Long plainId = keyedService.create(caseDto(studentId, 2, 1));
        assertThat(keyedService.detail(plainId).getAttachments()).isEmpty();
    }

    @Test
    @DisplayName("附件-非法地址 400（javascript: 不进库）")
    void create_shouldRejectUnsafeAttachmentUrl() {
        Long studentId = prepareCounselorAndStudent();
        KeyedCaseCreate dto = caseDto(studentId, 1, 2);
        dto.setAttachments(List.of(attachment("恶意脚本.js", "javascript:alert(1)", 10L)));

        BusinessException ex = assertThrows(BusinessException.class, () -> keyedService.create(dto));
        assertThat(ex.getMessage()).contains("附件地址不合法");
    }

    @Test
    @DisplayName("附件-超过 10 个 400")
    void create_shouldRejectTooManyAttachments() {
        Long studentId = prepareCounselorAndStudent();
        KeyedCaseCreate dto = caseDto(studentId, 1, 2);
        List<KeyedAttachmentInput> items = new java.util.ArrayList<>();
        for (int i = 1; i <= 11; i++) {
            items.add(attachment("材料" + i + ".pdf", "/api-dev/file/view/2026/10/" + uniqueNo() + ".pdf", 1L));
        }
        dto.setAttachments(items);

        BusinessException ex = assertThrows(BusinessException.class, () -> keyedService.create(dto));
        assertThat(ex.getMessage()).contains("最多上传 10 个附件");
    }

    @Test
    @DisplayName("编辑附件-null 保留原附件、数组整体替换、空数组清空")
    void update_shouldRespectAttachmentSemantics() {
        Long studentId = prepareCounselorAndStudent();
        KeyedCaseCreate create = caseDto(studentId, 1, 2);
        create.setAttachments(List.of(
                attachment("初始材料.pdf", "/api-dev/file/view/2026/10/" + uniqueNo() + ".pdf", 100L)));
        Long id = keyedService.create(create);

        // ① null（缺省）= 不改动：详情加载失败时前端不传数组，不能把已有附件冲掉
        keyedService.update(id, caseDto(studentId, 2, 1));
        assertThat(keyedService.detail(id).getAttachments()).hasSize(1);

        // ② 数组 = 整体替换
        KeyedCaseCreate replace = caseDto(studentId, 2, 1);
        replace.setAttachments(List.of(
                attachment("补充材料.pdf", "/api-dev/file/view/2026/10/" + uniqueNo() + ".pdf", 200L),
                attachment("补充照片.png", "/api-dev/file/view/2026/10/" + uniqueNo() + ".png", 300L)));
        keyedService.update(id, replace);
        assertThat(keyedService.detail(id).getAttachments()).extracting(KeyedAttachmentVO::getName)
                .containsExactly("补充材料.pdf", "补充照片.png");

        // ③ 空数组 = 清空
        KeyedCaseCreate clear = caseDto(studentId, 2, 1);
        clear.setAttachments(List.of());
        keyedService.update(id, clear);
        assertThat(keyedService.detail(id).getAttachments()).isEmpty();
    }

    // ===== 工具 =====

    private KeyedAttachmentInput attachment(String name, String url, Long size) {
        KeyedAttachmentInput input = new KeyedAttachmentInput();
        input.setName(name);
        input.setUrl(url);
        input.setSize(size);
        return input;
    }

    private KeyedResolveCreate resolveDto() {
        KeyedResolveCreate d = new KeyedResolveCreate();
        d.setResolveReason("风险解除，跟踪结束");
        return d;
    }

    private KeyedRecordCreate recordDto(Long keyedId, LocalDateTime time) {
        KeyedRecordCreate d = new KeyedRecordCreate();
        d.setKeyedId(keyedId);
        d.setRecordTime(time);
        d.setContent("测试帮扶内容：面谈一次，状态平稳");
        d.setEffect("效果良好");
        return d;
    }
}