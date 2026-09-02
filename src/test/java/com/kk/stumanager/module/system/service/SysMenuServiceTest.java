package com.kk.stumanager.module.system.service;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.module.system.dto.SysRoleCreate;
import com.kk.stumanager.module.system.dto.SysUserRegister;
import com.kk.stumanager.module.system.entity.SysMenu;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 菜单服务单元测试（树组装是本模块最值得测的逻辑）。
 */
@SpringBootTest
@Transactional
@DisplayName("菜单服务测试")
class SysMenuServiceTest {

    @Autowired
    private SysMenuService sysMenuService;
    @Autowired
    private SysRoleService sysRoleService;   // 整改 #3 停用角色用例
    @Autowired
    private SysUserService sysUserService;   // 整改 #3 停用角色用例

    @Test
    @DisplayName("菜单树-根节点是系统管理且挂载了子菜单")
    void tree_shouldReturnNestedTree() {
        // Act：获取树
        List<SysMenu> roots = sysMenuService.tree();

        // Assert：根只有一个，是"系统管理"目录
        assertThat(roots).hasSize(1);
        SysMenu root = roots.get(0);
        assertThat(root.getMenuName()).isEqualTo("系统管理");
        // 根下面挂着 C 级菜单（用户管理/角色管理/字典管理/参数管理/日志管理）
        assertThat(root.getChildren()).hasSizeGreaterThanOrEqualTo(5);
    }

    @Test
    @DisplayName("权限标识-管理员拥有 35 个权限点")
    void findPermsByUserId_shouldReturnAdminPerms() {
        List<String> perms = sysMenuService.findPermsByUserId(1L);
        assertThat(perms).hasSize(35);   // 5用户 + 5角色 + 4字典 + 4参数 + 1日志 + 4学院 + 4专业 + 4班级 + 4学生
        assertThat(perms).contains("system:user:list", "system:operlog:list", "system:college:list", "system:major:list", "system:class:list", "system:student:list");
    }

    @Test
    @DisplayName("角色菜单-管理员绑定 36 个菜单")
    void findMenuIdsByRoleId_shouldReturnAllForAdmin() {
        List<Long> ids = sysMenuService.findMenuIdsByRoleId(1L);
        assertThat(ids).hasSize(36);   // 20 个系统维护 + 4 学院 + 4 专业 + 4 班级 + 4 学生
    }

    @Test
    @DisplayName("分配菜单-覆盖式且拒绝空列表")
    void assignMenus_shouldReplaceAndRejectEmpty() {
        // Arrange：给辅导员角色(3)先配一套
        sysMenuService.assignMenus(3L, List.of(3L, 6L, 7L));
        assertThat(sysMenuService.findMenuIdsByRoleId(3L)).containsExactly(3L, 6L, 7L);

        // Act：再覆盖成另一套
        sysMenuService.assignMenus(3L, List.of(2L));
        assertThat(sysMenuService.findMenuIdsByRoleId(3L)).containsExactly(2L);

        // Assert：空列表必须拒绝
        assertThrows(BusinessException.class, () -> sysMenuService.assignMenus(3L, List.of()));
    }

    @Test
    @DisplayName("权限聚合-停用角色即时失效（整改 #3）")
    void perms_shouldExcludeDisabledRole() {
        // Arrange：建测试角色并分配菜单 34（system:student:add），绑定到测试用户
        SysRoleCreate rc = new SysRoleCreate();
        rc.setRoleCode("ut_dis_" + System.currentTimeMillis());
        rc.setRoleName("停用测试角色");
        Long roleId = sysRoleService.create(rc);
        sysMenuService.assignMenus(roleId, List.of(34L));
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername("ut_dis_" + System.currentTimeMillis());
        reg.setPassword("123456");
        Long uid = sysUserService.register(reg);
        sysUserService.assignRoles(uid, List.of(roleId));
        // Act/Assert：正常状态 → 权限可见
        assertThat(sysMenuService.findPermsByUserId(uid)).contains("system:student:add");
        // 停用角色（status=1）→ 权限立即消失
        SysRoleCreate upd = new SysRoleCreate();
        upd.setRoleName("停用测试角色");
        upd.setStatus(1);
        sysRoleService.update(roleId, upd);
        assertThat(sysMenuService.findPermsByUserId(uid)).doesNotContain("system:student:add");
    }
}
