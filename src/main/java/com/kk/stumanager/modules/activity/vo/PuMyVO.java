package com.kk.stumanager.modules.activity.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 我的 PU 汇总（第 60 课）。
 *
 * 【口径一：已到账才算数】`totalPu` 只累加 status=1；`pendingPu` 单独给，
 * 并在前端文案里说明"待发放不计入评奖资格" —— 信息透明，别让学生误判系统算错。
 */
@Data
public class PuMyVO {

    /** 学年（如 2026-2027） */
    private String academicYear;

    /** 已到账合计（评奖资格口径） */
    private BigDecimal totalPu;

    /** 待发放合计（不计入评奖资格） */
    private BigDecimal pendingPu;

    /** 已到账笔数 */
    private Integer issuedCount;

    /** 待发放笔数 */
    private Integer pendingCount;

    /** 明细（按发生日期倒序） */
    private List<PuLedgerVO> items;
}
