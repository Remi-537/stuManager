package com.kk.stumanager.modules.activity.service;

import com.kk.stumanager.modules.activity.dto.PuIssueRequest;
import com.kk.stumanager.modules.activity.vo.PuMyVO;
import com.kk.stumanager.modules.activity.vo.PuPendingVO;

import java.util.List;

/**
 * 活动 PU 发放服务（第 60 课）。
 *
 * 【本模块最重要的口径】签到/签退**不等于**到账。P0 阶段的默认设计是"签到即到账"，
 * 后来按用户要求改成"**主办组织管理员确认发放后才到账**"，理由是：
 * 签到只是"人到场"的证据，给不给分、给多少是组织的事；确认环节同时也是最后一道复核
 * （能拦住冒名签到、活动未实际开展等情况）。
 *
 * 因此这里有三个动作：看名单（pendingList）、发放（issue / issueAll）、纠错（revoke）。
 */
public interface ActivityPuService {

    /**
     * 待发放名单：本活动**已签到/已签退**的学生 + 所选档位 + 分值 + 发放状态 + 可发放判定。
     *
     * <p>名单以报名行为驱动（不是以流水驱动）："签到了但还没签退"的学生没有流水却必须出现，
     * 否则组织者会以为漏了人。
     *
     * @param activityId 活动 ID（需过活动管理闸）
     */
    List<PuPendingVO> pendingList(Long activityId);

    /**
     * 多选发放（body: signupIds[]）。
     *
     * @return 实际发放人数；一个都没发出去时抛 400（附原因，别静默成功）
     */
    int issue(Long activityId, PuIssueRequest dto);

    /**
     * 一键发放本活动**全部符合条件**的待发放流水。
     *
     * @return 实际发放人数
     */
    int issueAll(Long activityId, String remark);

    /**
     * 撤销单笔已发放的 PU：插一条**负值冲正**留痕，原记录置"已撤销"。
     *
     * <p>不物理删除的理由：PU 是评奖依据，删掉就查不出"这笔分去哪了"。
     *
     * @param ledgerId 流水 ID
     * @param remark   撤销原因（建议填写，写入冲正行备注）
     */
    void revoke(Long ledgerId, String remark);

    /**
     * 我的 PU 汇总（学生本人）。
     *
     * @param academicYear 学年（可空 = 当前学年，口径 9/1 起算）
     */
    PuMyVO mySummary(String academicYear);

    /**
     * 指定学生的 PU 汇总（教师复核/评奖用；可见性由学生范围闸控制）。
     *
     * @param studentId    学生档案 ID
     * @param academicYear 学年（可空 = 当前学年）
     */
    PuMyVO studentSummary(Long studentId, String academicYear);

    /**
     * 指定学生指定学年的已到账 PU 合计（跨模块资格校验入口：评奖 PU 门槛）。
     *
     * @param studentId    学生档案 ID
     * @param academicYear 学年（如 2026-2027；可空 = 当前学年）
     * @return 已到账合计（status=1）；无流水返回 0
     */
    java.math.BigDecimal issuedPu(Long studentId, String academicYear);

    /** 指定学生指定学年的待发放 PU 合计（不计入评奖资格，仅用于提示）。 */
    java.math.BigDecimal pendingPu(Long studentId, String academicYear);
}
