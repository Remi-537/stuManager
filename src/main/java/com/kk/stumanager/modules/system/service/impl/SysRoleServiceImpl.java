package com.kk.stumanager.modules.system.service.impl;

import com.kk.stumanager.common.cache.UserPermCache;
import com.kk.stumanager.common.exception.BusinessException;
import com.kk.stumanager.common.result.ErrorCode;
import com.kk.stumanager.modules.system.dto.SysRoleCreate;
import com.kk.stumanager.modules.system.entity.SysRole;
import com.kk.stumanager.modules.system.mapper.SysRoleMapper;
import com.kk.stumanager.modules.system.service.SysMenuService;
import com.kk.stumanager.modules.system.service.SysRoleService;
import org.springframework.stereotype.Service;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import com.kk.stumanager.common.result.PageResult;

/**
 * 角色业务实现。
 *
 * 第 5 课知识点（事务 @Transactional）：
 * 彻底删除角色需要两步——清理关联表 + 物理删角色本身。
 * 两步都是数据库写操作，要么都成功、要么都失败（否则会出现"角色没了但关联还在"的脏数据），
 * 所以用 @Transactional 包住：方法内任何一步抛异常，两步一起回滚。
 *
 * 第 44 课补充（新增角色直接配权限）：
 * create/update 也变成"多步写"（角色行 + sys_role_menu 关联行），所以同样要 @Transactional。
 * 菜单授权不另写一套 SQL——直接复用 SysMenuService.assignMenus（覆盖式：先清空再插），
 * 一个业务动作只留一个实现出口，避免两处逻辑各自演化后对不上。
 *
 * 删除分两级（与用户/专业模块一致）：
 * delete=软删（deleted=1，权限聚合自动过滤）；deleteHard=物理删除（清关联+删行，事务包住）。
 */
@Service
public class SysRoleServiceImpl implements SysRoleService {

    private final SysRoleMapper sysRoleMapper;
    private final SysMenuService sysMenuService;
    private final UserPermCache permCache;

    public SysRoleServiceImpl(SysRoleMapper sysRoleMapper, SysMenuService sysMenuService, UserPermCache permCache) {
        this.sysRoleMapper = sysRoleMapper;
        this.sysMenuService = sysMenuService;
        this.permCache = permCache;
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
    @Transactional    // 第 44 课：角色行 + sys_role_menu 关联行，两步写操作必须同生共死
    public Long create(SysRoleCreate dto) {
        SysRole conflict = sysRoleMapper.findActiveByCode(dto.getRoleCode());
        if (conflict != null) {
            throw roleCodeConflict(dto.getRoleCode(), conflict);
        }
        SysRole role = new SysRole();
        role.setRoleCode(dto.getRoleCode());
        role.setRoleName(dto.getRoleName());
        role.setSort(dto.getSort() == null ? 0 : dto.getSort());
        role.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        role.setRemark(dto.getRemark());
        try {
            sysRoleMapper.insert(role);
        } catch (DuplicateKeyException e) {
            throw roleCodeConflict(dto.getRoleCode(), sysRoleMapper.findActiveByCodeForShare(dto.getRoleCode()));
        }
        // 新增时直接带权限：menuIds 非空才授权（空表示只建角色，不改菜单关联）
        assignMenusIfPresent(role.getId(), dto.getMenuIds());
        return role.getId();
    }

    @Override
    @Transactional    // 第 44 课：改角色基础信息 + 覆盖式改菜单关联，同样要事务
    public void update(Long id, SysRoleCreate dto) {
        findById(id); // 不存在直接抛 404
        SysRole role = new SysRole();
        role.setId(id);
        role.setRoleName(dto.getRoleName());
        role.setSort(dto.getSort() == null ? 0 : dto.getSort());
        role.setStatus(dto.getStatus() == null ? 0 : dto.getStatus());
        role.setRemark(dto.getRemark());
        sysRoleMapper.update(role);
        // 角色状态/名称变更影响全部持有者的角色聚合 → 全量清缓存
        permCache.evictAllUsers();
        // 修改时同样支持带权限；menuIds 为空 = 本次不动菜单关联（与专用授权接口「不允许清空」口径一致）
        assignMenusIfPresent(id, dto.getMenuIds());
    }

    /**
     * 授权菜单（可空则跳过）。
     *
     * 复用 SysMenuService.assignMenus 的覆盖式授权（清空旧关联 + 重插），
     * 不在角色模块重写一遍 SQL——两处实现迟早会漂移。
     *
     * @param roleId  角色 ID
     * @param menuIds 菜单 ID 集合，null/空 视为「本次不调整权限」直接跳过
     */
    private void assignMenusIfPresent(Long roleId, List<Long> menuIds) {
        if (menuIds == null || menuIds.isEmpty()) {
            return;
        }
        // 去重去空，避免前端把勾选+半选合并提交时出现重复 ID
        List<Long> distinct = menuIds.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (distinct.isEmpty()) {
            return;
        }
        sysMenuService.assignMenus(roleId, distinct);
    }

    @Override
    public void delete(Long id) {
        findById(id); // 不存在/已软删直接抛 404
        // 逻辑删除：deleted=1（列表、权限聚合等查询自动过滤；关联保留，可恢复）
        sysRoleMapper.softDeleteById(id);
        // 角色失效影响全部持有者的角色聚合 → 全量清缓存
        permCache.evictAllUsers();
    }

    @Override
    @Transactional
    public void deleteHard(Long id) {
        // 用 findByIdAny（不限删除状态）：无论是否软删，都允许直接彻底删除
        SysRole role = sysRoleMapper.findByIdAny(id);
        if (role == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "角色不存在: id=" + id);
        }
        // 第一步：清理用户-角色关联（防止孤儿数据）
        sysRoleMapper.deleteUserRoleByRoleId(id);
        // 第二步：清理角色-菜单关联（否则 sys_role_menu 留下指向已删角色的孤儿行）
        sysRoleMapper.deleteRoleMenuByRoleId(id);
        // 第三步：物理删除角色（事务包住，三步同生共死）
        sysRoleMapper.deleteById(id);
        // 角色及全部关联被清 → 全量清缓存
        permCache.evictAllUsers();
    }

