package com.kk.stumanager.modules.party.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.party.dto.PartyAdvanceCreate;
import com.kk.stumanager.modules.party.dto.PartyProfileCreate;
import com.kk.stumanager.modules.party.dto.PartyProfileQuery;
import com.kk.stumanager.modules.party.vo.PartyProfileVO;

import java.util.List;

/**
 * 党团业务接口（第 17 课）。
 * 接口 = 能力契约：Controller 只认这里；Impl 负责兑现。
 */
public interface PartyService {

    /** 建档（党团员档案 + 起始阶段行，同事务双写），返回档案 ID */
    Long createProfile(PartyProfileCreate dto);

    /** 推进入党流程：完成当前阶段行 → 进入下一阶段（第 5 阶段完成联动档案为正式党员） */
    void advance(Long profileId, PartyAdvanceCreate dto);

    /** 档案分页（dean/书记本院 / 辅导员本班 / 学生本人） */
    PageResult<PartyProfileVO> profilePage(PartyProfileQuery query);

    /** 支部下拉选项（已存在的支部名称去重；第 29 课建档时选择支部用） */
    List<String> branchOptions();

    /** 编辑档案（身份/支部/日期/备注；第 29 课整改 17） */
    void updateProfile(Long id, PartyProfileCreate dto);

    /** 软删除档案（第 29 课整改 17） */
    void deleteProfile(Long id);

    /** 彻底删除档案（第 29 课整改 17） */
    void deleteProfileHard(Long id);
}
