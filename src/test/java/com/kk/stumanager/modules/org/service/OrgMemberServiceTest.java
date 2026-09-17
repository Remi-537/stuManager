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
import com.kk.stumanager.modules.org.dto.OrgMemberCreate;
import com.kk.stumanager.modules.org.dto.OrgMemberQuery;
import com.kk.stumanager.modules.org.dto.OrgMemberUpdate;
import com.kk.stumanager.modules.org.dto.OrgUnitCreate;
import com.kk.stumanager.modules.org.entity.OrgMember;
import com.kk.stumanager.modules.org.mapper.OrgMemberMapper;
import com.kk.stumanager.modules.org.service.OrgService;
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

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 组织成员服务测试（第 35 课）。
 *
 * 重点验证"权限分正副"：正职(1)/团委副书记(3) 能增删改成员；副职(2) 不能动建制（403）；
 * 院级角色（secretary/student_admin/dean）限本院；uk_unit_student 防重复入社。
 */
@SpringBootTest
@Transactional
@DisplayName("组织成员服务测试（正副职权限分界）")
class OrgMemberServiceTest {

    @Autowired private OrgService orgService;
    @Autowired private SysUserService sysUserService;
    @Autowired private StuStudentService stuStudentService;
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

    private OrgMemberUpdate quitDto() {
        OrgMemberUpdate dto = new OrgMemberUpdate();
        dto.setStatus(2);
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

    private Long findInTree(java.util.List<com.kk.stumanager.modules.org.vo.OrgUnitTreeVO> nodes, String unitCode) {
        for (com.kk.stumanager.modules.org.vo.OrgUnitTreeVO n : nodes) {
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

    // ===== 用例 =====

    @Test
    @DisplayName("添加成员-正职（本组织部长）成功")
    void add_byLeader_ok() {
        Long orgId = unitIdByCode("SU_CS_ORG");
        Long studentId = createStudentAndLogin();
        login("stux3");
        Long id = orgService.addMember(orgId, memberDto(studentId, 5));
        assertThat(id).isNotNull();
        assertThat(orgMemberMapper.findActiveByUnitAndStudent(orgId, studentId)).isNotNull();
    }

    @Test
    @DisplayName("添加成员-重复入册 400（uk_unit_student 前的友好校验）")
    void add_duplicate_400() {
        // 自给自足（docs/10 用例规范）：自己建组织、自己加成员，再重复添加——
        // 不依赖种子里"张三已在计算机协会"，换库/清库后照样能跑，也不会因种子缺失而假绿。
        Long studentId = studentIdOf("zhangsan");
        login("secretary");
        Long orgId = orgService.createUnit(unitDto(uniqueName(), 1));
        orgService.addMember(orgId, memberDto(studentId, 5));
        assertBiz(() -> orgService.addMember(orgId, memberDto(studentId, 5)), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("添加成员-副职 403（副职不能动人事）")
    void add_byDeputy_403() {
        Long orgId = unitIdByCode("SU_CS_ORG");
        Long studentId = createStudentAndLogin();
        login("stux4");
        assertBiz(() -> orgService.addMember(orgId, memberDto(studentId, 5)), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("添加成员-正职可多人（主席团 3 人口径，不做唯一校验）")
    void add_leaderMultiple_ok() {
        login("secretary");
        Long id = orgService.createUnit(unitDto(uniqueName(), 1));
        for (int i = 0; i < 3; i++) {
            Long studentId = createStudentAndLogin();
            login("secretary");
            orgService.addMember(id, memberDto(studentId, 1));
            assertThat(orgMemberMapper.findActiveByUnitAndStudent(id, studentId).getMemberRole()).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("编辑成员-置退出回填退出日期")
    void update_quit_setsQuitDate() {
        Long orgId = unitIdByCode("SU_CS_ORG");
        Long studentId = createStudentAndLogin();
        login("stux3");
        Long mid = orgService.addMember(orgId, memberDto(studentId, 5));
        orgService.updateMember(mid, quitDto());
        OrgMember after = orgMemberMapper.findByIdAny(mid);
        assertThat(after.getStatus()).isEqualTo(2);
        assertThat(after.getQuitDate()).isNotNull();
        assertThat(orgMemberMapper.findActiveByUnitAndStudent(orgId, studentId)).isNull();
    }

    @Test
    @DisplayName("编辑成员-副职 403（置退出也是人事操作）")
    void update_byDeputy_403() {
        Long orgId = unitIdByCode("SU_CS_ORG");
        Long studentId = createStudentAndLogin();
        login("stux3");
        Long mid = orgService.addMember(orgId, memberDto(studentId, 5));
        login("stux4");
        assertBiz(() -> orgService.updateMember(mid, quitDto()), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("成员分页-辅导员跨院 404（H-15：与「组织不存在」同口径，防 ID 探测）")
    void page_crossCollege_404() {
        login("admin");
        OrgUnitCreate dto = unitDto(uniqueName(), 1);
        dto.setCollegeId(2L);
        Long otherCollegeOrg = orgService.createUnit(dto);
        login("counselor");
        assertBiz(() -> orgService.memberPage(otherCollegeOrg, new OrgMemberQuery()), ErrorCode.NOT_FOUND);
    }

    @Test
    @DisplayName("重新入册-已退出成员可再次加入（复籍复用同一行，不撞 uk_unit_student）")
    void add_afterQuit_revives() {
        Long orgId = unitIdByCode("SU_CS_ORG");
        Long studentId = createStudentAndLogin();
        login("stux3");
        Long mid = orgService.addMember(orgId, memberDto(studentId, 5));
        orgService.updateMember(mid, quitDto());                                  // 先置退出
        assertThat(orgMemberMapper.findActiveByUnitAndStudent(orgId, studentId)).isNull();
        Long again = orgService.addMember(orgId, memberDto(studentId, 3));        // 再次加入（换身份）
        assertThat(again).as("应复用历史行（复籍），而不是新插一行").isEqualTo(mid);
        OrgMember revived = orgMemberMapper.findByIdAny(mid);
        assertThat(revived.getStatus()).isEqualTo(1);
        assertThat(revived.getQuitDate()).isNull();
        assertThat(revived.getMemberRole()).isEqualTo(3);
    }

    @Test
    @DisplayName("成员分页-书记本院可见（含正职与副职）")
    void page_secretary_ok() {
        login("secretary");
        var page = orgService.memberPage(unitIdByCode("SU_CS_ORG"), new OrgMemberQuery());
        assertThat(page.getTotal()).isGreaterThanOrEqualTo(2);
    }
}
