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
import com.kk.stumanager.modules.party.dto.PartyApplyCreate;
import com.kk.stumanager.modules.party.dto.PartyMaterialAuditCreate;
import com.kk.stumanager.modules.party.dto.PartyMaterialCreate;
import com.kk.stumanager.modules.party.dto.PartyMaterialUpdate;
import com.kk.stumanager.modules.party.dto.PartyProfileCreate;
import com.kk.stumanager.modules.party.entity.MaterialAuditStatus;
import com.kk.stumanager.modules.party.entity.PartyDevMaterial;
import com.kk.stumanager.modules.party.entity.PartyProcess;
import com.kk.stumanager.modules.party.entity.PartyProfileType;
import com.kk.stumanager.modules.party.entity.PartyStage;
import com.kk.stumanager.modules.party.entity.PartyStageStatus;
import com.kk.stumanager.modules.party.mapper.PartyDevMaterialMapper;
import com.kk.stumanager.modules.party.mapper.PartyProcessMapper;
import com.kk.stumanager.modules.party.mapper.PartyProfileMapper;
import com.kk.stumanager.modules.party.vo.PartyDevelopDetailVO;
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

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 入党发展流程端到端测试（第 49 课）：递交申请 → 传材料 → 提交审核 → 逐条审 → 推进 → 毕业。
 *
 * 覆盖清单（与 lesson49 验收对齐）：
 * ① 群众 apply：三步一体（档案+阶段1行+101 材料），重复递交 400，非学生 403；
 * ② submit 缺项 400 带清单（"材料未齐全：谈话、入党申请人公示"）→ 传齐 CAS 0→1 → 重复提交 400；
 * ③ advance 缺审 400（"以下材料未审核通过：…"）→ 全审过推进成功、阶段2行创建、时间线 CAS 痕迹完整；
 * ④ 打回联动：材料 2 打回 → 阶段 1→0 学生恢复可传；打回缺意见 400；
 * ⑤ 上传保护：白名单拒 javascript:/外链、同图重复 400、每步第 10 张 400、title 缺省=步骤名快照；
 * ⑥ 权限闸：学生动他人档案 404（防探测）、学生动非当前阶段 400、学生动已过审材料 400、教师跨院 404；
 * ⑦ 团员口径：群众 submit 阶段2 不要求 110，补建团员档案后要求；notApplicable 标记正确；
 * ⑧ 阶段5 推完毕业：不再开 6 行，finished=正式党员；再推 400；
 * ⑨ 编辑换图重置审核态；教师可跨阶段代传（历史纠正）。
 */
@SpringBootTest
@Transactional
@DisplayName("入党发展流程端到端测试（第49课）")
class PartyDevelopFlowTest {

    @Autowired private PartyService partyService;
    @Autowired private PartyProfileMapper partyProfileMapper;
    @Autowired private PartyProcessMapper partyProcessMapper;
    @Autowired private PartyDevMaterialMapper partyDevMaterialMapper;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private SysUserService sysUserService;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContextAndLoginAsDean() {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
        loginDean();
    }

