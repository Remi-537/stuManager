package com.kk.stumanager.common.cache;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.List;

/**
 * 用户角色/权限聚合缓存（P1-2 性能整改，）。
 *
 * 背景：一个业务请求里 sysUserService.findRoleCodes(uid) 会被反复调用 3~5 次，
 * 且每次 @SaCheckPermission 校验都要打库聚合——数据是「用户 ↔ 角色 ↔ 菜单」三表 JOIN，
 * 读多写少且变更低频，是典型可缓存数据。
 *
 * 【键】cache:role:{userId} / cache:perm:{userId}；TTL 60 秒。
 * 【失效】写即删：
 *   - 单用户维度的写（角色分配、用户停用/软删/恢复）→ {@link #evictUser}；
 *   - 角色定义或角色-菜单授权变更（影响该角色下所有用户）→ {@link #evictAllUsers}（低频操作，全量清可接受）。
 * 两个 Alive 查询（StpInterface 数据源）与非 Alive 查询共用同一键：
 * 对存活用户二者口径等价（SQL 均过滤 role.deleted=0 AND role.status=0），
 * 用户删除/停用由写即删兜底，不产生越权陈旧窗口（最长 60 秒内仍以 TTL 兜底）。
 */
@Component
public class UserPermCache {

    /** 角色定义/授权是低频操作，60 秒陈旧窗口在可接受范围（方案确认口径） */
    public static final Duration TTL = Duration.ofSeconds(60);

    private final RedisCacheStore store;

    public UserPermCache(RedisCacheStore store) {
        this.store = store;
    }

    private static String roleKey(long userId) {
        return "cache:role:" + userId;
    }

    private static String permKey(long userId) {
        return "cache:perm:" + userId;
    }

    /** 未命中返回 null，调用方回源查库后调用 putRoles 回填 */
    public List<String> getRoles(long userId) {
        return store.getStringList(roleKey(userId));
    }

    public void putRoles(long userId, List<String> roles) {
        store.put(roleKey(userId), roles, TTL);
    }

    /** 未命中返回 null，调用方回源查库后调用 putPerms 回填 */
    public List<String> getPerms(long userId) {
        return store.getStringList(permKey(userId));
    }

    public void putPerms(long userId, List<String> perms) {
        store.put(permKey(userId), perms, TTL);
    }

    /** 用户自身维度的角色/权限变化；事务提交后才删除，避免旧事务期间回源数据重新写回缓存。 */
    public void evictUser(long userId) {
        afterCommit(() -> evictUserNow(userId));
    }

    /** 角色编码/状态变更或角色-菜单重新授权；事务提交后全量清理。 */
    public void evictAllUsers() {
        afterCommit(this::evictAllUsersNow);
    }

    private void evictUserNow(long userId) {
        store.evict(roleKey(userId));
        store.evict(permKey(userId));
    }

    private void evictAllUsersNow() {
        store.evictByPattern("cache:role:*");
        store.evictByPattern("cache:perm:*");
    }

    private void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()
                || !TransactionSynchronizationManager.isActualTransactionActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
