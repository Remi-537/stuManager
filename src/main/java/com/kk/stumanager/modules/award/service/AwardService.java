package com.kk.stumanager.modules.award.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.award.dto.AwardApplicationCreate;
import com.kk.stumanager.modules.award.dto.AwardApplicationQuery;
import com.kk.stumanager.modules.award.dto.AwardItemCreate;
import com.kk.stumanager.modules.award.dto.AwardItemQuery;
import com.kk.stumanager.modules.award.dto.AwardResultQuery;
import com.kk.stumanager.modules.award.dto.AwardReviewCreate;
import com.kk.stumanager.modules.award.vo.AwardApplicationVO;
import com.kk.stumanager.modules.award.vo.AwardItemVO;
import com.kk.stumanager.modules.award.vo.AwardResultVO;

/**
 * 评奖评优业务接口（第 25 课 · 业务规则类模块）。
 * 接口 = 模块的"能力契约"：方法名只说做什么，不说怎么做——Controller 只认这里。
 *
 * 【本课两大亮点】
 *   ① 资格自动校验（apply）：跨模块调 assess 查综测排名、disc 查未解除处分、aid 查困难认定，
 *      任一不满足自动拦截——**跨模块只依赖对方的 Service 接口，不碰对方的表**；
 *   ② 名额竞争（itemStartPublicity）：学校审定通过的人进候选池，
 *      按"综测总分降序 + 先申请优先"取前 quota，落选者状态自动置"未获奖"。
 *
 * 角色分工（第 21/24 课口径）：
 *   admin：系统最高权限，全量兜底；
 *   dean：业务第二高，本院（奖项全生命周期 + 审核）；
 *   secretary：本院审核 + 公示发文；
 *   counselor：本班推荐 + 查结果；
 *   student：自荐 + 查本人结果。
 */
public interface AwardService {

    // ===== 奖项（评优项目）=====

    /** 奖项分页（全校发布数据，无数据范围） */
    PageResult<AwardItemVO> itemPage(AwardItemQuery query);

    /** 新建/编辑奖项（id null=新建；编辑仅限草稿态） */
    Long itemSave(AwardItemCreate dto);

    /** 删除奖项（仅草稿且无申请——引用保护） */
    void itemDelete(Long id);

    /** 发布申报（草稿→申报中；校验日期合法） */
    void itemPublish(Long id);

    /** 开始学院审核（申报中→学院审核中） */
    void itemStartCollegeReview(Long id);

    /** 开始学校审定（学院审核中→学校审定中） */
    void itemStartSchoolReview(Long id);

    /** 定名单并进入公示（学校审定中→公示中；名额竞争 + 生成获奖结果） */
    void itemStartPublicity(Long id);

    /** 发文结束（公示中→已结束；结果生效 + 回填发文号） */
    void itemFinish(Long id, String docNo);

    /** 取消奖项（申报中/学院审核中/学校审定中→已取消；公示后不可取消） */
    void itemCancel(Long id);

    // ===== 申请 / 推荐 =====

    /** 申请/推荐（★资格自动校验：窗口期 + 数据范围 + 跨模块三条线 + 重复申请拦截） */
    Long apply(AwardApplicationCreate dto);

    /** 申请分页（数据范围：dean/书记本院、辅导员本班、学生本人） */
    PageResult<AwardApplicationVO> applicationPage(AwardApplicationQuery query);

    // ===== 审核 =====

    /** 审核（学院/学校两级共用；状态机校验 + 审核记录 append-only） */
    void review(AwardReviewCreate dto);

    // ===== 结果 =====

    /** 结果分页（数据范围：dean/书记本院、辅导员本班、学生本人且仅已公示） */
    PageResult<AwardResultVO> resultPage(AwardResultQuery query);

    /** 开始公示（结果 0→1，奖项级批量；同时写公示起止日期） */
    void resultPublicize(Long itemId);
}