    private void loginDean() {
        StpUtil.login(sysUserService.findByUsername("dean").getId());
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

    // ===== 工具 =====

    private String uniqueNo() {
        return "UT" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    /** 白名单内的"合法上传返回地址"（模拟 /file/upload 的 local 模式返回） */
    private String matUrl(String tag) {
        return "/api-dev/file/view/2026/09/" + uniqueNo() + tag + ".jpg";
    }

    private record StudentPair(Long userId, Long studentId) {
    }

    private StudentPair createStudent() {
        loginDean();
        String no = uniqueNo();
        StuStudentCreate sc = new StuStudentCreate();
        sc.setStudentNo(no);
        sc.setName("发展学生");
        sc.setGender(1);
        sc.setClassId(1L);            // 种子班级 1 = 计算机学院（dean 本院）
        sc.setEnrollYear("2025");
        Long studentId = stuStudentService.create(sc);
        Long userId = sysUserService.findByUsername(no).getId();
        return new StudentPair(userId, studentId);
    }

    private PartyApplyCreate applyDto(String url) {
        PartyApplyCreate d = new PartyApplyCreate();
        d.setImageUrl(url);
        return d;
    }

    private PartyMaterialCreate addDto(Long profileId, int stepId, String url) {
        PartyMaterialCreate d = new PartyMaterialCreate();
        d.setProfileId(profileId);
        d.setStepId(stepId);
        d.setImageUrl(url);
        return d;
    }

    private PartyMaterialUpdate editDto(String url, String title) {
        PartyMaterialUpdate d = new PartyMaterialUpdate();
        d.setImageUrl(url);
        d.setTitle(title);
        return d;
    }

    private PartyMaterialAuditCreate auditDto(Boolean pass, String opinion) {
        PartyMaterialAuditCreate d = new PartyMaterialAuditCreate();
        d.setPass(pass);
        d.setOpinion(opinion);
        return d;
    }

    /** 学生 apply 后把阶段1其余必答步骤传齐（102 谈话、103 公示） */
    private void uploadStageOneRemainder(Long profileId, Long studentUserId) {
        StpUtil.login(studentUserId);
        partyService.addMaterial(addDto(profileId, 102, matUrl("t102")));
        partyService.addMaterial(addDto(profileId, 103, matUrl("t103")));
    }

    /** dean 把某档案当前阶段的全部待审材料审为"通过" */
    private void passAllPendingMaterials(Long profileId) {
        loginDean();
        PartyDevelopDetailVO detail = partyService.developDetail(profileId);
        detail.getStages().stream()
                .filter(s -> Integer.valueOf(PartyStageStatus.SUBMITTED.getCode()).equals(s.getStatus()))
                .flatMap(s -> s.getSteps().stream())
                .flatMap(st -> st.getMaterials().stream())
                .filter(m -> !Integer.valueOf(MaterialAuditStatus.PASSED.getCode()).equals(m.getAuditStatus()))
                .forEach(m -> partyService.auditMaterial(m.getId(), auditDto(true, null)));
    }

    /** 教师建档（入党流程），可指定起始阶段——用于把流程"快进"到任意阶段做聚焦测试 */
    private Long createPartyProfileAt(StudentPair s, int startStage) {
        loginDean();
        PartyProfileCreate d = new PartyProfileCreate();
        d.setStudentId(s.studentId());
        d.setProfileType(PartyProfileType.MEMBER.getCode());
        d.setCurrentStage(startStage);
        return partyService.createProfile(d);
    }

    // ===== ① 递交入党申请书 =====

    @Test
    @DisplayName("apply-群众三步一体：档案+阶段1行+101材料；团员档案不挡申请；重复递交400")
    void apply_threeInOne_andDuplicateRejected() {
        StudentPair s = createStudent();
        // 群众先有团员档案——第 49 课双档案并存：判重只按 (studentId, type=1) 口径，团员不挡入党申请
        loginDean();
        PartyProfileCreate leagueDto = new PartyProfileCreate();
        leagueDto.setStudentId(s.studentId());
        leagueDto.setProfileType(PartyProfileType.LEAGUE.getCode());
        partyService.createProfile(leagueDto);

        StpUtil.login(s.userId());
        Long profileId = partyService.apply(applyDto(matUrl("apply")));

        assertThat(partyProfileMapper.findByIdAny(profileId).getProfileType())
                .isEqualTo(PartyProfileType.MEMBER.getCode());
        PartyProcess current = partyProcessMapper.findCurrentByStudent(s.studentId());
        assertThat(current.getStage()).isEqualTo(PartyStage.APPLICANT.getCode());
        List<PartyDevMaterial> mats = partyDevMaterialMapper
                .findActiveByProfileIds(List.of(profileId));
        assertThat(mats).hasSize(1);
        assertThat(mats.get(0).getStepId()).isEqualTo(101);
        assertThat(mats.get(0).getStepName()).isEqualTo("入党申请书");
        assertThat(mats.get(0).getTitle()).isEqualTo("入党申请书");   // title 缺省=步骤名快照
        assertThat(mats.get(0).getAuditStatus()).isZero();
        assertThat(mats.get(0).getUploaderId()).isEqualTo(s.userId());

        // 已有入党流程档案再递交 → 400（判重按 type=1 口径）
        BusinessException dup = assertThrows(BusinessException.class,
                () -> partyService.apply(applyDto(matUrl("apply2"))));
        assertThat(dup.getMessage()).isEqualTo("已提交过入党申请");
    }

    @Test
    @DisplayName("apply-非学生403；白名单拒 javascript:/外链")
    void apply_actorAndUrlGates() {
        StudentPair s = createStudent();
        loginDean();
        BusinessException notStu = assertThrows(BusinessException.class,
                () -> partyService.apply(applyDto(matUrl("dean"))));
        assertThat(notStu.getErrorCode().getCode()).isEqualTo(403);

        StpUtil.login(s.userId());
        BusinessException xss = assertThrows(BusinessException.class,
                () -> partyService.apply(applyDto("javascript:alert(document.cookie)")));
        assertThat(xss.getErrorCode().getCode()).isEqualTo(400);
        assertThat(xss.getMessage()).contains("图片地址非法");
        BusinessException ext = assertThrows(BusinessException.class,
                () -> partyService.apply(applyDto("https://evil.example.com/x.jpg")));
        assertThat(ext.getMessage()).contains("图片地址非法");
    }

    // ===== ② + ③ 提交/推进主链路 =====

    @Test
    @DisplayName("主链路：submit缺项400带清单→传齐0→1→advance缺审400→全审过推进开阶段2行")
    void submitAndAdvance_happyPath_withGateMessages() {
        StudentPair s = createStudent();
        StpUtil.login(s.userId());
        Long profileId = partyService.apply(applyDto(matUrl("apply")));

        // 只传了 101：缺谈话/公示 → 400 带缺项清单（前端按它做提示）
        BusinessException miss = assertThrows(BusinessException.class,
                () -> partyService.submitStage(profileId));
        assertThat(miss.getMessage()).isEqualTo("材料未齐全：谈话、入党申请人公示");

        uploadStageOneRemainder(profileId, s.userId());
        StpUtil.login(s.userId());
        partyService.submitStage(profileId);
        PartyProcess submitted = partyProcessMapper.findCurrentByStudent(s.studentId());
        assertThat(submitted.getStageStatus()).isEqualTo(PartyStageStatus.SUBMITTED.getCode());

        // 重复提交 → 400
        BusinessException again = assertThrows(BusinessException.class,
                () -> partyService.submitStage(profileId));
        assertThat(again.getMessage()).contains("已提交");

        // 学生提交后不能继续追加材料（阶段已交接给教师）
        BusinessException locked = assertThrows(BusinessException.class,
                () -> partyService.addMaterial(addDto(profileId, 103, matUrl("late"))));
        assertThat(locked.getMessage()).contains("已提交待审");

        // 教师直接推进 → 缺审 400，消息带未过审清单
        loginDean();
        BusinessException notAudited = assertThrows(BusinessException.class,
                () -> partyService.advance(profileId));
        assertThat(notAudited.getMessage()).isEqualTo("以下材料未审核通过：入党申请书、谈话、入党申请人公示");

        passAllPendingMaterials(profileId);
        partyService.advance(profileId);

        // 阶段1行 CAS 完成态 + 阶段2行开启
        List<PartyProcess> rows = partyProcessMapper.findByStudent(s.studentId());
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).getStageStatus()).isEqualTo(PartyStageStatus.ADVANCED.getCode());
        assertThat(rows.get(0).getCompleteDate()).isEqualTo(LocalDate.now());
        assertThat(rows.get(0).getApproverId()).isNotNull();
        assertThat(rows.get(0).getOpinion()).isNull();   // 推进接口无请求体后，阶段意见列保持 NULL
        PartyProcess current = partyProcessMapper.findCurrentByStudent(s.studentId());
        assertThat(current.getStage()).isEqualTo(PartyStage.ACTIVE_DEVELOP.getCode());
        assertThat(current.getStageStatus()).isZero();

        // 推进后档案详情：积极分子 + 停留阶段=2
        PartyDevelopDetailVO detail = partyService.developDetail(profileId);
        assertThat(detail.getDerivedIdentityText()).isEqualTo("入党积极分子");
        assertThat(detail.getCurrentStage()).isEqualTo(PartyStage.ACTIVE_DEVELOP.getCode());
        assertThat(detail.getStages().get(0).getStatus()).isEqualTo(PartyStageStatus.ADVANCED.getCode());
        assertThat(detail.getStages().get(1).getStatus()).isZero();
    }

