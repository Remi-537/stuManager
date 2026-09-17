package com.kk.stumanager.modules.party.service;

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
import com.kk.stumanager.modules.party.dto.PartyProfileCreate;
import com.kk.stumanager.modules.party.dto.PartyProfileQuery;
import com.kk.stumanager.modules.party.entity.PartyProcess;
import com.kk.stumanager.modules.party.entity.PartyProfile;
import com.kk.stumanager.modules.party.entity.PartyProfileType;
import com.kk.stumanager.modules.party.entity.PartyStage;
import com.kk.stumanager.modules.party.entity.PartyStageStatus;
import com.kk.stumanager.modules.party.mapper.PartyProcessMapper;
import com.kk.stumanager.modules.party.mapper.PartyProfileMapper;
import com.kk.stumanager.modules.party.vo.PartyProfileVO;
import com.kk.stumanager.modules.student.dto.EduClassCreate;
import com.kk.stumanager.modules.student.dto.StuStudentCreate;
import com.kk.stumanager.modules.student.service.EduClassService;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 党团档案服务测试（第 49 课改造版）。
 *
 * 覆盖：
 * ① 双档案并存：团员档案不挡入党流程档案（uk_student_type），同类型重复 400；
 * ② 建档类型闸：2(预备党员) 停用 → 400；profileType=1 学生档案双写阶段1流程行；=3 无流程行；
 * ③ 身份推导：列表 derivedIdentityText/stageProgressText；存量 stage=6 → 正式党员 + finished；
 * ④ 推进闸（角色与范围）：辅导员 403、跨院 404（防探测）、dean 兜底；
 * ⑤ 存量 stage_status 归一：1+complete_date → 2 幂等迁移；
 * ⑥ 分页 profileType 过滤与数据范围（本院/本班/本人）。
 * 流程/材料的端到端用例见 PartyDevelopFlowTest。
 */
@SpringBootTest
@Transactional
@DisplayName("党团档案服务测试（第49课）")
class PartyServiceTest {

    @Autowired private PartyService partyService;
    @Autowired private PartyProfileMapper partyProfileMapper;
    @Autowired private PartyProcessMapper partyProcessMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private EduClassService eduClassService;
    @Autowired private SysUserService sysUserService;
    @Autowired private SysRoleService sysRoleService;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        // Sa-Token 依赖 Web 请求上下文，纯 Service 测试没有请求——
        // 用官方 mock 手动初始化上下文（同款套路见 LeaveApproveServiceTest）
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        // 默认以院长（dean，计算机学院 1）身份跑——建档/推进他都能干（功能兜底）；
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

    private record StudentPair(Long userId, Long studentId) {
    }

    /** 建档前切回 dean（写路径数据权限=本院），建完切到新学生（默认进种子班级 1=计算机学院） */
    private StudentPair createStudent(Long classId) {
        loginDean();
        String no = uniqueNo();
        StuStudentCreate sc = new StuStudentCreate();
        sc.setStudentNo(no);
        sc.setName("测试学生");
        sc.setGender(1);
        sc.setClassId(classId);
        sc.setEnrollYear("2025");
        Long studentId = stuStudentService.create(sc);
        Long userId = sysUserService.findByUsername(no).getId();
        StpUtil.login(userId);
        return new StudentPair(userId, studentId);
    }

    /** 按编码找角色 ID */
    private Long roleId(String code) {
        return sysRoleService.findAll().stream()
                .filter(r -> code.equals(r.getRoleCode()))
                .map(SysRole::getId).findFirst().orElseThrow();
    }

    /** 建教师账号（角色 + 身份 + 学院归属），返回 userId */
    private Long createAccount(String roleCode, Integer userType, Long collegeId) {
        loginDean();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername("ut" + uniqueNo());
        reg.setPassword("123456");
        reg.setRealName("测试教师");
        Long uid = sysUserService.register(reg);
        SysUserUpdate upd = new SysUserUpdate();
        upd.setUserType(userType);
        if (collegeId != null) upd.setCollegeId(collegeId);
        sysUserService.update(uid, upd);
        if (roleCode != null) sysUserService.assignRoles(uid, List.of(roleId(roleCode)));
        return uid;
    }

