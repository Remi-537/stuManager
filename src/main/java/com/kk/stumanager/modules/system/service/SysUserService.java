package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.modules.system.dto.SysUserLogin;
import com.kk.stumanager.modules.system.dto.SysUserQuery;
import com.kk.stumanager.modules.system.dto.SysUserCreate;
import com.kk.stumanager.modules.system.dto.SysUserRegister;
import com.kk.stumanager.modules.system.dto.SysUserUpdate;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.entity.SysUser;

import java.util.List;

/**
 * 用户业务接口（面向接口编程）。
 */
public interface SysUserService {

    /** 分页查询用户（条件均可空；返回 total + 当前页数据） */
    PageResult<SysUser> page(SysUserQuery query);

    /** 管理员编辑用户（账号/密码不可改） */
    void update(Long id, SysUserUpdate dto);

    /** 软删除（回收站）：deleted=1，不可登录 */
    void deleteSoft(Long id);

    /** 批量软删除 */
    void deleteSoft(List<Long> ids);

    /** 彻底删除：仅允许对已软删用户执行（先删后清） */
    void deleteHard(Long id);

    /** 批量彻底删除 */
    void deleteHard(List<Long> ids);

    SysUser findById(Long id);

    /**
     * 按主键查询（不过滤软删；查不到返回 null，**不抛异常**）。
     *
     * 第 36 课新增：给"先判存在性、再决定要不要删"的调用方用。
     * 靠 try-catch 吞 {@link #findById} 的异常来判断存在性是错的——被调方法带 @Transactional 时，
     * 异常穿出内层代理会把当前物理事务标记为 rollback-only，外层提交时抛 UnexpectedRollbackException。
     */
    SysUser findByIdAny(Long id);

    Long register(SysUserRegister dto);

    /**
     * 管理员新增用户（第 27 课补齐）：账号查重 + BCrypt 加密 + 可选初始角色。
     * 与 register 的区别：可指定身份/学院/角色，且需 system:user:add 权限（Controller 注解）。
     *
     * @return 新用户 id；账号已存在抛 400
     */
    Long create(SysUserCreate dto);

    SysUser findByUsername(String username);

    String login(SysUserLogin dto);

    SysUser getCurrentUser();

    /** 用户拥有的角色编码集合（鉴权与展示用） */
    List<String> findRoleCodes(Long userId);

    /** 为用户分配角色（覆盖式：先清空旧角色再插入新角色） */
    void assignRoles(Long userId, List<Long> roleIds);

    /**
     * 按角色编码取用户 id 列表（跨模块能力：危机事件按等级即时通知书记/管理员）。
     * 过滤软删用户与软删/停用角色——通知只发给"当前有效"的账号。
     */
    List<Long> findUserIdsByRoleCode(String roleCode);
}
