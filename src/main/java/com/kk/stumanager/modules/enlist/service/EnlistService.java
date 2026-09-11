package com.kk.stumanager.modules.enlist.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.enlist.dto.EnlistApplyCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistRecordQuery;
import com.kk.stumanager.modules.enlist.dto.EnlistRejectCreate;
import com.kk.stumanager.modules.enlist.vo.EnlistRecordVO;

/**
 * 征兵入伍业务接口（第 38 课：学生申请型模块）。
 *
 * 数据范围规则：学生本人（登记/我的应征）、辅导员本班（初审）、
 * 书记/院长本院（终审/驳回/入伍）、admin 全量。
 */
public interface EnlistService {

    /** 学生登记应征（本人；一人一年一条在途查重），返回登记 ID */
    Long apply(EnlistApplyCreate dto);

    /** 我的应征分页（学生本人记录，按登记时间倒序） */
    PageResult<EnlistRecordVO> myPage(EnlistRecordQuery query);

    /** 管理列表分页（辅导员本班、书记/院长本院） */
    PageResult<EnlistRecordVO> page(EnlistRecordQuery query);

    /** 辅导员初审（已登记 → 初审通过） */
    void confirm(Long id, String opinion);

    /** 书记/院长终审（初审通过 → 终审通过，站内通知学生） */
    void audit(Long id, String opinion);

    /** 驳回（已登记/初审通过 → 已驳回，站内通知学生） */
    void reject(Long id, EnlistRejectCreate dto);

    /** 标记已入伍（终审通过 → 已入伍，站内通知学生） */
    void complete(Long id);
}