    /** 把种子班级 1（SE2401，计算机学院）的辅导员换成指定用户 */
    private void setCounselorOfClass1(Long counselorId) {
        loginDean();
        EduClassCreate dto = new EduClassCreate();
        dto.setClassCode("SE2401");
        dto.setClassName("2024级软件工程1班");
        dto.setGrade("2024");
        dto.setCollegeId(1L);
        dto.setMajorId(1L);
        dto.setCounselorId(counselorId);
        dto.setSort(0);
        dto.setStatus(0);
        eduClassService.update(1L, dto);
    }

    /** 建档入参快捷构造（type 传 null → Service 默认团员 3） */
    private PartyProfileCreate profileDto(Long studentId, Integer type) {
        PartyProfileCreate d = new PartyProfileCreate();
        d.setStudentId(studentId);
        d.setProfileType(type);
        d.setBranchName("计算机学院学生第一党支部");
        d.setJoinDate(LocalDate.of(2024, 9, 1));
        d.setRemark("测试档案");
        return d;
    }

    /** 推进入参已简化为无请求体（lesson49 前端工包对齐）：直接调 partyService.advance(profileId) */

    // ===== 一、建档（双档案并存 + 类型闸 + 双写） =====

    @Test
    @DisplayName("建档-默认团员：无流程行（团员不进入党流程）")
    void createProfile_defaultLeague_noProcessRow() {
        StudentPair s = createStudent(1L);
        loginDean();

        Long profileId = partyService.createProfile(profileDto(s.studentId(), null));

        PartyProfile profile = partyProfileMapper.findByIdAny(profileId);
        assertThat(profile.getProfileType()).isEqualTo(PartyProfileType.LEAGUE.getCode());
        // 第 49 课：团员档案不再自动开流程行（旧版人人塞一条 stage1 是"身份与流程打架"的源头之一）
        assertThat(partyProcessMapper.findByStudent(s.studentId())).isEmpty();
    }

    @Test
    @DisplayName("建档-入党流程(1)：阶段1行双写；与团员档案并存（uk_student_type）")
    void createProfile_partyFlow_doubleWrite_andCoexist() {
        StudentPair s = createStudent(1L);
        loginDean();
        // 先建团员档案，再建入党流程档案——第 49 课唯一键改为 (student_id, profile_type) 后并存合法
        Long leagueId = partyService.createProfile(profileDto(s.studentId(), PartyProfileType.LEAGUE.getCode()));
        Long partyId = partyService.createProfile(profileDto(s.studentId(), PartyProfileType.MEMBER.getCode()));
        assertThat(leagueId).isNotEqualTo(partyId);

        // 双写：流程第 1 阶段行（入党申请，进行中）
        PartyProcess current = partyProcessMapper.findCurrentByStudent(s.studentId());
        assertThat(current).isNotNull();
        assertThat(current.getStage()).isEqualTo(PartyStage.APPLICANT.getCode());
        assertThat(current.getStageStatus()).isZero();

        // 同类型重复建档 → 业务话术 400（不同挡不同：判重按 (studentId,type) 口径）
        BusinessException dup = assertThrows(BusinessException.class,
                () -> partyService.createProfile(profileDto(s.studentId(), PartyProfileType.MEMBER.getCode())));
        assertThat(dup.getMessage()).contains("已有").contains("入党流程");
    }

    @Test
    @DisplayName("建档-类型2预备党员停用→400（身份由流程推导）")
    void createProfile_deprecatedType2_shouldThrow400() {
        StudentPair s = createStudent(1L);
        loginDean();
        BusinessException ex = assertThrows(BusinessException.class,
                () -> partyService.createProfile(profileDto(s.studentId(), 2)));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(400);
        assertThat(ex.getMessage()).contains("由流程推导");
    }

