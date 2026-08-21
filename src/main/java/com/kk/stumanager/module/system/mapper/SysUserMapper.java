package com.kk.stumanager.module.system.mapper;

import com.kk.stumanager.module.system.dto.SysUserQuery;
import com.kk.stumanager.module.system.entity.SysUser;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 用户数据访问层（Mapper）：MyBatis 注解方式写 SQL。
 *
 * <p>第 5 课新增：用户-角色关联；第 7 课新增：动态 SQL、分页、逻辑删除、批量（&lt;foreach&gt;）。</p>
 */
@Mapper
public interface SysUserMapper {

    // ===== 查询 =====

    @Select("SELECT id, username, password, real_name, status, user_type, user_no, phone, email, deleted, create_time "
            + "FROM sys_user WHERE deleted = 0")
    List<SysUser> findAll();

    /** 按条件查询用户（动态 SQL + 分页 LIMIT）。deleted 为空=全部（含回收站）；pageSize 非空才分页 */
    @Select("<script>"
            + "SELECT id, username, password, real_name, status, user_type, user_no, phone, email, deleted, create_time FROM sys_user"
            + "<where>"
            + "<if test='keyword != null and keyword != \"\"'>"
            + "  AND (username LIKE CONCAT('%', #{keyword}, '%') OR real_name LIKE CONCAT('%', #{keyword}, '%') "
            + "       OR user_no LIKE CONCAT('%', #{keyword}, '%'))"
            + "</if>"
            + "<if test='userType != null'> AND user_type = #{userType}</if>"
            + "<if test='status != null'> AND status = #{status}</if>"
            + "<if test='deleted != null'> AND deleted = #{deleted}</if>"
            + "</where>"
            + " ORDER BY id ASC"
            + "<if test='pageSize != null'> LIMIT #{offset}, #{pageSize}</if>"
            + "</script>")
    List<SysUser> findByQuery(SysUserQuery query);

    /** 按条件统计总数（分页 total 用，条件与 findByQuery 保持一致） */
    @Select("<script>"
            + "SELECT COUNT(*) FROM sys_user"
            + "<where>"
            + "<if test='keyword != null and keyword != \"\"'>"
            + "  AND (username LIKE CONCAT('%', #{keyword}, '%') OR real_name LIKE CONCAT('%', #{keyword}, '%') "
            + "       OR user_no LIKE CONCAT('%', #{keyword}, '%'))"
            + "</if>"
            + "<if test='userType != null'> AND user_type = #{userType}</if>"
            + "<if test='status != null'> AND status = #{status}</if>"
            + "<if test='deleted != null'> AND deleted = #{deleted}</if>"
            + "</where>"
            + "</script>")
    long findCountByQuery(SysUserQuery query);

    /** 只查未删除的用户：登录、详情、软删前校验都用它（被删用户=不存在） */
    @Select("SELECT id, username, password, real_name, status, user_type, user_no, phone, email, deleted, create_time "
            + "FROM sys_user WHERE id = #{id} AND deleted = 0")
    SysUser findById(Long id);

    /** 不限删除状态查用户：彻底删除前校验"是否已先软删"用 */
    @Select("SELECT id, username, password, real_name, status, user_type, user_no, phone, email, deleted, create_time "
            + "FROM sys_user WHERE id = #{id}")
    SysUser findByIdAny(Long id);

    /** 登录按账号查（只查未删除；软删用户=登录失败） */
    @Select("SELECT id, username, password, real_name, status, user_type, user_no, phone, email, deleted, create_time "
            + "FROM sys_user WHERE username = #{username} AND deleted = 0")
    SysUser findByUsername(String username);

    /** 统计账号占用（含已删：软删账号保留占用，防重新注册同名） */
    @Select("SELECT COUNT(*) FROM sys_user WHERE username = #{username}")
    int countByUsername(String username);

    // ===== 写 =====

    @Insert("INSERT INTO sys_user (username, password, real_name, status, user_type, user_no, phone, email, create_time) "
            + "VALUES (#{username}, #{password}, #{realName}, #{status}, #{userType}, #{userNo}, #{phone}, #{email}, #{createTime})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SysUser user);

    /** 管理员编辑（登录账号与密码不在本更新内） */
    @Update("UPDATE sys_user SET real_name = #{realName}, user_type = #{userType}, user_no = #{userNo}, "
            + "phone = #{phone}, email = #{email}, status = #{status} WHERE id = #{id} AND deleted = 0")
    int update(SysUser user);

    /** 软删除（回收站）：deleted 置 1，登录与默认查询都查不到 */
    @Update("UPDATE sys_user SET deleted = 1 WHERE id = #{id}")
    int softDeleteById(Long id);

    /** 批量软删除：<foreach> 把 List 展开成 IN (?, ?, ?) —— 新知识点 */
    @Update("<script>UPDATE sys_user SET deleted = 1 WHERE id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int softDeleteByIds(@Param("ids") List<Long> ids);

    /** 彻底删除：物理 DELETE（调用方须保证已先软删，且已清角色关联） */
    @Delete("DELETE FROM sys_user WHERE id = #{id}")
    int hardDeleteById(Long id);

    /** 批量彻底删除 */
    @Delete("<script>DELETE FROM sys_user WHERE id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int hardDeleteByIds(@Param("ids") List<Long> ids);

    /** 统计集合中"未删除"的用户数（批量彻底删除前的安全检查：必须全部已软删） */
    @Select("<script>SELECT COUNT(*) FROM sys_user WHERE deleted = 0 AND id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    long countActiveByIds(@Param("ids") List<Long> ids);

    // ===== 用户-角色关联 =====

    /** 查询用户拥有的角色编码集合（Sa-Token 鉴权数据源用） */
    @Select("SELECT r.role_code FROM sys_role r JOIN sys_user_role ur ON r.id = ur.role_id WHERE ur.user_id = #{userId}")
    List<String> findRoleCodesByUserId(Long userId);

    /** 查询用户当前的角色 ID 集合 */
    @Select("SELECT role_id FROM sys_user_role WHERE user_id = #{userId}")
    List<Long> findRoleIdsByUserId(Long userId);

    /** 清空用户的全部角色（覆盖式分配的第一步 / 彻底删除前的关联清理） */
    @Delete("DELETE FROM sys_user_role WHERE user_id = #{userId}")
    int deleteUserRoles(Long userId);

    /** 批量清空用户-角色关联（批量彻底删除用） */
    @Delete("<script>DELETE FROM sys_user_role WHERE user_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int deleteUserRolesByIds(@Param("ids") List<Long> ids);

    /** 给用户插入一条角色绑定（多参数必须 @Param 指定名字） */
    @Insert("INSERT INTO sys_user_role (user_id, role_id) VALUES (#{userId}, #{roleId})")
    int insertUserRole(@Param("userId") Long userId, @Param("roleId") Long roleId);
}