    @Test
    @DisplayName("打回联动：阶段1→0学生恢复可传；打回缺意见400")
    void auditReject_rollsBackStageStatus() {
        StudentPair s = createStudent();
        StpUtil.login(s.userId());
        Long profileId = partyService.apply(applyDto(matUrl("apply")));
        uploadStageOneRemainder(profileId, s.userId());
        StpUtil.login(s.userId());
        partyService.submitStage(profileId);

        loginDean();
        PartyDevelopDetailVO submitted = partyService.developDetail(profileId);
        Long talkMaterialId = submitted.getStages().get(0).getSteps().get(1).getMaterials().get(0).getId();

        // 打回必填意见 → 400
        BusinessException noOpinion = assertThrows(BusinessException.class,
                () -> partyService.auditMaterial(talkMaterialId, auditDto(false, null)));
        assertThat(noOpinion.getMessage()).contains("审核意见");

        partyService.auditMaterial(talkMaterialId, auditDto(false, "谈话记录缺组织盖章"));
        // 联动回退：阶段行 1 → 0，学生恢复可改
        assertThat(partyProcessMapper.findCurrentByStudent(s.studentId()).getStageStatus())
                .isEqualTo(PartyStageStatus.IN_PROGRESS.getCode());
        // 被打回材料可见原因
        PartyDevelopDetailVO after = partyService.developDetail(profileId);
        var rejected = after.getStages().get(0).getSteps().get(1).getMaterials().get(0);
        assertThat(rejected.getAuditStatus()).isEqualTo(MaterialAuditStatus.REJECTED.getCode());
        assertThat(rejected.getAuditStatusText()).isEqualTo("已打回");
        assertThat(rejected.getAuditOpinion()).isEqualTo("谈话记录缺组织盖章");
        // 学生重新可传
        StpUtil.login(s.userId());
        partyService.addMaterial(addDto(profileId, 102, matUrl("t102b")));
    }