    @Test
    @DisplayName("建档-学生403；辅导员建外班学生403；本班放行")
    void createProfile_byStudent_orOutOfScope_shouldThrow403() {
        StudentPair a = createStudent(1L);
        BusinessException byStudent = assertThrows(BusinessException.class,
                () -> partyService.createProfile(profileDto(a.studentId(), null)));
        assertThat(byStudent.getMessage()).contains("仅辅导员/书记/院长");

        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        loginDean();
        String no2 = uniqueNo();
        StuStudentCreate sc2 = new StuStudentCreate();
        sc2.setStudentNo(no2);
        sc2.setName("二班学生");
        sc2.setGender(1);
        sc2.setClassId(2L);
        sc2.setEnrollYear("2025");
        Long sid2 = stuStudentService.create(sc2);

        StpUtil.login(counselorId);
        BusinessException outOfScope = assertThrows(BusinessException.class,
                () -> partyService.createProfile(profileDto(sid2, null)));
        assertThat(outOfScope.getMessage()).contains("无权操作该学生");

        partyService.createProfile(profileDto(a.studentId(), null));
        assertThat(partyProcessMapper.findByStudent(a.studentId())).isEmpty();   // 默认团员：无流程行
    }

    // ===== 二、推进的角色闸与范围闸（流程细节见 PartyDevelopFlowTest） =====

    @Test
    @DisplayName("推进-辅导员403（能建档推不了）；dean 兜底过角色闸")
    void advance_byCounselor403_deanFallback() {
        StudentPair s = createStudent(1L);
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        StpUtil.login(counselorId);
        Long profileId = partyService.createProfile(profileDto(s.studentId(), PartyProfileType.MEMBER.getCode()));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> partyService.advance(profileId));
        assertThat(ex.getErrorCode().getCode()).isEqualTo(403);
        assertThat(ex.getMessage()).contains("书记/院长");

