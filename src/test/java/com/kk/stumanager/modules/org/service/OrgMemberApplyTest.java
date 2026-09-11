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
import com.kk.stumanager.modules.org.dto.OrgMemberApplyCreate;
import com.kk.stumanager.modules.org.dto.OrgMemberApplyQuery;
import com.kk.stumanager.modules.org.dto.OrgApplyReject;
import com.kk.stumanager.modules.org.dto.OrgMemberCreate;
import com.kk.stumanager.modules.org.dto.OrgUnitCreate;
import com.kk.stumanager.modules.org.entity.OrgMemberApply;
import com.kk.stumanager.modules.org.mapper.OrgMemberApplyMapper;
import com.kk.stumanager.modules.org.mapper.OrgMemberMapper;
import com.kk.stumanager.modules.org.service.OrgService;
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
 * 入社/任职申请服务测试（第 35 课补充口径）。
 *
 * ① 普通学生报名入组织（可选部门）→ 组织管理身份（正职/副职/团委副书记）或院级审批；
 * ② 在册成员申请任职 → 组织正职/团委副书记或院级审批（副职不能批人事——"权限分正副"）；
 * ③ 任职通过 → 身份变更 + 正职/团委副书记补绑 club_leader 系统角色。
 */
@SpringBootTest
@Transactional
@DisplayName("入社/任职申请服务测试")
class OrgMemberApplyTest {

    @Autowired private OrgService orgService;
    @Autowired private SysUserService sysUserService;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private OrgMemberMapper orgMemberMapper;
    @Autowired private OrgMemberApplyMapper orgMemberApplyMapper;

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

    private Long userIdOf(Long studentId) {
        return stuStudentService.findByIdAny(studentId).getUserId();
    }

    private OrgMemberCreate memberDto(Long studentId, Integer role) {
        OrgMemberCreate dto = new OrgMemberCreate();
        dto.setStudentId(studentId);
        dto.setMemberRole(role);
        return dto;
    }

    private OrgUnitCreate unitDto(String name, int unitType) {
        OrgUnitCreate dto = new OrgUnitCreate();
        dto.setUnitName(name);
        dto.setUnitType(unitType);
        return dto;
    }