    // ===== ⑤ 上传保护 =====

    @Test
    @DisplayName("上传保护：同步骤重复图400；第10张400")
    void addMaterial_dupAndCap() {
        StudentPair s = createStudent();
        StpUtil.login(s.userId());
        Long profileId = partyService.apply(applyDto(matUrl("apply")));

        String used = matUrl("dup");
        partyService.addMaterial(addDto(profileId, 103, used));
        BusinessException dup = assertThrows(BusinessException.class,
                () -> partyService.addMaterial(addDto(profileId, 103, used)));
        assertThat(dup.getMessage()).isEqualTo("该图片已上传，请勿重复");

        // 103 已有 1 张：补到 9 张后第 10 张被拒
        for (int i = 0; i < 8; i++) {
            partyService.addMaterial(addDto(profileId, 103, matUrl("x" + i)));
        }
        BusinessException cap = assertThrows(BusinessException.class,
                () -> partyService.addMaterial(addDto(profileId, 103, matUrl("last"))));
        assertThat(cap.getMessage()).contains("9");
    }

    @Test
    @DisplayName("编辑换图→审核态重置待审；教师跨阶段代传历史纠正")
    void edit_resetsAudit_andTeacherCrossStage() {
        StudentPair s = createStudent();
        StpUtil.login(s.userId());
        Long profileId = partyService.apply(applyDto(matUrl("apply")));

        // dean 先审过申请书，再代传"未来阶段"（阶段3）材料做历史纠正
        loginDean();
        PartyDevelopDetailVO detail = partyService.developDetail(profileId);
        Long applyMatId = detail.getStages().get(0).getSteps().get(0).getMaterials().get(0).getId();
        partyService.auditMaterial(applyMatId, auditDto(true, null));
        partyService.addMaterial(addDto(profileId, 126, matUrl("history-fix")));   // 函调政审（阶段3）

        partyService.updateMaterial(applyMatId, editDto(matUrl("newimg"), null));
        PartyDevelopDetailVO after = partyService.developDetail(profileId);
        var reUploaded = after.getStages().get(0).getSteps().get(0).getMaterials().get(0);
        assertThat(reUploaded.getAuditStatus()).isEqualTo(MaterialAuditStatus.PENDING.getCode());
        assertThat(reUploaded.getAuditOpinion()).isNull();
        // 未到阶段的材料照常出现在矩阵（历史纠正可见）
        assertThat(after.getStages().get(2).getSteps())
                .anyMatch(st -> st.getStepId().equals(126) && !st.getMaterials().isEmpty());
    }

