package com.kk.stumanager.modules.pu.mapper;

import com.kk.stumanager.modules.pu.entity.PuImportCategory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** PU 分类明细数据访问（XML：resources/mapper/pu/PuImportCategoryMapper.xml）。 */
@Mapper
public interface PuImportCategoryMapper {

    int deleteByImportId(@Param("importId") Long importId);

    int insertBatch(@Param("list") List<PuImportCategory> list);

    List<PuImportCategory> findByImportIds(@Param("importIds") List<Long> importIds);
}