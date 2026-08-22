package com.kk.stumanager.module.system.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.system.dto.SysDictDataCreate;
import com.kk.stumanager.module.system.dto.SysDictDataQuery;
import com.kk.stumanager.module.system.entity.SysDictData;

import java.util.List;

/**
 * 字典数据业务接口。
 *
 * <p>业务规则：</p>
 * <ul>
 *   <li>新增：同编码下 dictValue 唯一（findByCodeAndValue 查重）；</li>
 *   <li>编辑：dictCode/dictValue 不可改（业务引用键）；</li>
 *   <li>下拉：findByDictCode 返回 status=0 且 sort ASC（由 XML 保证）。</li>
 * </ul>
 */
public interface SysDictDataService {

    /** 分页查询字典数据 */
    PageResult<SysDictData> page(SysDictDataQuery query);

    /** 按 ID 查询（不存在抛 404） */
    SysDictData findById(Long id);

    /** 新增（同编码值唯一查重），返回新数据 ID */
    Long create(SysDictDataCreate dto);

    /** 编辑（dictCode/dictValue 不可改） */
    void update(Long id, SysDictDataCreate dto);

    /** 删除 */
    void delete(Long id);

    /** 下拉接口：某类型下正常启用的数据（sort ASC） */
    List<SysDictData> findByDictCode(String dictCode);
}
