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
import com.kk.stumanager.modules.party.dto.PartyAdvanceCreate;
import com.kk.stumanager.modules.party.dto.PartyProfileCreate;
import com.kk.stumanager.modules.party.dto.PartyProfileQuery;
import com.kk.stumanager.modules.party.entity.PartyProcess;
import com.kk.stumanager.modules.party.entity.PartyProfile;
import com.kk.stumanager.modules.party.entity.PartyProfileType;
import com.kk.stumanager.modules.party.entity.PartyStage;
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
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 党团管理服务测试（第 22 课 · 批次 2）。
 *
 * 覆盖第 17 课知识点 + 第 21~22 课权限整改语义：
 * ① 建档双写：档案 + 流程第 1 阶段行同一事务（回滚则都不落）；
 *    profileType 空 → 默认团员(3)；uk_student 唯一键兜底重复建档 → 400；
 * ② 五阶段推进：完成当前行（回填 完成日期/操作人/意见）+ 插入下一阶段行；
 *    第 5 阶段完成联动档案身份 → 正式党员(1)；再推进 → 400"没有进行中"；
 *    线性状态机用 next()（对比分支状态机用转移表）；
 * ③ 留痕审计：一阶段一行，时间线 5 行全已完成，approver/opinion 回填（findByStudent 断言）；
 * ④ 角色闸：建档 辅导员/书记/dean；推进仅 书记/dean（辅导员能建档但推不了）；
 * ⑤ 数据范围（第 22 课新语义）：dean/书记本院、辅导员本班、学生本人；没带班辅导员 = 空页。
 */
