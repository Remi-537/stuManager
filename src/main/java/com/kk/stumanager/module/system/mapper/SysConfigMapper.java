package com.kk.stumanager.module.system.mapper;

import com.kk.stumanager.module.system.dto.SysConfigQuery;
import com.kk.stumanager.module.system.entity.SysConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 系统参数数据访问层。SQL 在 resources/mapper/system/SysConfigMapper.xml。
 */
@Mapper
public interface SysConfigMapper {

    /** 按条件分页查询（keyword 模糊 key/value） */
    List<SysConfig> findByQuery(SysConfigQuery query);

    /** 按条件统计总数 */
    long findCountByQuery(SysConfigQuery query);

    /** 按 ID 查询 */
    SysConfig findById(Long id);

    /** 按参数键查询（新增查重 + 公开读取参数值） */
    SysConfig findByKey(String configKey);

    /** 新增（useGeneratedKeys 回填 id） */
    int insert(SysConfig config);

    /** 编辑（configKey 不可改） */
    int update(SysConfig config);

    /** 删除 */
    int deleteById(Long id);
}
