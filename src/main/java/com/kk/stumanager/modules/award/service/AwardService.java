package com.kk.stumanager.modules.award.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.award.dto.AwardApplicationCreate;
import com.kk.stumanager.modules.award.dto.AwardApplicationQuery;
import com.kk.stumanager.modules.award.dto.AwardItemCreate;
import com.kk.stumanager.modules.award.dto.AwardItemQuery;
import com.kk.stumanager.modules.award.dto.AwardReviewCreate;
import com.kk.stumanager.modules.award.vo.AwardApplicationVO;
import com.kk.stumanager.modules.award.vo.AwardEligibilityVO;
import com.kk.stumanager.modules.award.vo.AwardItemVO;

import java.util.List;

/** 评奖评优业务接口（院级、两级审核）。 */
public interface AwardService {

    PageResult<AwardItemVO> itemPage(AwardItemQuery query);

    Long createItem(AwardItemCreate dto);

    void updateItem(Long id, AwardItemCreate dto);

    void publishItem(Long id);

    void startReview(Long id);

    void finishItem(Long id);

    void cancelItem(Long id);

    void deleteItem(Long id);

    /** 学生可申报奖项（本院申报中 + 资格自检摘要 + 本人报名状态）。 */
    List<AwardItemVO> eligibleList();

    /** 单奖项资格自检（逐条 + 实际值/要求）。 */
    AwardEligibilityVO eligibility(Long itemId);

    /** 学生报名（驳回后可重提，刷新快照）。 */
    Long apply(AwardApplicationCreate dto);

    /** 学生本人申请列表。 */
    PageResult<AwardApplicationVO> myPage(AwardApplicationQuery query);

    /** 教师审核列表（一级/二级均可，按数据范围收口）。 */
    PageResult<AwardApplicationVO> applicationPage(AwardApplicationQuery query);

    AwardApplicationVO applicationDetail(Long id);

    /** 审核：状态 0 走一级（辅导员），状态 1 走二级（权限点可配置）。 */
    void review(AwardReviewCreate dto);

    /** 某奖项已通过人数（名额提示）。 */
    int approvedCount(Long itemId);
}
