package com.kk.stumanager.modules.org.service;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.context.mock.SaRequestForMock;
import cn.dev33.satoken.context.mock.SaStorageForMock;
import cn.dev33.satoken.context.model.SaResponse;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.org.dto.OrgApplyCreate;
import com.kk.stumanager.modules.org.dto.OrgApplyQuery;
import com.kk.stumanager.modules.org.dto.OrgApplyReject;
import com.kk.stumanager.modules.org.dto.OrgMemberCreate;
import com.kk.stumanager.modules.org.dto.OrgUnitCreate;
import com.kk.stumanager.modules.org.entity.OrgUnitStatus;
import com.kk.stumanager.modules.org.mapper.OrgMemberMapper;
import com.kk.stumanager.modules.org.mapper.OrgUnitMapper;
import com.kk.stumanager.modules.org.vo.OrgUnitTreeVO;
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

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 组织成立/解散申请服务测试（第 35 课）。
 *
 * 链路：学生提交 → 院团委（secretary）审批（dean 同权、counselor 无权）。
 * 通过副作用：成立→建组织+申请人自动成为正职+补绑 club_leader 角色；解散→组织解散+成员退出。
 */
@SpringBootTest
@Transactional
@DisplayName("组织申请服务测试（成立/解散审批）")
class OrgApplyServiceTest {

    @Autowired private OrgService orgService;
    @Autowired private SysUserService sysUserService;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private OrgUnitMapper orgUnitMapper;
    @Autowired private OrgMemberMapper orgMemberMapper;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContext() {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
    }

