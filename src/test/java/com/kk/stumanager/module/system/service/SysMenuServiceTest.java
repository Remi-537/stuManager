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
    @DisplayName("菜单树-五大根节点齐全，系统管理挂载子菜单")
    void tree_shouldReturnNestedTree() {
        // Act：获取树
        List<SysMenu> roots = sysMenuService.tree();

        // Assert：五大根目录齐全（系统管理 + 四个业务根，第 21 课权限整改后的结构）
        assertThat(roots).extracting(SysMenu::getMenuName)
                .contains("系统管理", "请假管理", "违纪管理", "资助管理", "党团管理");
        // 系统管理根下面挂着 C 级菜单（用户/角色/字典/参数/日志）
        SysMenu sysRoot = roots.stream()
                .filter(r -> "系统管理".equals(r.getMenuName())).findFirst().orElseThrow();
        assertThat(sysRoot.getChildren()).hasSizeGreaterThanOrEqualTo(5);
    }

    @Test
    @DisplayName("权限标识-管理员只保留系统管理权限（第 21 课整改：业务权限归院长）")
    void findPermsByUserId_shouldReturnSystemOnlyForAdmin() {
        List<String> perms = sysMenuService.findPermsByUserId(1L);
        // 系统管理权限保留（抽查）
        assertThat(perms).contains("system:user:list", "system:operlog:list",
                "system:college:list", "system:major:list", "system:class:list");
        // 业务权限全部移除（范围断言——踩坑 #24：不断言数量，断言"不含谁"）
        assertThat(perms).noneMatch(p ->
                p.startsWith("system:student") || p.startsWith("leave:")
                        || p.startsWith("disc:") || p.startsWith("aid:") || p.startsWith("party:"));
    }

    @Test
    @DisplayName("角色菜单-管理员只有系统菜单（id≤32），业务菜单（33~58）归院长")
    void findMenuIdsByRoleId_shouldReturnSystemOnlyForAdmin() {
        List<Long> ids = sysMenuService.findMenuIdsByRoleId(1L);
        // 范围断言：不含任何业务菜单 id（≥33）；系统菜单抽查在列
        assertThat(ids).noneMatch(menuId -> menuId >= 33);
        assertThat(ids).contains(1L, 2L, 3L, 21L);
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
