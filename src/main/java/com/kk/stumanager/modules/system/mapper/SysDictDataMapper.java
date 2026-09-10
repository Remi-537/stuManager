package com.kk.stumanager.modules.system.mapper;

import com.kk.stumanager.modules.system.dto.SysDictDataQuery;
import com.kk.stumanager.modules.system.entity.SysDictData;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 字典数据数据访问层（Mapper）。
 *
 * SQL 全部在 resources/mapper/system/SysDictDataMapper.xml。
 */
@Mapper
public interface SysDictDataMapper {

    /** 统计某类型下的数据条数（删除类型前的安全检查：有数据禁止删） */
    int countByCode(String dictCode);

    /** 分页查询（dictCode 精确过滤 + keyword 模糊 label/value） */
    List<SysDictData> findByQuery(SysDictDataQuery query);

    /** 同条件统计总数 */
    long findCountByQuery(SysDictDataQuery query);

    /** 按主键查询 */
    SysDictData findById(Long id);

    /** 按 编码+值 查询：同一类型下"值唯一"的查重依据 */
    SysDictData findByCodeAndValue(@Param("dictCode") String dictCode, @Param("dictValue") String dictValue);

    /** 新增（useGeneratedKeys 回填 id） */
    int insert(SysDictData data);

    /** 编辑（dictCode/dictValue 是业务引用键，SET 不含它们） */
    int update(SysDictData data);

    /** 删除 */
    int deleteById(Long id);

    /** 下拉接口专用：按编码取启用数据，sort 升序（options 接口数据源） */
    List<SysDictData> findByDictCode(String dictCode);
}