    // ===== ⑥ 学生越权口径 =====

    @Test
    @DisplayName("学生动他人档案404；动已过审材料400；动非当前阶段400")
    void studentPrivilegeGates() {
        StudentPair a = createStudent();
        StudentPair b = createStudent();
        loginDean();
        Long bProfile = partyService.createProfile(profilePartyDto(b.studentId()));

        StpUtil.login(a.userId());
        // A 往 B 的档案传材料：档案对 A "不存在"（防探测同文案 404）
        BusinessException other = assertThrows(BusinessException.class,
                () -> partyService.addMaterial(addDto(bProfile, 101, matUrl("intrude"))));
        assertThat(other.getErrorCode().getCode()).isEqualTo(404);

        // A 自己的流程：先建档+提交+被审过，再改已过审材料 → 400
        Long aProfile = partyService.apply(applyDto(matUrl("aapply")));
        uploadStageOneRemainder(aProfile, a.userId());
        StpUtil.login(a.userId());
        partyService.submitStage(aProfile);
        loginDean();
        passAllPendingMaterials(aProfile);
        Long passedMat = partyService.developDetail(aProfile).getStages().get(0)
                .getSteps().get(0).getMaterials().get(0).getId();
        StpUtil.login(a.userId());
        BusinessException locked = assertThrows(BusinessException.class,
                () -> partyService.updateMaterial(passedMat, editDto(null, "偷梁换柱")));
        assertThat(locked.getMessage()).contains("已通过审核");
        BusinessException lockedDel = assertThrows(BusinessException.class,
                () -> partyService.deleteMaterial(passedMat));
        assertThat(lockedDel.getMessage()).contains("已通过审核");

        // 非当前阶段步骤：阶段2步骤 110 对停在阶段1的 A → 400
        BusinessException wrongStage = assertThrows(BusinessException.class,
                () -> partyService.addMaterial(addDto(aProfile, 110, matUrl("stage2"))));
        assertThat(wrongStage.getMessage()).contains("当前阶段不包含该步骤");
    }

    // ===== ⑦ 团员口径 =====

