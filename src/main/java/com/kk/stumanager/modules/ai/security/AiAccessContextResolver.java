package com.kk.stumanager.modules.ai.security;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.student.service.EduClassService;
import com.kk.stumanager.modules.system.entity.SysUser;
import com.kk.stumanager.modules.system.service.SysMenuService;
import com.kk.stumanager.modules.system.service.SysUserService;

import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;

@Component
public class AiAccessContextResolver {
    private final SysMenuService menus;
    private final SysUserService users;
    private final EduClassService classes;

    public AiAccessContextResolver(
            SysMenuService menus, SysUserService users, EduClassService classes) {
        this.menus = menus;
        this.users = users;
        this.classes = classes;
    }

    /** Re-read on every tool call: revocation must not wait for an AI conversation to expire. */
    public AiAccessContext resolve(Long userId) {
        SysUser user = users.findByIdAny(userId);
        if (user == null
                || !Integer.valueOf(0).equals(user.getDeleted())
                || !Integer.valueOf(0).equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "账号已失效，请重新登录");
        }
        var roleRows = menus.findRoleCodesByUserIdAlive(userId);
        var permissionRows = menus.findPermsByUserIdAlive(userId);
        if (roleRows == null || permissionRows == null)
            throw new BusinessException(ErrorCode.FORBIDDEN, "无法验证AI访问权限");
        var roles = new HashSet<>(roleRows);
        var permissions = new HashSet<>(permissionRows);
        // A student role always restricts business access, even on incorrectly multi-role accounts.
        boolean student =
                Integer.valueOf(2).equals(user.getUserType())
                        || roles.contains("student")
                        || roles.contains("student_admin");
        // Never reinterpret an unknown or nullable account type as a teacher.
        boolean eligibleStaff = Integer.valueOf(1).equals(user.getUserType()) && !student;
        boolean collegeRole = roles.contains("dean") || roles.contains("secretary");
        List<Long> classIds =
                eligibleStaff && !collegeRole && roles.contains("counselor")
                        ? classes.findClassIdsOrNone(userId)
                        : List.of();
        Long collegeId =
                !student && (collegeRole || !roles.contains("counselor"))
                        ? user.getCollegeId()
                        : null;
        return new AiAccessContext(userId, roles, permissions, collegeId, classIds, !eligibleStaff);
    }
}
