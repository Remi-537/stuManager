package com.kk.stumanager.modules.student.service;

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
import com.kk.stumanager.modules.student.dto.EduClassCreate;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.dto.StuStudentQuery;
import com.kk.stumanager.modules.student.entity.StuStudent;
import com.kk.stumanager.modules.student.vo.StuStudentVO;
import com.kk.stumanager.modules.system.dto.SysUserCreate;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.modules.system.entity.SysRole;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysRoleService;
import com.kk.stumanager.modules.system.service.SysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 学生档案服务测试。
 *
 * 重点覆盖当前模块两个设计要点：
 * ① 建档 = 跨模块事务双写（登录账号 + 学生角色 + 档案）；
 * ② 数据权限第一版：dean/书记本院 / 辅导员本班 / 学生本人 + 越权与"不存在"同口径 404（整改 H-15）。
 */
@SpringBootTest
@Transactional
@DisplayName("学生档案服务测试")
class StuStudentServiceTest {

    @Autowired private StuStudentService stuStudentService;
    @Autowired private SysUserService sysUserService;
    @Autowired private SysRoleService sysRoleService;
    @Autowired private EduClassService eduClassService;

    /** 学号唯一后缀（同一毫秒内多次调用也不会撞） */
    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        // Sa-Token 依赖 Web 请求上下文，纯 Service 测试没有请求——
        // 用官方 mock（SaRequestForMock/SaStorageForMock）手动初始化上下文，再模拟登录
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        // 默认以院长（dean，计算机学院）身份跑——业务最高角色、数据范围=本院；
        // 角色范围的用例内部自行切换登录态
        loginDean();
    }

    /** 切回院长登录态（dean 种子用户归属计算机学院 1——lesson21） */
    private void loginDean() {
        StpUtil.login(sysUserService.findByUsername("dean").getId());
    }

    @AfterEach
    void logoutAndClearContext() {
        StpUtil.logout();
        SaHolder.getContext().clearContext();   // 清理线程上下文，避免影响后续用例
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

    /** 快捷建档入参：挂种子班级 1（SE2401，计算机学院/软件工程） */
    private StuStudentCreate dto(String studentNo) {
        StuStudentCreate d = new StuStudentCreate();
        d.setStudentNo(studentNo);
        d.setName("测试学生");
        d.setGender(1);
        d.setClassId(1L);
        d.setEnrollYear("2025");
        d.setIdCard("110101199001011234");
        return d;
    }

    /** 用户管理「新增学生」入参：账号与学号可分别指定，默认挂种子班级 1 */
    private SysUserCreate studentAccountDto(String username, String studentNo) {
        SysUserCreate d = new SysUserCreate();
        d.setUsername(username);
        d.setPassword("123456");
        d.setRealName("用户管理建档");
        d.setUserType(2);
        d.setUserNo(studentNo);
        d.setClassId(1L);
        return d;
    }

    /** 按编码找角色 ID */
    private Long roleId(String code) {
        return sysRoleService.findAll().stream()
                .filter(r -> code.equals(r.getRoleCode()))
                .map(SysRole::getId).findFirst().orElseThrow();
    }

    /** 建测试账号（可选角色编码/身份类型/所属学院） */
    private Long createAccount(String roleCode, Integer userType, Long collegeId) {
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername("ut" + uniqueNo());
        reg.setPassword("123456");
        reg.setRealName("测试账号");
        Long uid = sysUserService.register(reg);
        SysUserUpdate upd = new SysUserUpdate();
        upd.setUserType(userType);
        if (collegeId != null) upd.setCollegeId(collegeId);
        sysUserService.update(uid, upd);
        if (roleCode != null) sysUserService.assignRoles(uid, List.of(roleId(roleCode)));
        return uid;
    }

    // ===== 建档（跨模块事务双写） =====

    @Test
    @DisplayName("建档-账号与档案双写且带学生角色")
    void create_shouldCreateAccountAndProfile() {
        String no = uniqueNo();
        Long sid = stuStudentService.create(dto(no));

        StuStudentVO vo = stuStudentService.findById(sid);
        assertThat(vo.getUserNo()).isEqualTo(no);        // 学号主权在 sys_user.user_no
        assertThat(vo.getUsername()).isEqualTo(no);      // 登录账号 = 学号

        SysUser account = sysUserService.findByUsername(no);
        assertThat(account.getUserType()).isEqualTo(2);                          // 学生身份
        assertThat(sysUserService.findRoleCodes(account.getId())).contains("student");   // 学生角色
    }

    @Test
    @DisplayName("建档-学号重复拒绝")
    void create_shouldRejectDuplicateStudentNo() {
        StuStudentCreate d = dto(uniqueNo());
        stuStudentService.create(d);
        BusinessException ex = assertThrows(BusinessException.class, () -> stuStudentService.create(d));
        assertThat(ex.getMessage()).contains("学号已存在");
    }

    @Test
    @DisplayName("建档-班级不存在拒绝")
    void create_shouldRejectMissingClass() {
        StuStudentCreate d = dto(uniqueNo());
        d.setClassId(999999L);
        BusinessException ex = assertThrows(BusinessException.class, () -> stuStudentService.create(d));
        assertThat(ex.getMessage()).contains("班级不存在");
    }

    @Test
    @DisplayName("建档-班级已软删拒绝（评审修复：软删状态不得作为有效引用）")
    void create_shouldRejectSoftDeletedClass() {
        // 建一个测试班并软删（软删前该班不能有学生）
        String code = uniqueNo();
        EduClassCreate cc = new EduClassCreate();
        cc.setClassCode(code.substring(0, Math.min(code.length(), 20)));
        cc.setClassName("已软删测试班");
        cc.setGrade("2025");
        cc.setCollegeId(1L);
        cc.setMajorId(1L);
        Long classId = eduClassService.create(cc);
        eduClassService.delete(classId);

        StuStudentCreate d = dto(uniqueNo());
        d.setClassId(classId);
        BusinessException ex = assertThrows(BusinessException.class, () -> stuStudentService.create(d));
        assertThat(ex.getMessage()).contains("班级不存在");
    }

    // ===== 用户管理「新增学生」：账号 + 档案 + 查重提示 =====

    @Test
    @DisplayName("用户管理新增学生-账号与档案双写并自动分配学生角色")
    void createStudentAccount_shouldCreateProfileAndStudentRole() {
        String username = "ut" + uniqueNo();
        String studentNo = uniqueNo();

        Long userId = stuStudentService.createStudentAccount(studentAccountDto(username, studentNo));

        SysUser account = sysUserService.findById(userId);
        assertThat(account.getUserType()).isEqualTo(2);
        assertThat(account.getUserNo()).isEqualTo(studentNo);
        assertThat(account.getCollegeId()).isEqualTo(1L);            // 归属学院按班级自动同步
        assertThat(sysUserService.findRoleCodes(userId)).contains("student");

        StuStudent profile = stuStudentService.findByUserId(userId);
        assertThat(profile).isNotNull();                             // 学生管理可见的关键：档案必须落库
        assertThat(profile.getName()).isEqualTo("用户管理建档");
        assertThat(profile.getClassId()).isEqualTo(1L);
        assertThat(profile.getEnrollYear()).isNotBlank();            // 入学年份取自班级年级
    }

    @Test
    @DisplayName("用户管理新增学生-学号已有学生档案时提示具体占用者")
    void createStudentAccount_duplicateStudent_shouldPromptExistingProfile() {
        String studentNo = uniqueNo();
        stuStudentService.createStudentAccount(studentAccountDto("ut" + uniqueNo(), studentNo));

        SysUserCreate duplicate = studentAccountDto("ut" + uniqueNo(), studentNo);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> stuStudentService.createStudentAccount(duplicate));

        assertThat(ex.getMessage()).contains("已存在学生档案").contains(studentNo).contains("学生管理");
    }

    @Test
    @DisplayName("用户管理新增学生-账号被普通用户占用时提示占用者")
    void createStudentAccount_occupiedAccount_shouldPromptOwner() {
        String username = "ut" + uniqueNo();
        SysUserCreate teacher = new SysUserCreate();
        teacher.setUsername(username);
        teacher.setPassword("123456");
        teacher.setRealName("已有教师");
        teacher.setUserType(1);
        sysUserService.create(teacher);

        SysUserCreate student = studentAccountDto(username, uniqueNo());
        BusinessException ex = assertThrows(BusinessException.class,
                () -> stuStudentService.createStudentAccount(student));

        assertThat(ex.getMessage()).contains("已被现有用户").contains("已有教师");
    }

    @Test
    @DisplayName("详情-身份证脱敏输出")
    void findById_shouldMaskIdCard() {
        Long sid = stuStudentService.create(dto(uniqueNo()));
        StuStudentVO vo = stuStudentService.findById(sid);
        assertThat(vo.getIdCard()).isEqualTo("1101********1234");   // 前4后4，中间打码
    }

    @Test
    @DisplayName("详情与列表-按当前规则返回完整手机号")
    void findByIdAndPage_shouldReturnFullPhone() {
        StuStudentCreate d = dto(uniqueNo());
        d.setPhone("13800001234");
        Long sid = stuStudentService.create(d);

        StuStudentVO vo = stuStudentService.findById(sid);
        assertThat(vo.getPhone()).isEqualTo("13800001234");

        // 列表与详情采用相同规则；访问范围仍由服务端校验。
        StuStudentQuery q = new StuStudentQuery();
        q.setKeyword(d.getStudentNo());
        q.setPageSize(100);
        List<StuStudentVO> rows = stuStudentService.page(q).getRecords();
        assertThat(rows).isNotEmpty();
        assertThat(rows).allSatisfy(row -> assertThat(row.getPhone()).isEqualTo("13800001234"));
    }

    @Test
    @DisplayName("编辑-兼容旧客户端星号占位值，保持原手机号")
    void update_shouldIgnoreMaskedPhone() {
        StuStudentCreate d = dto(uniqueNo());
        d.setPhone("13800005678");
        Long sid = stuStudentService.create(d);

        // 当前接口返回完整号码；仍兼容旧客户端或异常输入中的星号占位值。
        StuStudentCreate up = dto(d.getStudentNo());
        up.setPhone("138****5678");
        stuStudentService.update(sid, up);

        // 明文原值必须还在，不能被 "138****5678" 覆盖
        assertThat(stuStudentService.findByIdAny(sid).getPhone()).isEqualTo("13800005678");
    }

    @Test
    @DisplayName("编辑-完整学生档案字段均可保存")
    void update_shouldPersistCompleteProfile() {
        StuStudentCreate create = dto(uniqueNo());
        Long sid = stuStudentService.create(create);
        StuStudentCreate update = dto(create.getStudentNo());
        update.setFormerName("曾用名");
        update.setNationality("汉族");
        update.setPoliticalStatus("共青团员");
        update.setEnrollmentDate(LocalDate.of(2025, 9, 1));
        update.setEducationLevel("本科");
        update.setContactAddress("测试通讯地址");
        update.setHealthStatus("健康");
        update.setHighSchool("测试中学");
        update.setEmail("student@example.com");

        stuStudentService.update(sid, update);
        StuStudentVO result = stuStudentService.findById(sid);
        assertThat(result.getFormerName()).isEqualTo("曾用名");
        assertThat(result.getNationality()).isEqualTo("汉族");
        assertThat(result.getPoliticalStatus()).isEqualTo("共青团员");
        assertThat(result.getEnrollmentDate()).isEqualTo(LocalDate.of(2025, 9, 1));
        assertThat(result.getContactAddress()).isEqualTo("测试通讯地址");
        assertThat(result.getHighSchool()).isEqualTo("测试中学");
        assertThat(result.getEmail()).isEqualTo("student@example.com");
    }

    // ===== 数据权限第一版 =====

    @Test
    @DisplayName("数据权限-院长看本院（本院全见、外院不可见）")
    void scope_dean_shouldSeeOwnCollegeOnly() {
        String no1 = uniqueNo(), no2 = uniqueNo();
        stuStudentService.create(dto(no1));
        stuStudentService.create(dto(no2));
        // 外院学生：班级 4（EN2401 → 外国语学院）——由外院书记创建
        // （院长数据范围=本院，写闸拦外院班级；这是整改后的新语义）
        Long secretary2Id = createAccount("secretary", 1, 2L);
        StpUtil.logout();
        StpUtil.login(secretary2Id);
        String noOut = uniqueNo();
        StuStudentCreate out = dto(noOut);
        out.setClassId(4L);
        stuStudentService.create(out);

        // 院长（计算机学院 1）视角断言：本院全见、外院不可见（范围断言，边界场景 #24）
        // 【pageSize 显式放大】默认 10 条分页 + ORDER BY id ASC：库里学生变多后，
        // 本用例新造的学生会掉出第一页 → 断言假失败（用户导入真实学生后果然踩到）
        loginDean();
        StuStudentQuery q = new StuStudentQuery();
        q.setPageSize(100);
        PageResult<StuStudentVO> page = stuStudentService.page(q);
        List<String> nos = page.getRecords().stream().map(StuStudentVO::getUserNo).toList();
        assertThat(nos).contains(no1, no2);          // 本院学生全见
        assertThat(nos).doesNotContain(noOut);       // 外院学生不可见
    }

    @Test
    @DisplayName("数据权限-学生只能看自己，查别人 404（与不存在同口径）")
    void scope_student_shouldSeeOnlySelf() {
        String noA = uniqueNo(), noB = uniqueNo();
        stuStudentService.create(dto(noA));
        Long sidB = stuStudentService.create(dto(noB));
        Long uidA = sysUserService.findByUsername(noA).getId();

        StpUtil.logout();
        StpUtil.login(uidA);   // 切到学生 A 的登录态
        PageResult<StuStudentVO> page = stuStudentService.page(new StuStudentQuery());
        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getRecords().get(0).getUserNo()).isEqualTo(noA);
        // 越权查 B 的详情 → 404（与"学生不存在"同口径，整改 H-15）
        assertThrows(BusinessException.class, () -> stuStudentService.findById(sidB));
    }

    @Test
    @DisplayName("数据权限-辅导员只看本班")
    void scope_counselor_shouldSeeOwnClasses() {
        // 建辅导员账号，并给他带一个新班
        Long counselorId = createAccount("counselor", 1, null);
        String classCode = uniqueNo();
        EduClassCreate cc = new EduClassCreate();
        cc.setClassCode(classCode.substring(0, Math.min(classCode.length(), 20)));   // 截断到 20 位以内
        cc.setClassName("辅导员测试班");
        cc.setGrade("2025");
        cc.setCollegeId(1L);
        cc.setMajorId(1L);
        cc.setCounselorId(counselorId);
        Long classId = eduClassService.create(cc);
        // 本班学生 C；其他班学生 D（种子班级 1，非他带的班）
        String noC = uniqueNo();
        StuStudentCreate c = dto(noC);
        c.setClassId(classId);
        stuStudentService.create(c);
        String noD = uniqueNo();
        StuStudentCreate d = dto(noD);
        d.setClassId(1L);
        Long sidD = stuStudentService.create(d);

        StpUtil.logout();
        StpUtil.login(counselorId);
        PageResult<StuStudentVO> page = stuStudentService.page(new StuStudentQuery());
        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getRecords().get(0).getUserNo()).isEqualTo(noC);
        // 越权查别班学生 → 404（与"学生不存在"同口径，整改 H-15）
        assertThrows(BusinessException.class, () -> stuStudentService.findById(sidD));
    }

    @Test
    @DisplayName("数据权限-书记只看本院")
    void scope_secretary_shouldSeeOwnCollege() {
        Long secretaryId = createAccount("secretary", 1, 1L);   // 归属计算机学院(1)
        String noE = uniqueNo();
        StuStudentCreate e = dto(noE);
        e.setClassId(1L);            // SE2401 → 计算机学院(1)
        stuStudentService.create(e);
        // 外院学生：由外院(2)书记创建——起院长/书记写范围=本院，跨院建档须由该院账号执行
        Long secretary2Id = createAccount("secretary", 1, 2L);
        StpUtil.logout();
        StpUtil.login(secretary2Id);
        String noF = uniqueNo();
        StuStudentCreate f = dto(noF);
        f.setClassId(4L);            // EN2401 → 外国语学院(2)
        Long sidF = stuStudentService.create(f);

        StpUtil.logout();
        StpUtil.login(secretaryId);
        // 同上：显式放大 pageSize，避免被默认 10 条分页截断
        StuStudentQuery q = new StuStudentQuery();
        q.setPageSize(100);
        PageResult<StuStudentVO> page = stuStudentService.page(q);
        assertThat(page.getRecords()).allMatch(vo -> vo.getCollegeId() != null && vo.getCollegeId() == 1L);
        List<String> nos = page.getRecords().stream().map(StuStudentVO::getUserNo).toList();
        assertThat(nos).contains(noE).doesNotContain(noF);
        // 越权查外院学生 → 404（与"学生不存在"同口径，整改 H-15）
        assertThrows(BusinessException.class, () -> stuStudentService.findById(sidF));
    }

    @Test
    @DisplayName("数据权限-书记未配置学院时看不到任何学生（评审修复：空范围≠全范围）")
    void scope_secretary_withoutCollege_shouldSeeNothing() {
        Long secretaryId = createAccount("secretary", 1, null);   // 不设 collegeId
        stuStudentService.create(dto(uniqueNo()));                // 库里有学生，但他一个都不能看

        StpUtil.logout();
        StpUtil.login(secretaryId);
        PageResult<StuStudentVO> page = stuStudentService.page(new StuStudentQuery());
        assertThat(page.getTotal()).isZero();
    }

    @Test
    @DisplayName("越权-学生不能编辑别人的档案")
    void update_shouldForbidOutOfScope() {
        String noA = uniqueNo(), noB = uniqueNo();
        stuStudentService.create(dto(noA));
        Long sidB = stuStudentService.create(dto(noB));
        Long uidA = sysUserService.findByUsername(noA).getId();

        StpUtil.logout();
        StpUtil.login(uidA);
        assertThrows(BusinessException.class, () -> stuStudentService.update(sidB, dto(noB)));
    }

    // ===== 软删 / 硬删 =====

    @Test
    @DisplayName("软删-删除后详情 404")
    void delete_shouldSoftDelete() {
        Long sid = stuStudentService.create(dto(uniqueNo()));
        stuStudentService.delete(sid);
        assertThrows(BusinessException.class, () -> stuStudentService.findById(sid));
    }

    @Test
    @DisplayName("软删-账号同步停用（评审修复）")
    void delete_shouldDisableAccount() {
        String no = uniqueNo();
        Long sid = stuStudentService.create(dto(no));
        stuStudentService.delete(sid);
        SysUser account = sysUserService.findByUsername(no);
        assertThat(account.getStatus()).isEqualTo(1);   // 已删学生不可再登录
    }

    @Test
    @DisplayName("硬删-账号连带清理（评审修复：学号可复用）")
    void deleteHard_shouldRemoveAccount() {
        String no = uniqueNo();
        Long sid = stuStudentService.create(dto(no));
        stuStudentService.deleteHard(sid);
        assertThat(sysUserService.findByUsername(no)).isNull();   // 账号物理删除
    }

    @Test
    @DisplayName("建档-中途失败整体回滚（评审修复：无孤儿账号）")
    @Transactional(propagation = Propagation.NOT_SUPPORTED)   // 挂起测试外层事务：让内层事务独立开启并真实回滚，否则同事务内看不到回滚效果
    void create_shouldRollbackOnFailure() {
        String no = uniqueNo();
        StuStudentCreate d = dto(no);
        d.setClassId(999999L);   // 班级校验发生在注册之后 → 验证注册被回滚
        assertThrows(BusinessException.class, () -> stuStudentService.create(d));
        assertThat(sysUserService.findByUsername(no)).isNull();   // 账号必须不存在
    }

    @Test
    @DisplayName("写权限-辅导员不能把学生建到别班（评审修复）")
    void create_shouldForbidOutOfScopeClass() {
        Long counselorId = createAccount("counselor", 1, null);
        // 给他带一个新班（否则任何班级都不在他的范围）
        String code = uniqueNo();
        EduClassCreate cc = new EduClassCreate();
        cc.setClassCode(code.substring(0, Math.min(code.length(), 20)));
        cc.setClassName("辅导员测试班");
        cc.setGrade("2025");
        cc.setCollegeId(1L);
        cc.setMajorId(1L);
        cc.setCounselorId(counselorId);
        eduClassService.create(cc);

        StpUtil.logout();
        StpUtil.login(counselorId);
        // 目标班级 1（种子班）不是他带的班 → 403
        BusinessException ex = assertThrows(BusinessException.class,
                () -> stuStudentService.create(dto(uniqueNo())));   // dto() 默认 classId=1
        assertThat(ex.getMessage()).contains("只能操作自己班级");
    }
}