    private OrgMemberApplyCreate applyDto(int type, Long unitId, Integer targetRole) {
        OrgMemberApplyCreate dto = new OrgMemberApplyCreate();
        dto.setApplyType(type);
        dto.setUnitId(unitId);
        dto.setTargetRole(targetRole);
        dto.setReason("申请测试");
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

    private void assertBiz(org.junit.jupiter.api.function.Executable action, ErrorCode code) {
        BusinessException ex = assertThrows(BusinessException.class, action);
        assertThat(ex.getErrorCode()).isEqualTo(code);
    }

    // ===== 提交（入社）=====

    @Test
    @DisplayName("入社-普通学生报名成功（可选部门，状态待审批）")
    void submitJoin_ok() {
        createStudentAndLogin();
        Long id = orgService.submitMemberApply(applyDto(1, unitIdByCode("CLUB_CS"), null));
        var page = orgService.myMemberApplyPage(new OrgMemberApplyQuery());
        assertThat(page.getRecords()).isNotEmpty();
        var vo = page.getRecords().get(0);
        assertThat(vo.getApplyType()).isEqualTo(1);
        assertThat(vo.getStatus()).isZero();
        assertThat(vo.getTargetRole()).isNull();
    }

    @Test
    @DisplayName("入社-已在册成员重复申请 400")
    void submitJoin_alreadyMember_400() {
        // 自给自足：先由书记把张三加进一个新组织，再让张三申请加入同一组织。
        // （原先直接断言"张三申请计算机协会被拒"，在档案/成员种子缺失的库里会因为
        //   另一条 400「没有学生档案」而**假绿**——错误码对了，但验的不是这个原因。）
        Long zhangSanId = studentIdOf("zhangsan");
        login("secretary");
        Long orgId = orgService.createUnit(unitDto(uniqueName(), 1));
        orgService.addMember(orgId, memberDto(zhangSanId, 5));
        login("zhangsan");
        assertBiz(() -> orgService.submitMemberApply(applyDto(1, orgId, null)), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("入社-同一组织已有待审批申请 400")
    void submitJoin_pendingDuplicate_400() {
        createStudentAndLogin();
        Long clubId = unitIdByCode("CLUB_CS");
        orgService.submitMemberApply(applyDto(1, clubId, null));
        assertBiz(() -> orgService.submitMemberApply(applyDto(1, clubId, null)), ErrorCode.BAD_REQUEST);
    }

    // ===== 审批（入社）=====

    @Test
    @DisplayName("入社审批-社长通过：自动入册（成员 rank=5）+ 申请状态已通过")
    void approveJoin_byOrgLeader_ok() {
        Long studentId = createStudentAndLogin();
        Long clubId = unitIdByCode("CLUB_CS");
        Long id = orgService.submitMemberApply(applyDto(1, clubId, null));
        login("clubleader");
        orgService.approveMemberApply(id);
        assertThat(orgMemberMapper.findActiveByUnitAndStudent(clubId, studentId).getMemberRole()).isEqualTo(5);
        assertThat(orgMemberApplyMapper.findByIdAny(id).getStatus()).isEqualTo(1);
    }

    @Test
    @DisplayName("入社审批-他组织正职 403（陈静只管组织部，管不到计算机协会）")
    void approveJoin_byOtherOrgLeader_403() {
        createStudentAndLogin();
        Long id = orgService.submitMemberApply(applyDto(1, unitIdByCode("CLUB_CS"), null));
        login("stux3");
        assertBiz(() -> orgService.approveMemberApply(id), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("入社审批-院长院级通过（最高权限口径）")
    void approveJoin_byDean_ok() {
        Long studentId = createStudentAndLogin();
        Long clubId = unitIdByCode("CLUB_CS");
        Long id = orgService.submitMemberApply(applyDto(1, clubId, null));
        login("dean");
        orgService.approveMemberApply(id);
        assertThat(orgMemberMapper.findActiveByUnitAndStudent(clubId, studentId)).isNotNull();
    }

    @Test
    @DisplayName("入社审批-本组织副职可批（副职能干活）")
    void approveJoin_byUnitDeputy_ok() {
        login("secretary");
        Long orgId = orgService.createUnit(unitDto(uniqueName(), 1));
        orgService.addMember(orgId, memberDto(studentIdOf("stux4"), 2));   // 赵蕾任新组织副职
        Long studentId = createStudentAndLogin();                          // 申请人是这名新学生
        Long id = orgService.submitMemberApply(applyDto(1, orgId, null));
        login("stux4");                                                    // 副职来审批
        orgService.approveMemberApply(id);
        assertThat(orgMemberMapper.findActiveByUnitAndStudent(orgId, studentId).getMemberRole()).isEqualTo(5);
    }

    // ===== 提交（任职）=====

    @Test
    @DisplayName("任职-非在册成员 400（先入社再谈任职）")
    void submitPosition_notMember_400() {
        createStudentAndLogin();
        assertBiz(() -> orgService.submitMemberApply(applyDto(2, unitIdByCode("CLUB_CS"), 2)),
                ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("任职-targetRole=5 越界 400（只能申请正职/副职/团委副书记）")
    void submitPosition_outOfRange_400() {
        login("zhangsan");
        assertBiz(() -> orgService.submitMemberApply(applyDto(2, unitIdByCode("CLUB_CS"), 5)),
                ErrorCode.BAD_REQUEST);
    }

    // ===== 审批（任职）=====

    @Test
    @DisplayName("任职审批-本组织副职 403（人事是建制，副职不能批）")
    void approvePosition_byUnitDeputy_403() {
        Long orgId = unitIdByCode("SU_CS_ORG");
        Long studentId = createStudentAndLogin();
        login("stux3");
        orgService.addMember(orgId, memberDto(studentId, 5));
        login("stux3");
        StpUtil.login(userIdOf(studentId));
        Long id = orgService.submitMemberApply(applyDto(2, orgId, 2));
        login("stux4");
        assertBiz(() -> orgService.approveMemberApply(id), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("任职审批-正职通过：身份变更 + 不绑系统角色（副职不需要）")
    void approvePosition_byUnitLeader_ok() {
        Long orgId = unitIdByCode("SU_CS_ORG");
        Long studentId = createStudentAndLogin();
        Long userId = userIdOf(studentId);
        login("stux3");
        orgService.addMember(orgId, memberDto(studentId, 5));
        StpUtil.login(userId);
        Long id = orgService.submitMemberApply(applyDto(2, orgId, 2));
        login("stux3");
        orgService.approveMemberApply(id);
        assertThat(orgMemberMapper.findActiveByUnitAndStudent(orgId, studentId).getMemberRole()).isEqualTo(2);
        assertThat(sysUserService.findRoleCodes(userId)).doesNotContain("club_leader");
    }

    @Test
    @DisplayName("任职审批-书记（院级）通过：升正职 + 补绑 club_leader 系统角色")
    void approvePosition_bySecretary_ok() {
        Long clubId = unitIdByCode("CLUB_CS");
        Long studentId = createStudentAndLogin();
        Long userId = userIdOf(studentId);
        login("clubleader");
        orgService.addMember(clubId, memberDto(studentId, 5));
        StpUtil.login(userId);
        Long id = orgService.submitMemberApply(applyDto(2, clubId, 1));
        login("secretary");
        orgService.approveMemberApply(id);
        assertThat(orgMemberMapper.findActiveByUnitAndStudent(clubId, studentId).getMemberRole()).isEqualTo(1);
        assertThat(sysUserService.findRoleCodes(userId)).contains("club_leader");
    }

    @Test
    @DisplayName("任职审批-驳回：意见必填（服务层兜底）")
    void rejectPosition_blankOpinion_400() {
        Long orgId = unitIdByCode("SU_CS_ORG");
        Long studentId = createStudentAndLogin();
        login("stux3");
        orgService.addMember(orgId, memberDto(studentId, 5));
        StpUtil.login(userIdOf(studentId));
        Long id = orgService.submitMemberApply(applyDto(2, orgId, 2));
        login("stux3");
        assertBiz(() -> orgService.rejectMemberApply(id, rejectDto("")), ErrorCode.BAD_REQUEST);
        orgService.rejectMemberApply(id, rejectDto("名额有限，下学期再议"));
        assertThat(orgMemberApplyMapper.findByIdAny(id).getStatus()).isEqualTo(2);
    }
}
