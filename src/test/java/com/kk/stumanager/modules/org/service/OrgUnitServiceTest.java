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
import com.kk.stumanager.modules.org.dto.OrgUnitCreate;
import com.kk.stumanager.modules.org.entity.OrgUnitStatus;
import com.kk.stumanager.modules.org.mapper.OrgMemberMapper;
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
 * 组织服务测试（组织信息 + 数据范围，第 35 课）。
 *
 * 每个身份逐一过闸：admin 全量 / secretary·dean·student_admin 本院可写 / club_leader 本组织（正副分权）/ 学生只读。
 * 口径对照 docs/13 第 7 章；测试直接调 Service（绕过 Web 注解），验证的正是第二层数据范围闸。
 */
@SpringBootTest
@Transactional
@DisplayName("组织服务测试（组织信息与数据范围）")
class OrgUnitServiceTest {

    @Autowired private OrgService orgService;
    @Autowired private SysUserService sysUserService;
    @Autowired private StuStudentService stuStudentService;
    @Autowired private OrgMemberMapper orgMemberMapper;

    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeEach
    void initSaContext() {
        // Sa-Token 依赖 Web 请求上下文，纯 Service 测试手动 mock（样板来自 PartyServiceTest）
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaManager.setSaTokenContext(context);
        context.setContext(new SaRequestForMock(), new MockSaResponse(), new SaStorageForMock());
    }

    @AfterEach
    void clearContext() {
        StpUtil.logout();
        SaHolder.getContext().clearContext();
    }

    /** 最小可用响应 mock（Cookie 写入等全空实现，够 Sa-Token 内部调用即可） */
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

    /** 建一个全新学生并登录（新账号无系统角色），返回学生档案 ID */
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

    private int countNodes(List<OrgUnitTreeVO> nodes) {
        int n = nodes.size();
        for (OrgUnitTreeVO node : nodes) {
            n += countNodes(node.getChildren());
        }
        return n;
    }

    private void assertAllCollege(OrgUnitTreeVO node, Long collegeId) {
        assertThat(node.getCollegeId()).isEqualTo(collegeId);
        node.getChildren().forEach(c -> assertAllCollege(c, collegeId));
    }

    private void assertBiz(org.junit.jupiter.api.function.Executable action, ErrorCode code) {
        BusinessException ex = assertThrows(BusinessException.class, action);
        assertThat(ex.getErrorCode()).isEqualTo(code);
    }

    // ===== 创建 =====

    @Test
    @DisplayName("创建-书记本院成功：编号自动生成、归属本院、状态正常")
    void create_bySecretary_ok() {
        login("secretary");
        String name = uniqueName();
        Long id = orgService.createUnit(unitDto(name, 1));
        var vo = orgService.unitDetail(id);
        assertThat(vo.getCollegeId()).isEqualTo(1L);
        assertThat(vo.getStatus()).isEqualTo(OrgUnitStatus.NORMAL.getCode());
        assertThat(vo.getUnitCode()).startsWith("ORG");
    }

    @Test
    @DisplayName("创建-编号冲突 400")
    void create_duplicateCode_400() {
        login("secretary");
        OrgUnitCreate dto = unitDto(uniqueName(), 1);
        dto.setUnitCode("CLUB_CS");
        assertBiz(() -> orgService.createUnit(dto), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("创建-同学院同名 400")
    void create_sameName_400() {
        login("secretary");
        assertBiz(() -> orgService.createUnit(unitDto("计算机协会", 1)), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("创建-社团负责人不能直接建（组织成立走申请审批）403")
    void create_byClubLeader_403() {
        login("clubleader");
        assertBiz(() -> orgService.createUnit(unitDto(uniqueName(), 1)), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("创建-院长强制本院（传其他学院也落本院=1，院级口径）")
    void create_byDean_forcedOwnCollege() {
        login("dean");
        OrgUnitCreate dto = unitDto(uniqueName(), 1);
        dto.setCollegeId(2L);
        Long id = orgService.createUnit(dto);
        assertThat(orgService.unitDetail(id).getCollegeId()).isEqualTo(1L);
    }

    // ===== 树与数据范围 =====

    @Test
    @DisplayName("树-书记只见本院（全部节点 collegeId=1，院级口径）")
    void tree_secretary_ownCollegeOnly() {
        login("secretary");
        List<OrgUnitTreeVO> roots = orgService.unitTree();
        assertThat(roots).extracting(OrgUnitTreeVO::getUnitCode).contains("SU_CS", "CLUB_CS");
        roots.forEach(r -> assertAllCollege(r, 1L));
    }

    @Test
    @DisplayName("树-admin 全量（≥5 个种子组织，系统兜底）")
    void tree_admin_all() {
        login("admin");
        assertThat(countNodes(orgService.unitTree())).isGreaterThanOrEqualTo(5);
    }

    @Test
    @DisplayName("详情-跨院 404（防 ID 探测，与危机详情同口径）")
    void detail_crossCollege_404() {
        login("admin");
        OrgUnitCreate dto = unitDto(uniqueName(), 1);
        dto.setCollegeId(2L);
        Long id = orgService.createUnit(dto);
        login("secretary");
        assertBiz(() -> orgService.unitDetail(id), ErrorCode.NOT_FOUND);
    }

    // ===== 编辑（权限分正副）=====

    @Test
    @DisplayName("编辑-副职 403（副职不能动建制）")
    void update_byDeputy_403() {
        Long orgId = unitIdByCode("SU_CS_ORG");
        login("stux4");
        assertBiz(() -> orgService.updateUnit(orgId, unitDto("越权改名尝试", 2)), ErrorCode.FORBIDDEN);
    }

    @Test
    @DisplayName("编辑-正职成功（本组织）")
    void update_byLeader_ok() {
        Long orgId = unitIdByCode("SU_CS_ORG");
        login("stux3");
        String newName = "组织部·" + uniqueName();
        orgService.updateUnit(orgId, unitDto(newName, 2));
        assertThat(orgService.unitDetail(orgId).getUnitName()).isEqualTo(newName);
    }

    // ===== 删除 / 解散 =====

    @Test
    @DisplayName("删除-有在册成员 400（引导走解散流程留痕）")
    void delete_withMembers_400() {
        Long clubId = unitIdByCode("CLUB_CS");
        login("dean");
        assertBiz(() -> orgService.deleteUnit(clubId), ErrorCode.BAD_REQUEST);
    }

    @Test
    @DisplayName("解散-院长直接解散：全体在册成员置退出")
    void dissolve_membersQuit() {
        login("secretary");
        Long id = orgService.createUnit(unitDto(uniqueName(), 1));
        Long studentId = createStudentAndLogin();
        login("secretary");
        orgService.addMember(id, memberDto(studentId, 5));
        login("dean");
        orgService.dissolveUnit(id);
        assertThat(orgMemberMapper.findActiveByUnitAndStudent(id, studentId)).isNull();
    }
}