    @Override
    public List<SysRole> findRolesByUserId(Long userId) {
        return sysRoleMapper.findRolesByUserId(userId);
    }

    // ============================================================
    // 管理员回收站：已软删数据查看与恢复
    // ============================================================

    @Override
    public PageResult<SysRole> recyclePage(int pageNum, int pageSize) {
        if (pageNum < 1) pageNum = 1;
        if (pageSize < 1) pageSize = 10;
        if (pageSize > 100) pageSize = 100;
        long offset = (long) (pageNum - 1) * pageSize;
        long total = sysRoleMapper.countRecycle();
        List<SysRole> records = sysRoleMapper.findRecycle(offset, pageSize);
        return new PageResult<>(total, records);
    }

    @Override
    @Transactional
    public void restore(Long id) {
        if (id == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少记录 ID");
        }
        // 恢复 = 一条带「必须仍处于已删」前置的 CAS UPDATE：影响 0 行说明记录不存在或已被恢复
        SysRole deleted = sysRoleMapper.findByIdAny(id);
        if (deleted == null || deleted.getDeleted() != 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        }
        SysRole conflict = sysRoleMapper.findActiveByCode(deleted.getRoleCode());
        if (conflict != null) throw roleCodeConflict(deleted.getRoleCode(), conflict);
        try {
            if (sysRoleMapper.restoreById(id) == 0) throw new BusinessException(ErrorCode.NOT_FOUND, "记录不存在或未被删除: id=" + id);
        } catch (DuplicateKeyException e) {
            throw roleCodeConflict(deleted.getRoleCode(), sysRoleMapper.findActiveByCodeForShare(deleted.getRoleCode()));
        }
        // 恢复后角色重新生效 → 全量清缓存
        permCache.evictAllUsers();
    }

    private BusinessException roleCodeConflict(String code, SysRole owner) {
        String text = owner == null ? "其他角色" : "角色「" + owner.getRoleName() + "」(id=" + owner.getId() + ")";
        return new BusinessException(ErrorCode.BAD_REQUEST, "编码 " + code + " 已存在，已被" + text + "占用，请更换编码或先删除占用记录再恢复");
    }

}
