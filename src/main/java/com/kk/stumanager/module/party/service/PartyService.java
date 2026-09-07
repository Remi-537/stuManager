package com.kk.stumanager.module.party.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.module.party.dto.PartyAdvanceCreate;
import com.kk.stumanager.module.party.dto.PartyProfileCreate;
import com.kk.stumanager.module.party.dto.PartyProfileQuery;
import com.kk.stumanager.module.party.vo.PartyProfileVO;

/**
 * 党团业务接口（第 17 课）。
 * 接口 = 能力契约：Controller 只认这里；Impl 负责兑现。
 */
public interface PartyService {

    /** 建档（党团员档案 + 流程第 1 阶段行，同事务双写），返回档案 ID */
    Long createProfile(PartyProfileCreate dto);

    /** 推进入党流程：完成当前阶段行 → 进入下一阶段（第 5 阶段完成联动档案为正式党员） */
    void advance(Long profileId, PartyAdvanceCreate dto);

    /** 档案分页（admin 全部 / 书记本院 / 辅导员本班 / 学生本人） */
    PageResult<PartyProfileVO> profilePage(PartyProfileQuery query);
}
