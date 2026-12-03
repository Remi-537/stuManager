package com.kk.stumanager.modules.ai;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.kk.stumanager.modules.ai.security.*;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.*;

import org.junit.jupiter.api.*;

import java.util.*;

class AiAccessContextResolverTest {
    final SysMenuService menus = mock(SysMenuService.class);
    final SysUserService users = mock(SysUserService.class);
    final EduClassService classes = mock(EduClassService.class);
    final AiAccessContextResolver resolver = new AiAccessContextResolver(menus, users, classes);
    SysUser user;

    @BeforeEach
    void setup() {
        user = new SysUser();
        user.setId(1L);
        user.setDeleted(0);
        user.setStatus(0);
        user.setUserType(1);
        user.setCollegeId(9L);
        when(users.findByIdAny(1L)).thenReturn(user);
        when(menus.findPermsByUserIdAlive(1L)).thenReturn(List.of("system:student:list"));
        when(menus.findRoleCodesByUserIdAlive(1L)).thenReturn(List.of("counselor"));
        when(classes.findClassIdsOrNone(1L)).thenReturn(List.of(7L));
    }

    @Test
    void studentAdministratorAndUserTypeCannotGainBusinessAccess() {
        for (String role : List.of("student", "student_admin")) {
            when(menus.findRoleCodesByUserIdAlive(1L)).thenReturn(List.of(role, "admin"));
            assertThat(resolver.resolve(1L).staff()).isFalse();
        }
        when(menus.findRoleCodesByUserIdAlive(1L)).thenReturn(List.of("admin"));
        user.setUserType(2);
        assertThat(resolver.resolve(1L).staff()).isFalse();
    }

    @Test
    void counselorScopeIsClassesNotWholeCollege() {
        var actor = resolver.resolve(1L);
        assertThat(actor.classIds()).containsExactly(7L);
        assertThat(actor.collegeId()).isNull();
    }

    @Test
    void collegeManagerAndCustomReviewerRemainInCollege() {
        for (String role : List.of("dean", "secretary", "custom_reviewer")) {
            when(menus.findRoleCodesByUserIdAlive(1L)).thenReturn(List.of(role));
            assertThat(resolver.resolve(1L).collegeId()).isEqualTo(9L);
        }
    }

    @Test
    void disabledOrDeletedAccountFailsClosed() {
        user.setStatus(1);
        assertThatThrownBy(() -> resolver.resolve(1L)).hasMessageContaining("账号已失效");
        user.setStatus(0);
        user.setDeleted(1);
        assertThatThrownBy(() -> resolver.resolve(1L)).hasMessageContaining("账号已失效");
    }

    @Test
    void authorizationVersionIncludesIdentityModeAndScope() {
        var actor = resolver.resolve(1L);
        user.setUserType(2);
        assertThat(resolver.resolve(1L).authorizationVersion())
                .isNotEqualTo(actor.authorizationVersion());
    }

    @Test
    void userTypeOneStudentAdminRemainsPublicMode() {
        user.setUserType(1);
        when(menus.findRoleCodesByUserIdAlive(1L)).thenReturn(List.of("student_admin", "admin"));
        assertThat(resolver.resolve(1L).staff()).isFalse();
    }

    @Test
    void nullUserTypeCannotBecomeStaffByDefault() {
        user.setUserType(null);
        when(menus.findRoleCodesByUserIdAlive(1L)).thenReturn(List.of("admin"));
        when(menus.findPermsByUserIdAlive(1L)).thenReturn(List.of("*"));
        assertThat(resolver.resolve(1L).staff()).isFalse();
    }
}
