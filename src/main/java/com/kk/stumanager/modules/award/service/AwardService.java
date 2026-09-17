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
import com.kk.stumanager.modules.award.entity.AwardItem;

/**
 * 评奖评优业务接口（第 25 课 · 业务规则类模块）。
 * 接口 = 模块的"能力契约"：方法名只说做什么，不说怎么做——Controller 只认这里。
 *
 * 【本课两大亮点】
 *   ① 资格自动校验（apply）：跨模块调 assess 查综测排名、disc 查未解除处分、aid 查困难认定，
 *      任一不满足自动拦截——**跨模块只依赖对方的 Service 接口，不碰对方的表**；
 *   ② 名额竞争（itemStartPublicity）：审批通过（复审通过，第 44 课项 9 起一次审批即进池）的人
 *      进候选池，按"综测总分降序 + 先申请优先"取前 quota，落选者状态自动置"未获奖"。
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

    /** 奖项分页（第 43 课奖项院级化：admin 全量，其余角色只见本院奖项） */
    PageResult<AwardItemVO> itemPage(AwardItemQuery query);

    /** 新建/编辑奖项（id null=新建；编辑仅限草稿态） */
    Long itemSave(AwardItemCreate dto);

    /** 删除奖项（仅草稿且无申请——引用保护） */
    void itemDelete(Long id);

    /** 发布申报（草稿→申报中；校验日期合法） */
    void itemPublish(Long id);

    /** 开始审核（第 44 课项 9：原"开始学院审核 + 开始学院复审"合并为这一个动作；申报中→学院复审中，历史"学院初审中"的奖项也可经此推进） */
    void itemStartReview(Long id);

    /** 定名单并进入公示（★名额竞争，按综测排名取前 quota；奖项须处于学院复审中(3)） */
    void itemStartPublicity(Long id);

    /** 发文结束（公示中→已结束；结果生效 + 回填发文号） */
    void itemFinish(Long id, String docNo);

    /** 取消奖项（申报中/学院初审中/学院复审中→已取消；公示后不可取消） */
    void itemCancel(Long id);

    // ===== 申请 / 推荐 =====

    /** 申请/推荐（★资格自动校验：窗口期 + 数据范围 + 跨模块三条线 + 重复申请拦截） */
    Long apply(AwardApplicationCreate dto);

    /** 申请分页（数据范围：dean/书记本院、辅导员本班、学生本人） */
    PageResult<AwardApplicationVO> applicationPage(AwardApplicationQuery query);

    // ===== 审核 =====

    /** 审核（第 44 课项 9 单级审核：通过→复审通过(3) 进候选池、驳回→复审驳回(4) 终态；入参 reviewLevel 保留但已无效） */
    void review(AwardReviewCreate dto);

    // ===== 结果 =====

    /** 结果分页（数据范围：dean/书记本院、辅导员本班、学生本人且仅已公示） */
    PageResult<AwardResultVO> resultPage(AwardResultQuery query);

    /** 开始公示（结果 0→1，奖项级批量；同时写公示起止日期） */
    void resultPublicize(Long itemId);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的奖项管理记录 */
    PageResult<AwardItem> recycleAwardItemPage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreAwardItem(Long id);

}