        // dean 过角色闸后停在业务闸（未提交审核），证明角色判定放行而流程闸独立生效
        loginDean();
        BusinessException biz = assertThrows(BusinessException.class,
                () -> partyService.advance(profileId));
        assertThat(biz.getErrorCode().getCode()).isEqualTo(400);
        assertThat(biz.getMessage()).contains("尚未提交审核");
    }

    @Test
    @DisplayName("推进-跨院404防探测（本院书记推外院学生=档案不存在同文案）")
    void advance_outOfCollege_shouldThrow404() {
        Long secretary2Id = createAccount("secretary", 1, 2L);
        StpUtil.login(secretary2Id);
        String noOut = uniqueNo();
        StuStudentCreate scOut = new StuStudentCreate();
        scOut.setStudentNo(noOut);
        scOut.setName("外院学生");
        scOut.setGender(2);
        scOut.setClassId(4L);   // EN2401 → 外国语学院
        scOut.setEnrollYear("2025");
        Long sidOut = stuStudentService.create(scOut);
        Long profileOutId = partyService.createProfile(profileDto(sidOut, PartyProfileType.MEMBER.getCode()));

        Long secretary1Id = createAccount("secretary", 1, 1L);
        StpUtil.login(secretary1Id);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> partyService.advance(profileOutId));
        // 第 49 课统一口径：跨院=不存在（不给"存在但无权"的探测信号）
        assertThat(ex.getErrorCode().getCode()).isEqualTo(404);
        assertThat(ex.getMessage()).contains("党团档案不存在");
    }

    // ===== 三、身份推导与存量迁移 =====

    @Test
    @DisplayName("推导-存量stage=6行：derivedIdentityText=正式党员且finished=true")
    void develop_legacyStage6_isFullMember() {
        StudentPair s = createStudent(1L);
        loginDean();
        Long profileId = partyService.createProfile(profileDto(s.studentId(), PartyProfileType.MEMBER.getCode()));
        // 模拟 lesson49 存量迁移产物：旧"正式党员(5)"→ stage=6 的进行中行
        partyProcessMapper.findByStudent(s.studentId());   // 建档开出的 stage1 行存在，直接推平为终态
        PartyProcess legacy = new PartyProcess();
        legacy.setStudentId(s.studentId());
        legacy.setStage(PartyStage.FULL_MEMBER.getCode());
        legacy.setStageStatus(PartyStageStatus.IN_PROGRESS.getCode());
        legacy.setEnterDate(LocalDate.now());
        legacy.setCreateTime(LocalDateTime.now());
        partyProcessMapper.insert(legacy);
        // stage1 行（status=0）也还在：停留行取阶段最大者 → 应按 stage=6 推导
        List<PartyProcess> rows = partyProcessMapper.findByStudent(s.studentId());
        assertThat(rows).hasSize(2);

        var detail = partyService.developDetail(profileId);
        assertThat(detail.getDerivedIdentityText()).isEqualTo("正式党员");
        assertThat(detail.isFinished()).isTrue();
        assertThat(detail.getCurrentStage()).isEqualTo(PartyStage.FULL_MEMBER.getCode());
        // 五阶段全量矩阵恒返回
        assertThat(detail.getStages()).hasSize(5);
    }

    @Test
    @DisplayName("推导-myDevelop 无入党档案返回null（前端出递交入口）")
    void myDevelop_withoutPartyProfile_returnsNull() {
        StudentPair s = createStudent(1L);   // 当前已是学生登录态
        assertThat(partyService.myDevelop()).isNull();

        loginDean();
        partyService.createProfile(profileDto(s.studentId(), PartyProfileType.MEMBER.getCode()));
        StpUtil.login(s.userId());
        var detail = partyService.myDevelop();
        assertThat(detail).isNotNull();
        assertThat(detail.getDerivedIdentityText()).isEqualTo("入党申请人");
        assertThat(detail.isFinished()).isFalse();
    }

    @Test
    @DisplayName("存量归一-stage_status=1+完成日期 → 2（幂等）")
    void migrateLegacyCompleted_isIdempotent() {
        StudentPair s = createStudent(1L);
        PartyProcess legacy = new PartyProcess();
        legacy.setStudentId(s.studentId());
        legacy.setStage(PartyStage.APPLICANT.getCode());
        legacy.setStageStatus(PartyStageStatus.SUBMITTED.getCode());   // 旧语义 1=已完成
        legacy.setEnterDate(LocalDate.now());
        legacy.setCompleteDate(LocalDate.now());                       // 旧写入必带完成日期 → 可区分
        legacy.setCreateTime(LocalDateTime.now());
        partyProcessMapper.insert(legacy);

        assertThat(partyProcessMapper.migrateLegacyCompleted()).isEqualTo(1);
        // 重跑零命中 = 幂等（新语义的"1 已提交待审"不带完成日期，永不误伤）
        assertThat(partyProcessMapper.migrateLegacyCompleted()).isZero();
        assertThat(partyProcessMapper.findByStudent(s.studentId()).get(0).getStageStatus())
                .isEqualTo(PartyStageStatus.ADVANCED.getCode());
    }

    // ===== 四、分页：过滤、数据范围、推导列 =====

    @Test
    @DisplayName("分页-profileType过滤：党员页只出入党流程档案（双档案学生按type各归各页）")
    void profilePage_filterByProfileType() {
        StudentPair s = createStudent(1L);
        loginDean();
        partyService.createProfile(profileDto(s.studentId(), PartyProfileType.LEAGUE.getCode()));
        partyService.createProfile(profileDto(s.studentId(), PartyProfileType.MEMBER.getCode()));

        PartyProfileQuery q = new PartyProfileQuery();
        q.setProfileType(PartyProfileType.MEMBER.getCode());
        q.setPageNum(1);
        q.setPageSize(100);
        PageResult<PartyProfileVO> partyPage = partyService.profilePage(q);
        assertThat(partyPage.getRecords()).isNotEmpty()
                .allMatch(vo -> Integer.valueOf(PartyProfileType.MEMBER.getCode()).equals(vo.getProfileType()));
        PartyProfileVO mine = partyPage.getRecords().stream()
                .filter(vo -> s.studentId().equals(vo.getStudentId())).findFirst().orElseThrow();
        // 列表"身份"列=推导值，不再是写死的 profileType 文案
        assertThat(mine.getDerivedIdentityText()).isEqualTo("入党申请人");
        assertThat(mine.getStageProgressText()).isEqualTo("已传0/应传3·待审0");
        assertThat(mine.getCurrentStageText()).isEqualTo(PartyStage.APPLICANT.getText());

        PartyProfileQuery q3 = new PartyProfileQuery();
        q3.setProfileType(PartyProfileType.LEAGUE.getCode());
        q3.setPageNum(1);
        q3.setPageSize(100);
        assertThat(partyService.profilePage(q3).getRecords())
                .filteredOn(vo -> s.studentId().equals(vo.getStudentId()))
                .allMatch(vo -> "团员".equals(vo.getDerivedIdentityText()));
    }

    @Test
    @DisplayName("分页-学生只看自己；院长本院可见、外院不可见")
    void profilePage_scope() {
        StudentPair a = createStudent(1L);
        loginDean();
        partyService.createProfile(profileDto(a.studentId(), null));

        Long secretary2Id = createAccount("secretary", 1, 2L);
        StpUtil.login(secretary2Id);
        String noB = uniqueNo();
        StuStudentCreate scB = new StuStudentCreate();
        scB.setStudentNo(noB);
        scB.setName("外院建档学生");
        scB.setGender(2);
        scB.setClassId(4L);
        scB.setEnrollYear("2025");
        Long sidB = stuStudentService.create(scB);
        partyService.createProfile(profileDto(sidB, null));

        StpUtil.login(a.userId());
        PartyProfileQuery q1 = new PartyProfileQuery();
        q1.setPageNum(1);
        q1.setPageSize(100);
        PageResult<PartyProfileVO> pageA = partyService.profilePage(q1);
        assertThat(pageA.getRecords()).isNotEmpty();
        assertThat(pageA.getRecords()).allMatch(vo -> vo.getStudentId().equals(a.studentId()));

        loginDean();
        PartyProfileQuery q2 = new PartyProfileQuery();
        q2.setPageNum(1);
        q2.setPageSize(100);
        PageResult<PartyProfileVO> pageDean = partyService.profilePage(q2);
        assertThat(pageDean.getRecords())
                .anyMatch(vo -> a.studentId().equals(vo.getStudentId()))
                .noneMatch(vo -> "外院建档学生".equals(vo.getStudentName()));
    }

    @Test
    @DisplayName("分页-没带班的辅导员看空页（空范围≠全范围，踩坑 #22）")
    void profilePage_counselorWithoutClasses_emptyPage() {
        StudentPair s = createStudent(1L);
        loginDean();
        partyService.createProfile(profileDto(s.studentId(), null));

        Long counselorNoClass = createAccount("counselor", 1, null);
        StpUtil.login(counselorNoClass);
        PartyProfileQuery q = new PartyProfileQuery();
        q.setPageNum(1);
        q.setPageSize(100);
        PageResult<PartyProfileVO> page = partyService.profilePage(q);
        assertThat(page.getTotal()).isZero();
        assertThat(page.getRecords()).isEmpty();
    }

    // ===== 五、编辑与删除 =====

    @Test
    @DisplayName("编辑-支部可改、软删deleted=1；团员改入党流程自动补阶段1行")
    void updateAndDeleteProfile_shouldWork() {
        StudentPair s = createStudent(1L);
        loginDean();
        Long id = partyService.createProfile(profileDto(s.studentId(), null));

        PartyProfileCreate upd = profileDto(s.studentId(), PartyProfileType.MEMBER.getCode());
        upd.setBranchName("计算机学院学生第二党支部");
        partyService.updateProfile(id, upd);
        PartyProfile after = partyProfileMapper.findByIdAny(id);
        assertThat(after.getBranchName()).isEqualTo("计算机学院学生第二党支部");
        assertThat(after.getProfileType()).isEqualTo(PartyProfileType.MEMBER.getCode());
        // 3→1 的类型升级必须补开流程行（"有档案无流程"的半初始化态不允许出现）
        assertThat(partyProcessMapper.findCurrentByStudent(s.studentId())).isNotNull();

        partyService.deleteProfile(id);
        assertThat(partyProfileMapper.findByIdAny(id).getDeleted()).isEqualTo(1);
    }
}