    @Test
    @DisplayName("only_league：群众阶段2不要求110；补团员档案后要求；notApplicable同步翻转")
    void onlyLeague_stepRequiredOnlyForLeagueMembers() {
        StudentPair s = createStudent();
        Long profileId = createPartyProfileAt(s, 2);   // 教师补录：直接停在阶段2

        StpUtil.login(s.userId());
        BusinessException citizen = assertThrows(BusinessException.class,
                () -> partyService.submitStage(profileId));
        // 群众（无团员档案）：110 团组织推荐表不计必答，缺项清单从 111 双推会开头
        assertThat(citizen.getMessage()).startsWith("材料未齐全：双推会")
                .doesNotContain("团组织推荐表");
        PartyDevelopDetailVO citizenView = partyService.myDevelop();
        assertThat(citizenView.getStages().get(1).getSteps().get(0).getNotApplicable()).isTrue();
        assertThat(citizenView.getIsLeagueMember()).isFalse();

        // 补建团员档案 → 110 变成必答，notApplicable 翻回 false
        loginDean();
        PartyProfileCreate leagueDto = new PartyProfileCreate();
        leagueDto.setStudentId(s.studentId());
        leagueDto.setProfileType(PartyProfileType.LEAGUE.getCode());
        partyService.createProfile(leagueDto);

        StpUtil.login(s.userId());
        BusinessException league = assertThrows(BusinessException.class,
                () -> partyService.submitStage(profileId));
        assertThat(league.getMessage()).startsWith("材料未齐全：团组织推荐表、双推会");
        assertThat(partyService.myDevelop().getStages().get(1).getSteps().get(0).getNotApplicable()).isFalse();
        assertThat(partyService.myDevelop().getIsLeagueMember()).isTrue();
    }

    // ===== ⑧ 阶段5推完毕业 =====

    @Test
    @DisplayName("毕业：阶段5推完不再开行，finished=正式党员；再推400")
    void advance_pastStageFive_graduates() {
        StudentPair s = createStudent();
        Long profileId = createPartyProfileAt(s, 5);

        // 教师代传阶段5全部必答步骤（140~142 可选不传也不挡）并提交
        loginDean();
        for (int stepId : new int[]{143, 144, 145, 146, 147, 148}) {
            partyService.addMaterial(addDto(profileId, stepId, matUrl("s5-" + stepId)));
        }
        partyService.submitStage(profileId);
        passAllPendingMaterials(profileId);
        partyService.advance(profileId);

        assertThat(partyProcessMapper.findCurrentByStudent(s.studentId())).isNull();
        List<PartyProcess> rows = partyProcessMapper.findByStudent(s.studentId());
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getStage()).isEqualTo(PartyStage.PROBATION_EDUCATION.getCode());
        assertThat(rows.get(0).getStageStatus()).isEqualTo(PartyStageStatus.ADVANCED.getCode());

        PartyDevelopDetailVO detail = partyService.developDetail(profileId);
        assertThat(detail.isFinished()).isTrue();
        assertThat(detail.getDerivedIdentityText()).isEqualTo("正式党员");
        assertThat(detail.getCurrentStage()).isEqualTo(PartyStage.FULL_MEMBER.getCode());
        assertThat(detail.getCurrentStageText()).isEqualTo("正式党员");
        assertThat(detail.getCurrentStageStatus()).isNull();

        BusinessException again = assertThrows(BusinessException.class,
                () -> partyService.advance(profileId));
        assertThat(again.getMessage()).contains("没有进行中");
    }

    // ===== 杂项：字典与团员档案 =====

    @Test
    @DisplayName("stepList 返回39步全量；myLeague 团员档案/null 口径")
    void stepDict_andMyLeague() {
        assertThat(partyService.stepList()).hasSize(39)
                .filteredOn(v -> v.getId().equals(110)).allMatch(v -> v.getOnlyLeague() == 1);

        StudentPair s = createStudent();
        StpUtil.login(s.userId());
        assertThat(partyService.myLeague()).isNull();

        loginDean();
        PartyProfileCreate leagueDto = new PartyProfileCreate();
        leagueDto.setStudentId(s.studentId());
        leagueDto.setProfileType(PartyProfileType.LEAGUE.getCode());
        partyService.createProfile(leagueDto);

        StpUtil.login(s.userId());
        assertThat(partyService.myLeague().getDerivedIdentityText()).isEqualTo("团员");
    }

    private PartyProfileCreate profilePartyDto(Long studentId) {
        PartyProfileCreate d = new PartyProfileCreate();
        d.setStudentId(studentId);
        d.setProfileType(PartyProfileType.MEMBER.getCode());
        return d;
    }
}
