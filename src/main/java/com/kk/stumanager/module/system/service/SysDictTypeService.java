package com.kk.stumanager.module.system.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.system.dto.SysDictTypeCreate;
import com.kk.stumanager.module.system.dto.SysDictTypeQuery;
import com.kk.stumanager.module.system.entity.SysDictType;

/**
 * 字典类型业务接口。
 *
 * <p>第 7 课业务规则：</p>
 * <ul>
 *   <li>新增：dictCode 重复 → BusinessException("类型编码已存在: xxx")；</li>
 *   <li>删除：该类型下存在数据（countByCode &gt; 0）→ BusinessException("该类型下存在字典数据，禁止删除")；</li>
 *   <li>分页：默认 pageNum=1/pageSize=10 + offset 计算（照 SysUserService.page）。</li>
 * </ul>
 */
public interface SysDictTypeService {

    /** 分页查询字典类型 */
    PageResult<SysDictType> page(SysDictTypeQuery query);

    /** 按 ID 查询（不存在抛 404） */
    SysDictType findById(Long id);

    /** 新增（编码查重），返回新类型 ID */
    Long create(SysDictTypeCreate dto);

    /** 编辑（编码不可改） */
    void update(Long id, SysDictTypeCreate dto);

    /** 删除（先检查是否有数据） */
    void delete(Long id);
}