@SpringBootTest
@Transactional
@DisplayName("党团管理服务测试")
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

    /** 推进入参快捷构造 */
    private PartyAdvanceCreate advanceDto(String opinion) {
        PartyAdvanceCreate d = new PartyAdvanceCreate();
        d.setOpinion(opinion);
        return d;
    }

    // ===== 一、建档（双写 + 唯一键 + 角色闸） =====

    @Test
    @DisplayName("建档-dean成功：默认团员、档案+流程第1阶段行双写")
    void createProfile_byDean_defaultLeague_andDoubleWrite() {
        StudentPair s = createStudent(1L);
        loginDean();

        Long profileId = partyService.createProfile(profileDto(s.studentId(), null));

        // 档案：profileType 空 → 默认团员(3)
        assertThat(profileId).isNotNull();
        PartyProfile profile = partyProfileMapper.findByIdAny(profileId);
        assertThat(profile.getProfileType()).isEqualTo(PartyProfileType.LEAGUE.getCode());
        assertThat(profile.getBranchName()).isEqualTo("计算机学院学生第一党支部");

        // 双写：流程第 1 阶段行（入党申请人，进行中）
        PartyProcess current = partyProcessMapper.findCurrentByStudent(s.studentId());
        assertThat(current).isNotNull();
        assertThat(current.getStage()).isEqualTo(PartyStage.APPLICANT.getCode());
        assertThat(current.getStageStatus()).isZero();
        assertThat(current.getEnterDate()).isNotNull();
    }

    @Test
    @DisplayName("建档-指定预备党员生效；重复建档400（uk_student 兜底）")
    void createProfile_specifiedType_andDuplicateRejected() {
        StudentPair s = createStudent(1L);
        loginDean();

        // 显式指定身份=预备党员(2)
        Long profileId = partyService.createProfile(profileDto(s.studentId(),
                PartyProfileType.PROBATIONARY.getCode()));
        assertThat(partyProfileMapper.findByIdAny(profileId).getProfileType())
                .isEqualTo(PartyProfileType.PROBATIONARY.getCode());

        // 同一学生再建 → 唯一键冲突翻译成业务话术 400
        BusinessException dup = assertThrows(BusinessException.class,
                () -> partyService.createProfile(profileDto(s.studentId(), null)));
        assertThat(dup.getMessage()).contains("已有党团档案");
    }

    @Test
    @DisplayName("建档-学生403；辅导员建外班学生403")
    void createProfile_byStudent_orOutOfScope_shouldThrow403() {
        // 学生 A 自己不能建自己的档案（身份闸只认 辅导员/书记/dean）
        // createStudent 末尾已是学生登录态——正好直接用
        StudentPair a = createStudent(1L);
        BusinessException byStudent = assertThrows(BusinessException.class,
                () -> partyService.createProfile(profileDto(a.studentId(), null)));
        assertThat(byStudent.getMessage()).contains("仅辅导员/书记/院长");

        // 辅导员（班级 1）：建班级 2（同院）学生的档案 → 数据范围复核 403
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);
        loginDean();   // 班级 2 学生由 dean 建（辅导员对 2 班无写权限）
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

        // 反证：辅导员建本班学生的档案（角色 + 范围都对）→ 成功且双写落库
        partyService.createProfile(profileDto(a.studentId(), null));
        assertThat(partyProcessMapper.findCurrentByStudent(a.studentId())).isNotNull();
    }

    // ===== 二、五阶段推进（留痕 + 联动转正） =====

    @Test
    @DisplayName("推进-书记推进1→2：旧行回填完成字段、新行进行中、时间线2行")
    void advance_bySecretary_stage1to2_withAuditTrail() {
        StudentPair s = createStudent(1L);
        loginDean();
        Long profileId = partyService.createProfile(profileDto(s.studentId(), null));
        Long secretaryId = createAccount("secretary", 1, 1L);

        StpUtil.login(secretaryId);
        partyService.advance(profileId, advanceDto("班级推优通过"));

        // 新行：积极分子(2) 进行中
        PartyProcess current = partyProcessMapper.findCurrentByStudent(s.studentId());
        assertThat(current.getStage()).isEqualTo(PartyStage.ACTIVE_MEMBER.getCode());
        assertThat(current.getStageStatus()).isZero();

        // 时间线：申请人(1)已完成 + 积极分子(2)进行中；完成行回填 审计三件套
        List<PartyProcess> timeline = partyProcessMapper.findByStudent(s.studentId());
        assertThat(timeline).hasSize(2);
        PartyProcess done = timeline.get(0);
        assertThat(done.getStage()).isEqualTo(PartyStage.APPLICANT.getCode());
        assertThat(done.getStageStatus()).isEqualTo(1);
        assertThat(done.getCompleteDate()).isEqualTo(LocalDate.now());
        assertThat(done.getApproverId()).isEqualTo(secretaryId);
        assertThat(done.getOpinion()).isEqualTo("班级推优通过");
    }

    @Test
    @DisplayName("推进-辅导员403（能建档但推不了）；dean兜底可推")
    void advance_byCounselor403_deanFallback() {
        StudentPair s = createStudent(1L);
        Long counselorId = createAccount("counselor", 1, null);
        setCounselorOfClass1(counselorId);

        // 辅导员建档（本班学生，角色+范围都对）
        StpUtil.login(counselorId);
        Long profileId = partyService.createProfile(profileDto(s.studentId(), null));

        // 辅导员推进 → 403（身份闸只认 书记/dean）
        BusinessException ex = assertThrows(BusinessException.class,
                () -> partyService.advance(profileId, advanceDto("辅导员想推")));
        assertThat(ex.getMessage()).contains("书记/院长");

        // dean 兜底推进成功（功能闸恒放行，学生在本院）
        loginDean();
        partyService.advance(profileId, advanceDto("院长直接推进"));
        assertThat(partyProcessMapper.findCurrentByStudent(s.studentId()).getStage())
                .isEqualTo(PartyStage.ACTIVE_MEMBER.getCode());
    }

    @Test
    @DisplayName("推进-连推五阶段到正式党员：档案联动转正、时间线5行全完成、再推400")
    void advance_toFullMember_linkType_andExhausted() {
        StudentPair s = createStudent(1L);
        loginDean();
        Long profileId = partyService.createProfile(profileDto(s.studentId(), null));
        Long secretaryId = createAccount("secretary", 1, 1L);

        // 前 4 次由书记推进：1申请人→2积极分子→3发展对象→4预备党员→5正式党员
        StpUtil.login(secretaryId);
        for (int i = 1; i <= 4; i++) {
            partyService.advance(profileId, advanceDto("第" + i + "次推进"));
        }
        // 第 5 次由 dean 推进（顺带验证兜底）：完成第 5 阶段 → 联动档案转正
        loginDean();
        partyService.advance(profileId, advanceDto("转正"));

        // 档案身份：团员(3) → 党员(1)（第 5 阶段完成联动）
        assertThat(partyProfileMapper.findByIdAny(profileId).getProfileType())
                .isEqualTo(PartyProfileType.MEMBER.getCode());
        // 没有进行中的行了——流程走完
        assertThat(partyProcessMapper.findCurrentByStudent(s.studentId())).isNull();

        // 时间线：5 行全部已完成（一阶段一行留痕铁律）
        List<PartyProcess> timeline = partyProcessMapper.findByStudent(s.studentId());
        assertThat(timeline).hasSize(5);
        assertThat(timeline).allMatch(p -> p.getStageStatus() == 1);
        assertThat(timeline.get(4).getStage()).isEqualTo(PartyStage.FULL_MEMBER.getCode());
        // 审计链：前 4 阶段由书记推进、第 5 阶段由 dean 推进（操作人各归各位）
        Long deanId = sysUserService.findByUsername("dean").getId();
        for (int i = 0; i <= 3; i++) {
            assertThat(timeline.get(i).getApproverId()).isEqualTo(secretaryId);
        }
        assertThat(timeline.get(4).getApproverId()).isEqualTo(deanId);

        // 再推进 → 400"没有进行中的阶段"
        BusinessException exhausted = assertThrows(BusinessException.class,
                () -> partyService.advance(profileId, advanceDto("多余的推进")));
        assertThat(exhausted.getMessage()).contains("没有进行中");

        // 页面上：转正档案的"当前阶段"为空（无进行中行），身份文案=党员
        PartyProfileQuery q = new PartyProfileQuery();
        q.setPageNum(1);
        q.setPageSize(100);
        PageResult<PartyProfileVO> page = partyService.profilePage(q);
        PartyProfileVO mine = page.getRecords().stream()
                .filter(vo -> vo.getId().equals(profileId)).findFirst().orElseThrow();
        assertThat(mine.getProfileTypeText()).isEqualTo("党员");
        assertThat(mine.getCurrentStage()).isNull();
    }

    @Test
    @DisplayName("推进-本院书记推外院学生403（数据范围复核）")
    void advance_outOfScope_shouldThrow403() {
        // 外院（外国语学院 2）书记建外院学生的档案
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
        Long profileOutId = partyService.createProfile(profileDto(sidOut, null));

        // 本院（计算机学院 1）书记推外院学生的流程 → 403
        Long secretary1Id = createAccount("secretary", 1, 1L);
        StpUtil.login(secretary1Id);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> partyService.advance(profileOutId, advanceDto("越权推进")));
        assertThat(ex.getMessage()).contains("无权操作该学生");
        // 流程未被推动：外院学生仍停在申请人阶段
        assertThat(partyProcessMapper.findCurrentByStudent(sidOut).getStage())
                .isEqualTo(PartyStage.APPLICANT.getCode());
    }

    // ===== 三、档案分页数据范围（第 22 课新语义） =====

    @Test
    @DisplayName("分页-学生只看自己；院长只看本院")
    void profilePage_scope() {
        // 本院学生 A（班级 1）建档
        StudentPair a = createStudent(1L);
        loginDean();
        partyService.createProfile(profileDto(a.studentId(), null));

        // 外院学生 B（班级 4）：由外院书记建档（第 22 课起写范围=本院）
        Long secretary2Id = createAccount("secretary", 1, 2L);
        StpUtil.login(secretary2Id);
        String noB = uniqueNo();
        StuStudentCreate scB = new StuStudentCreate();
        scB.setStudentNo(noB);
        scB.setName("外院建档学生");
        scB.setGender(2);
        scB.setClassId(4L);
        scB.setEnrollYear("2025");
        stuStudentService.create(scB);

        // 学生 A 视角：只有自己的档案（范围断言，踩坑 #24）
        StpUtil.login(a.userId());
        PartyProfileQuery q1 = new PartyProfileQuery();
        q1.setPageNum(1);
        q1.setPageSize(100);
        PageResult<PartyProfileVO> pageA = partyService.profilePage(q1);
        assertThat(pageA.getRecords()).isNotEmpty();
        assertThat(pageA.getRecords()).allMatch(vo -> vo.getStudentId().equals(a.studentId()));

        // 院长（计算机学院 1）视角：本院可见、外院不可见
        loginDean();
        PartyProfileQuery q2 = new PartyProfileQuery();
        q2.setPageNum(1);
        q2.setPageSize(100);
        PageResult<PartyProfileVO> pageDean = partyService.profilePage(q2);
        assertThat(pageDean.getRecords())
                .anyMatch(vo -> vo.getStudentId().equals(a.studentId()))
                .noneMatch(vo -> "外院建档学生".equals(vo.getStudentName()));
    }

    @Test
    @DisplayName("分页-没带班的辅导员看空页（空范围≠全范围，踩坑 #22）")
    void profilePage_counselorWithoutClasses_emptyPage() {
        // 先保证库里有档案（dean 建），否则"空"没有说服力
        StudentPair s = createStudent(1L);
        loginDean();
        partyService.createProfile(profileDto(s.studentId(), null));

        // 没带任何班的辅导员：classIds=空 → 早退空页（绝不放行全部）
        Long counselorNoClass = createAccount("counselor", 1, null);
        StpUtil.login(counselorNoClass);
        PartyProfileQuery q = new PartyProfileQuery();
        q.setPageNum(1);
        q.setPageSize(100);
        PageResult<PartyProfileVO> page = partyService.profilePage(q);
        assertThat(page.getTotal()).isZero();
        assertThat(page.getRecords()).isEmpty();
    }

    @Test
    @DisplayName("建档-教师档案：personType=1、无学生档案、姓名取账号姓名（第29课整改18）")
    void createProfile_teacher_shouldSavePersonType() {
        Long teacherId = createAccount("counselor", 1, 1L);
        loginDean();

        PartyProfileCreate d = new PartyProfileCreate();
        d.setPersonType(1);
        d.setUserId(teacherId);
        d.setProfileType(1);
        d.setBranchName("计算机学院教工党支部");
        Long id = partyService.createProfile(d);

        PartyProfile p = partyProfileMapper.findByIdAny(id);
        assertThat(p.getPersonType()).isEqualTo(1);
        assertThat(p.getStudentId()).isNull();          // 教师没有学生档案
        assertThat(p.getUserId()).isEqualTo(teacherId);

        // 列表按人员类型过滤，并带出姓名（COALESCE 学生名/账号名）
        PartyProfileQuery q = new PartyProfileQuery();
        q.setPersonType(1);
        q.setPageNum(1);
        q.setPageSize(10);
        q.setOffset(0L);
        assertThat(partyProfileMapper.findByQuery(q))
                .anyMatch(vo -> id.equals(vo.getId()) && vo.getPersonName() != null);
    }

    @Test
    @DisplayName("编辑与删除-支部可改、软删后 deleted=1（第29课整改17）")
    void updateAndDeleteProfile_shouldWork() {
        StudentPair s = createStudent(1L);
        loginDean();
        Long id = partyService.createProfile(profileDto(s.studentId(), null));

        PartyProfileCreate upd = profileDto(s.studentId(), 1);
        upd.setBranchName("计算机学院学生第二党支部");
        partyService.updateProfile(id, upd);
        assertThat(partyProfileMapper.findByIdAny(id).getBranchName())
                .isEqualTo("计算机学院学生第二党支部");

        partyService.deleteProfile(id);
        assertThat(partyProfileMapper.findByIdAny(id).getDeleted()).isEqualTo(1);
    }
}
