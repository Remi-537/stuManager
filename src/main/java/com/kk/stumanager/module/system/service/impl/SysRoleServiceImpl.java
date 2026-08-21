package com.kk.stumanager.module.system.service.impl;

import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.module.system.dto.SysRoleCreate;
import com.kk.stumanager.module.system.entity.SysRole;
import com.kk.stumanager.module.system.mapper.SysRoleMapper;
import com.kk.stumanager.module.system.service.SysRoleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 角色业务实现。
 *
 * <p>第 5 课知识点（事务 @Transactional）：
 * 删除角色需要两步——清理关联表 + 删角色本身。
 * 两步都是数据库写操作，要么都成功、要么都失败（否则会出现"角色没了但关联还在"的脏数据），
 * 所以用 @Transactional 包住：方法内任何一步抛异常，两步一起回滚。</p>
 */
@Service
public class SysRoleServiceImpl implements SysRoleService {

    private final SysRoleMapper sysRoleMapper;

    public SysRoleServiceImpl(SysRoleMapper sysRoleMapper) {
        this.sysRoleMapper = sysRoleMapper;
    }

    @Override
    public List<SysRole> findAll() {
        return sysRoleMapper.findAll();
    }

    @Override
    public SysRole findById(Long id) {
        SysRole role = sysRoleMapper.findById(id);
        if (role == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "角色不存在: id=" + id);
        }
        return role;
    }

    @Override
    public Long create(SysRoleCreate dto) {
        if (sysRoleMapper.countByCode(dto.getRoleCode()) > 0) {
            throw new BusinessException("角色编码已存在: " + dto.getRoleCode());
        }
        SysRole role = new SysRole();
        role.setRoleCode(dto.getRoleCode());
        role.setRoleName(dto.getRoleName());
        role.setSort(dto.getSort() == null ? 0 : dto.getSort());
        role.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        role.setRemark(dto.getRemark());
        sysRoleMapper.insert(role);
        return role.getId();
    }

    @Override
    public void update(Long id, SysRoleCreate dto) {
        findById(id); // 不存在直接抛 404
        SysRole role = new SysRole();
        role.setId(id);
        role.setRoleName(dto.getRoleName());
        role.setSort(dto.getSort() == null ? 0 : dto.getSort());
        role.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        role.setRemark(dto.getRemark());
        sysRoleMapper.update(role);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        findById(id); // 不存在直接抛 404
        // 第一步：清理用户-角色关联（防止孤儿数据）
        sysRoleMapper.deleteUserRoleByRoleId(id);
        // 第二步：删除角色
        sysRoleMapper.deleteById(id);
    }

    @Override
    public List<SysRole> findRolesByUserId(Long userId) {
        return sysRoleMapper.findRolesByUserId(userId);
    }
}
