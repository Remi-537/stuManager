package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.modules.system.dto.SysRoleCreate;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.entity.SysMenu;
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

        // Assert：六大根目录齐全（系统管理 + 五个业务根）
        assertThat(roots).extracting(SysMenu::getMenuName)
                .contains("系统管理", "请假管理", "违纪管理", "资助管理", "党团管理", "综合素质测评");
        // 系统管理根下面挂着 C 级菜单（用户/角色/字典/参数/日志）
        SysMenu sysRoot = roots.stream()
                .filter(r -> "系统管理".equals(r.getMenuName())).findFirst().orElseThrow();
        assertThat(sysRoot.getChildren()).hasSizeGreaterThanOrEqualTo(5);
    }

    @Test
    @DisplayName("权限标识-管理员是系统最高权限：系统+业务权限都有（第 24 课定稿）")
    void findPermsByUserId_shouldReturnSuperSetForAdmin() {
        List<String> perms = sysMenuService.findPermsByUserId(1L);
        // 系统管理权限
        assertThat(perms).contains("system:user:list", "system:operlog:list", "system:role:list");
        // 业务权限同样具备（admin = 系统最高权限，高于 dean——第 24 课回调）
        assertThat(perms).contains("system:student:list", "leave:approve", "disc:case:list",
                "aid:fund:list", "party:profile:list", "assess:scheme:list");
    }

    @Test
    @DisplayName("角色菜单-管理员绑定系统+业务全部菜单（第 24 课定稿）")
    void findMenuIdsByRoleId_shouldReturnAllMenusForAdmin() {
        List<Long> ids = sysMenuService.findMenuIdsByRoleId(1L);
        // 系统菜单（1~32 抽样）与业务菜单（≥33 抽样）都在列
        assertThat(ids).contains(1L, 2L, 21L, 37L, 39L, 46L, 56L, 59L);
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
