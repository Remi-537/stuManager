package com.kk.stumanager.modules.system.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.system.dto.SysConfigCreate;
import com.kk.stumanager.modules.system.dto.SysConfigQuery;
import com.kk.stumanager.modules.system.entity.SysConfig;

/**
 * 系统参数业务接口。
 */
public interface SysConfigService {

    /** 分页查询 */
    PageResult<SysConfig> page(SysConfigQuery query);

    /** 按 ID 查询（不存在抛 404） */
    SysConfig findById(Long id);

    /** 按参数键查询（供公开读取接口用） */
    SysConfig findByKey(String configKey);

    /** 新增（key 查重），返回新 ID */
    Long create(SysConfigCreate dto);

    /** 编辑（configKey 不可改） */
    void update(Long id, SysConfigCreate dto);

    /** 删除 */
    void delete(Long id);
}