    @AfterEach
    void clearContext() {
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

    private void login(String username) {
        StpUtil.login(sysUserService.findByUsername(username).getId());
    }

    private String uniqueName() {
        return "测试组织" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    private String uniqueNo() {
        return "UT" + System.currentTimeMillis() + SEQ.incrementAndGet();
    }

    private Long createStudentAndLogin() {
        login("dean");
        StuStudentCreate sc = new StuStudentCreate();
        sc.setStudentNo(uniqueNo());
        sc.setName("测试学生" + SEQ.incrementAndGet());
        sc.setGender(1);
        sc.setClassId(1L);
        sc.setEnrollYear("2025");
        Long studentId = stuStudentService.create(sc);
        StpUtil.login(sysUserService.findByUsername(sc.getStudentNo()).getId());
        return studentId;
    }

    private Long studentIdOf(String username) {
        return stuStudentService.findByUserId(sysUserService.findByUsername(username).getId()).getId();
    }

    private OrgUnitCreate unitDto(String name, int unitType) {
        OrgUnitCreate dto = new OrgUnitCreate();
        dto.setUnitName(name);
        dto.setUnitType(unitType);
        return dto;
    }

    private OrgMemberCreate memberDto(Long studentId, Integer role) {
        OrgMemberCreate dto = new OrgMemberCreate();
        dto.setStudentId(studentId);
        dto.setMemberRole(role);
        return dto;
    }

    private OrgApplyCreate createDto(String name) {
        OrgApplyCreate dto = new OrgApplyCreate();
        dto.setApplyType(1);
        dto.setUnitType(1);
        dto.setUnitName(name);
        dto.setReason("成立申请测试");
        return dto;
    }

    private OrgApplyCreate dissolveDto(Long unitId) {
        OrgApplyCreate dto = new OrgApplyCreate();
        dto.setApplyType(2);
        dto.setTargetUnitId(unitId);
        dto.setReason("解散申请测试");
        return dto;
    }

    private OrgApplyReject rejectDto(String opinion) {
        OrgApplyReject dto = new OrgApplyReject();
        dto.setOpinion(opinion);
        return dto;
    }

    /** 取组织 ID（内部切 admin 看全量树，取完恢复原登录态，避免污染用例的"当前身份"） */
    private Long unitIdByCode(String unitCode) {
        Long previous = currentLoginIdOrNull();
        login("admin");
        Long found = findInTree(orgService.unitTree(), unitCode);
        if (previous != null) {
            StpUtil.login(previous);
        }
        assertThat(found).as("种子组织应存在: " + unitCode).isNotNull();
        return found;
    }

    private Long currentLoginIdOrNull() {
        try {
            return StpUtil.getLoginIdAsLong();
        } catch (Exception e) {
            return null;
        }
    }

    private Long findInTree(List<OrgUnitTreeVO> nodes, String unitCode) {
        for (OrgUnitTreeVO n : nodes) {
            if (unitCode.equals(n.getUnitCode())) {
                return n.getId();
            }
            Long hit = findInTree(n.getChildren(), unitCode);
            if (hit != null) {
                return hit;
            }
        }
        return null;
    }

    private Long findIdByName(List<OrgUnitTreeVO> nodes, String unitName) {
        for (OrgUnitTreeVO n : nodes) {
            if (unitName.equals(n.getUnitName())) {
                return n.getId();
            }
            Long hit = findIdByName(n.getChildren(), unitName);
            if (hit != null) {
                return hit;
            }
        }
        return null;
    }

    private void assertBiz(org.junit.jupiter.api.function.Executable action, ErrorCode code) {
        BusinessException ex = assertThrows(BusinessException.class, action);
        assertThat(ex.getErrorCode()).isEqualTo(code);
    }

    // ===== 提交 =====

    @Test
    @DisplayName("提交成立申请-学生成功（归属学院由档案推导=1，状态待审批）")
    void submitCreate_ok() {
        createStudentAndLogin();
        Long id = orgService.submitApply(createDto(uniqueName()));
        var page = orgService.myApplyPage(new OrgApplyQuery());
        assertThat(page.getRecords()).isNotEmpty();
        var vo = page.getRecords().get(0);
        assertThat(vo.getStatus()).isZero();
        assertThat(vo.getCollegeId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("提交成立申请-同学院同名 400")
    void submit_sameName_400() {
        createStudentAndLogin();
        assertBiz(() -> orgService.submitApply(createDto("计算机协会")), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("提交申请-无学生档案 400（管理岗不能提交）")
    void submit_noProfile_400() {
        login("secretary");
        assertBiz(() -> orgService.submitApply(createDto(uniqueName())), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("提交解散申请-副职发起 403（仅正职可发起解散）")
    void submitDissolve_byDeputy_403() {
        login("stux4");
        assertBiz(() -> orgService.submitApply(dissolveDto(unitIdByCode("SU_CS_ORG"))), ErrorCode.FORBIDDEN);
    }

    // ===== 审批（成立）=====

    @Test
    @DisplayName("审批-书记通过：建组织 + 申请人自动成为正职 + 补绑 club_leader 角色")
    void approve_bySecretary_createsUnitAndLeader() {
        createStudentAndLogin();
        Long userId = StpUtil.getLoginIdAsLong();
        String name = uniqueName();
        Long id = orgService.submitApply(createDto(name));
        login("secretary");
        orgService.approveApply(id);
        Long newUnitId = findIdByName(orgService.unitTree(), name);
        assertThat(newUnitId).as("通过后组织应出现在树里").isNotNull();
        Long studentId = stuStudentService.findByUserId(userId).getId();
        assertThat(orgMemberMapper.findActiveByUnitAndStudent(newUnitId, studentId).getMemberRole()).isEqualTo(1);
        assertThat(sysUserService.findRoleCodes(userId)).contains("club_leader");
    }

    @Test
    @DisplayName("审批-院长同权通过（院级最高权限口径）")
    void approve_byDean_ok() {
        createStudentAndLogin();
        String name = uniqueName();
        Long id = orgService.submitApply(createDto(name));
        login("dean");
        orgService.approveApply(id);
        login("admin");
        assertThat(findIdByName(orgService.unitTree(), name)).isNotNull();
    }

    @Test
    @DisplayName("审批-辅导员 403（无审批权）")
    void approve_byCounselor_403() {
        createStudentAndLogin();
        Long id = orgService.submitApply(createDto(uniqueName()));
        login("counselor");
        assertBiz(() -> orgService.approveApply(id), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("审批-重复审批 400（已通过后不能再审）")
    void approve_twice_400() {
        createStudentAndLogin();
        Long id = orgService.submitApply(createDto(uniqueName()));
        login("secretary");
        orgService.approveApply(id);
        assertBiz(() -> orgService.approveApply(id), ErrorCode.BAD_REQUEST);
    }

    // ===== 驳回 =====

    @Test
    @DisplayName("驳回-空意见 400（服务层兜底）")
    void reject_blankOpinion_400() {
        createStudentAndLogin();
        Long id = orgService.submitApply(createDto(uniqueName()));
        login("secretary");
        assertBiz(() -> orgService.rejectApply(id, rejectDto("  ")), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("驳回-成功：状态已驳回 + 意见落库")
    void reject_ok() {
        createStudentAndLogin();
        Long userId = StpUtil.getLoginIdAsLong();
        Long id = orgService.submitApply(createDto(uniqueName()));
        login("secretary");
        orgService.rejectApply(id, rejectDto("材料不全，请补充成员名单"));
        StpUtil.login(userId);                      // 切回申请人查"我的申请"
        var page = orgService.myApplyPage(new OrgApplyQuery());
        var vo = page.getRecords().get(0);
        assertThat(vo.getStatus()).isEqualTo(2);
        assertThat(vo.getReviewOpinion()).contains("材料不全");
    }

    // ===== 解散 =====

    @Test
    @DisplayName("解散全链路-正职发起→书记通过→组织解散+成员退出")
    void dissolve_flow() {
        login("secretary");
        Long orgId = orgService.createUnit(unitDto(uniqueName(), 1));
        Long studentId = createStudentAndLogin();
        login("secretary");
        orgService.addMember(orgId, memberDto(studentId, 1));
        login("stux4");
        assertBiz(() -> orgService.submitApply(dissolveDto(orgId)), ErrorCode.FORBIDDEN);
        StpUtil.login(sysUserService.findByUsername(studentNoOf(studentId)).getId());
        Long id = orgService.submitApply(dissolveDto(orgId));
        login("secretary");
        orgService.approveApply(id);
        assertThat(orgUnitMapper.findByIdAny(orgId).getStatus()).isEqualTo(OrgUnitStatus.DISSOLVED.getCode());
        assertThat(orgMemberMapper.findActiveByUnitAndStudent(orgId, studentId)).isNull();
    }

    private String studentNoOf(Long studentId) {
        return stuStudentService.findByIdAny(studentId).getUserId() == null
                ? null
                : sysUserService.findById(stuStudentService.findByIdAny(studentId).getUserId()).getUsername();
    }
}
