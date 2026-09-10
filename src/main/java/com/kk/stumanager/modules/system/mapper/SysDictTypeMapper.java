package com.kk.stumanager.modules.system.mapper;

import com.kk.stumanager.modules.system.dto.SysDictTypeQuery;
import com.kk.stumanager.modules.system.entity.SysDictType;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 字典类型数据访问层（Mapper）。
 *
 * SQL 全部在 resources/mapper/system/SysDictTypeMapper.xml：
 * XML 模式不用再跟注解里的引号转义搏斗，动态 SQL 用 &lt;where&gt;/&lt;if&gt;。
 */
@Mapper
public interface SysDictTypeMapper {

    /** 分页查询（keyword 模糊匹配编码/名称 + LIMIT 分页） */
    List<SysDictType> findByQuery(SysDictTypeQuery query);

    /** 同条件统计总数（分页组件需要 total） */
    long findCountByQuery(SysDictTypeQuery query);

    /** 按主键查询 */
    SysDictType findById(Long id);

    /** 按编码查询：新增前查重 / 编辑前校验 */
    SysDictType findByCode(String dictCode);

    /** 新增（useGeneratedKeys 把自增主键回填到实体 id） */
    int insert(SysDictType dictType);

    /** 编辑（编码不可改：SET 不含 dict_code） */
    int update(SysDictType dictType);

    /** 删除（删除前须由 Service 检查无数据） */
    int deleteById(Long id);
}