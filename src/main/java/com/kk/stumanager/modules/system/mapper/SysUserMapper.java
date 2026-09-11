package com.kk.stumanager.modules.system.mapper;

import com.kk.stumanager.modules.system.dto.SysUserQuery;
import com.kk.stumanager.modules.system.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户数据访问层（Mapper）。
 *
 * SQL 已迁移至 resources/mapper/system/SysUserMapper.xml（SQL 与 Java 分离，XML 按模块分目录）。
 * 接口只保留方法签名：XML 的 id 与方法名一一对应，参数自动绑定。
 */
@Mapper
public interface SysUserMapper {

    // ===== 查询 =====

    List<SysUser> findAll();

    /** 按条件查询用户（动态 SQL + 分页 LIMIT；deleted 空=全部） */
    List<SysUser> findByQuery(SysUserQuery query);

    /** 按条件统计总数（分页 total 用） */
    long findCountByQuery(SysUserQuery query);

    /** 只查未删除的用户（登录/详情/软删前校验） */
    SysUser findById(Long id);

    /** 不限删除状态查用户（彻底删除前校验用） */
    SysUser findByIdAny(Long id);

    /** 登录按账号查（只查未删除） */
    SysUser findByUsername(String username);

    /**
     * 登录账号双通道（第 44 课）：用户名 或 学号/工号（user_no）都命中；只查未删除。
     *
     * @return 命中的用户；查不到返回 null（调用方与"密码错"共用一句提示，防账号枚举）
     */
    SysUser findByLoginAccount(String account);

    /** 统计账号占用（含已删） */
    int countByUsername(String username);

    // ===== 写 =====

    int insert(SysUser user);

    /** 管理员编辑（账号/密码不在本更新内） */
    int update(SysUser user);

    /** 软删除（回收站） */
    int softDeleteById(Long id);

    /** 批量软删除 */
    int softDeleteByIds(@Param("ids") List<Long> ids);

    /** 彻底删除（物理删除，无需先软删） */
    int hardDeleteById(Long id);

    /** 批量彻底删除 */
    int hardDeleteByIds(@Param("ids") List<Long> ids);

    // ===== 用户-角色关联 =====

    /** 查询用户拥有的角色编码集合（Sa-Token 鉴权数据源用） */
    List<String> findRoleCodesByUserId(Long userId);

    /** 清空用户的全部角色 */
    int deleteUserRoles(Long userId);

    /** 批量清空用户-角色关联 */
    int deleteUserRolesByIds(@Param("ids") List<Long> ids);

    /** 给用户插入一条角色绑定 */
    int insertUserRole(@Param("userId") Long userId, @Param("roleId") Long roleId);

    /** 按角色编码取未删除用户 id（跨模块通知用：危机事件通知书记/管理员） */
    List<Long> findUserIdsByRoleCode(@Param("roleCode") String roleCode);
}