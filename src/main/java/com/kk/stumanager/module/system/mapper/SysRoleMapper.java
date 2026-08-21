package com.kk.stumanager.module.system.mapper;

import com.kk.stumanager.module.system.entity.SysRole;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 角色数据访问层（Mapper）：MyBatis 注解 SQL。
 */
@Mapper
public interface SysRoleMapper {

    @Select("SELECT id, role_code, role_name, sort, status, remark, create_time FROM sys_role ORDER BY sort ASC")
    List<SysRole> findAll();

    @Select("SELECT id, role_code, role_name, sort, status, remark, create_time FROM sys_role WHERE id = #{id}")
    SysRole findById(Long id);

    @Select("SELECT COUNT(*) FROM sys_role WHERE role_code = #{roleCode}")
    int countByCode(String roleCode);

    @Insert("INSERT INTO sys_role (role_code, role_name, sort, status, remark) VALUES (#{roleCode}, #{roleName}, #{sort}, #{status}, #{remark})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SysRole role);

    @Update("UPDATE sys_role SET role_name = #{roleName}, sort = #{sort}, status = #{status}, remark = #{remark} WHERE id = #{id}")
    int update(SysRole role);

    @Delete("DELETE FROM sys_role WHERE id = #{id}")
    int deleteById(Long id);

    @Delete("DELETE FROM sys_user_role WHERE role_id = #{roleId}")
    int deleteUserRoleByRoleId(Long roleId);

    /** 查询某用户拥有的角色列表（多表 JOIN） */
    @Select("SELECT r.id, r.role_code, r.role_name, r.sort, r.status, r.remark, r.create_time "
            + "FROM sys_role r JOIN sys_user_role ur ON r.id = ur.role_id "
            + "WHERE ur.user_id = #{userId} ORDER BY r.sort ASC")
    List<SysRole> findRolesByUserId(Long userId);
}
