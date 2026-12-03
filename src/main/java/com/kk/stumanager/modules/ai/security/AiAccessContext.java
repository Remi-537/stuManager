package com.kk.stumanager.modules.ai.security;

import java.util.List;
import java.util.Set;

/** Trusted server-side identity; never deserialize this object from a model or browser. */
public record AiAccessContext(
        Long userId,
        Set<String> roles,
        Set<String> permissions,
        Long collegeId,
        List<Long> classIds,
        boolean student) {
    public AiAccessContext {
        roles = Set.copyOf(roles);
        permissions = Set.copyOf(permissions);
        classIds = List.copyOf(classIds);
    }

    public boolean has(String permission) {
        return permissions.contains("*") || permissions.contains(permission);
    }

    public boolean staff() {
        return !student
                && (roles.stream()
                                .anyMatch(
                                        Set.of("admin", "dean", "secretary", "counselor")::contains)
                        || permissions.stream()
                                .anyMatch(
                                        Set.of(
                                                        "system:student:list",
                                                        "leave:approve",
                                                        "disc:case:list",
                                                        "assess:result:list",
                                                        "award:item:list",
                                                        "aid:review:add",
                                                        "award:review:level1",
                                                        "award:review:level2")
                                                ::contains));
    }

    public boolean all() {
        return staff() && roles.contains("admin");
    }

    public String authorizationVersion() {
        return new java.util.TreeSet<>(roles)
                + "|"
                + new java.util.TreeSet<>(permissions)
                + "|"
                + student
                + "|"
                + collegeId
                + "|"
                + new java.util.TreeSet<>(classIds);
    }
}
