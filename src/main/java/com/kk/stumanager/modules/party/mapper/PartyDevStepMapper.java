package com.kk.stumanager.modules.party.mapper;

import com.kk.stumanager.modules.party.entity.PartyDevStep;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 发展步骤字典数据访问层（手写 SQL）。SQL 在 resources/mapper/party/PartyDevStepMapper.xml。
 * 字典表全局共享（39 步），读多写零——业务侧只做校验查询。
 */
@Mapper
public interface PartyDevStepMapper {

    /** 全部未删步骤（stage+sort_order 升序；发展矩阵与步骤下拉共用） */
    List<PartyDevStep> findAllNotDeleted();

    /** 按 ID 查未删步骤（材料登记的存在性闸：查不到 = 步骤不存在 → 404） */
    PartyDevStep findById(@Param("id") Integer id);

    /** 不限删除状态按 ID 查（打回联动要从材料反查所属阶段，软删步骤也得认） */
    PartyDevStep findByIdAny(@Param("id") Integer id);
}
