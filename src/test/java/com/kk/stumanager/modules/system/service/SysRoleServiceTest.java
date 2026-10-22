package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.system.dto.SysRoleCreate;
import com.kk.stumanager.modules.system.entity.SysRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 角色服务单元测试。
 */
@SpringBootTest
@Transactional
@DisplayName("角色服务测试")
class SysRoleServiceTest {

    @Autowired
    private SysRoleService sysRoleService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("查询-种子角色（第 35 课新增 club_leader，共 7 个）")
    void findAll_shouldContainSeededRoles() {
        List<SysRole> roles = sysRoleService.findAll();
        assertThat(roles).hasSize(7);   // 种子：admin/dean/secretary/counselor/student_admin/student + club_leader
        assertThat(roles).extracting(SysRole::getRoleCode)
                .contains("admin", "dean", "student", "club_leader");
    }

    @Test
    @DisplayName("新增-编码查重")
    void create_shouldRejectDuplicateCode() {
        // Arrange：唯一编码
        String code = "ut_role_" + System.currentTimeMillis();
        SysRoleCreate dto = new SysRoleCreate();
        dto.setRoleCode(code);
        dto.setRoleName("测试角色");

        // Act
        Long id = sysRoleService.create(dto);
        assertThat(id).isNotNull();

        // Assert：重复编码抛业务异常
        BusinessException ex = assertThrows(BusinessException.class,
                () -> sysRoleService.create(dto));
        assertThat(ex.getMessage()).contains("已存在", code, "测试角色", "id=");
    }

    @Test
    @DisplayName("编辑与删除-基于实体改造")
    void updateAndDelete_shouldWork() {
        // Arrange：先建后改
        String code = "ut_role2_" + System.currentTimeMillis();
        SysRoleCreate dto = new SysRoleCreate();
        dto.setRoleCode(code);
        dto.setRoleName("旧名");
        Long id = sysRoleService.create(dto);

        // Act：改名
        SysRoleCreate upd = new SysRoleCreate();
        upd.setRoleCode(code);      // 编码不可改，但请求会带
        upd.setRoleName("新名");
        sysRoleService.update(id, upd);

        // Assert：名字已改、编码不变
        SysRole role = sysRoleService.findById(id);
        assertThat(role.getRoleName()).isEqualTo("新名");
        assertThat(role.getRoleCode()).isEqualTo(code);

        // Act + Assert：删除后再查 404
        sysRoleService.delete(id);
        assertThrows(BusinessException.class, () -> sysRoleService.findById(id));
    }

    @Test
    @DisplayName("查询用户角色-admin 有 admin 角色")
    void findRolesByUserId_shouldReturnAdminForAdminUser() {
        List<SysRole> roles = sysRoleService.findRolesByUserId(1L);
        assertThat(roles).extracting(SysRole::getRoleCode).contains("admin");
    }

    @Test
    @DisplayName("彻底删除-清理角色菜单关联（不留孤儿授权行）")
    void deleteHard_shouldCleanRoleMenu() {
        // Arrange：建角色并手工挂一条菜单授权
        String code = "ut_role_hard_" + System.currentTimeMillis();
        SysRoleCreate dto = new SysRoleCreate();
        dto.setRoleCode(code);
        dto.setRoleName("待彻底删除");
        Long id = sysRoleService.create(dto);
        jdbcTemplate.update("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (?, ?)", id, 1L);
        assertThat(countRoleMenu(id)).isEqualTo(1);

        // Act
        sysRoleService.deleteHard(id);

        // Assert：角色行没了，授权行也没了（否则 sys_role_menu 留下孤儿）
        assertThat(countRoleMenu(id)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_role WHERE id = ?", Long.class, id)).isZero();
    }

    private long countRoleMenu(Long roleId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_role_menu WHERE role_id = ?", Long.class, roleId);
    }
}
