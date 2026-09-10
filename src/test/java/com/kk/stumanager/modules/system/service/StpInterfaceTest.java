package com.kk.stumanager.modules.system.service;

import cn.dev33.satoken.stp.StpInterface;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 权限数据源守卫测试：软删用户的权限必须立即归零（安全红线）。
 */
@SpringBootTest
@Transactional
@DisplayName("权限数据源守卫测试")
class StpInterfaceTest {

    @Autowired
    private StpInterface stpInterface;   // 注入 Sa-Token 权限数据源实现（本项目唯一实现）

    @Autowired
    private SysUserService sysUserService;

    @Test
    @DisplayName("软删用户-权限与角色立即归零")
    void softDeletedUser_shouldHaveNoPermsOrRoles() {
        // Arrange：注册用户并绑定 admin 角色（获得全部权限）
        String username = "ut_guard_" + System.currentTimeMillis();
        SysUserRegister reg = new SysUserRegister();
        reg.setUsername(username);
        reg.setPassword("123456");
        Long userId = sysUserService.register(reg);
        sysUserService.assignRoles(userId, List.of(1L));   // 1 = admin 角色

        // Act：软删前权限非空（守卫不该误伤正常用户）
        List<String> permsBefore = stpInterface.getPermissionList(userId, "login");
        assertThat(permsBefore).isNotEmpty();

        // 软删用户
        sysUserService.deleteSoft(userId);

        // Assert：软删后权限与角色一律为空（数据源守卫生效）
        assertThat(stpInterface.getPermissionList(userId, "login")).isEmpty();
        assertThat(stpInterface.getRoleList(userId, "login")).isEmpty();
    }
}
