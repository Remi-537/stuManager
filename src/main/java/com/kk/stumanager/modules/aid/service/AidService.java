package com.kk.stumanager.modules.aid.service;

import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.modules.aid.dto.AidApplicationCreate;
import com.kk.stumanager.modules.aid.dto.AidApplicationQuery;
import com.kk.stumanager.modules.aid.dto.AidDifficultyApplyCreate;
import com.kk.stumanager.modules.aid.dto.AidDifficultyApplyQuery;
import com.kk.stumanager.modules.aid.dto.AidFundItemCreate;
import com.kk.stumanager.modules.aid.dto.AidFundItemQuery;
import com.kk.stumanager.modules.aid.dto.AidReviewCreate;
import com.kk.stumanager.modules.aid.vo.AidApplicationVO;
import com.kk.stumanager.modules.aid.vo.AidDifficultyApplyVO;
import com.kk.stumanager.modules.aid.vo.AidFundItemVO;
import com.kk.stumanager.modules.aid.entity.AidFundItem;

/**
 * 资助工作业务接口（第 16 课）。
 * 接口 = 模块的"能力契约"：方法名只说做什么，不说怎么做——Controller 只认这里。
 */
public interface AidService {

    // ===== 资助项目（管理员） =====

    PageResult<AidFundItemVO> fundPage(AidFundItemQuery query);

    Long createFundItem(AidFundItemCreate dto);

    void updateFundItem(Long id, AidFundItemCreate dto);

    void deleteFundItem(Long id);

    void publishFundItem(Long id);

    void startReview(Long id);

    void finishFundItem(Long id);

    // ===== 困难认定（学生申请 / 教师评审） =====

    Long applyDifficulty(AidDifficultyApplyCreate dto);

    PageResult<AidDifficultyApplyVO> difficultyPage(AidDifficultyApplyQuery query);

    // ===== 资助申请（学生申请 / 教师评审） =====

    Long applyAid(AidApplicationCreate dto);

    PageResult<AidApplicationVO> aidPage(AidApplicationQuery query);

    // ===== 评审（两条业务共用） =====

    void review(AidReviewCreate dto);

    // ===== 跨模块能力（第 25 课为 award 开放） =====

    /**
     * 学生最近一次"已认定"的困难等级（跨模块资格校验入口：award 评励志奖学金时查困难认定）。
     *
     * @return 困难等级字典值（如 "A" / "B" / "C"）；null = 从未通过困难认定
     */
    String findApprovedDifficultyLevel(Long studentId);

    /** 回收站分页（管理员）：查询已软删（deleted=1）的资助项目记录 */
    PageResult<AidFundItem> recycleAidFundItemPage(int pageNum, int pageSize);

    /** 从回收站恢复（管理员）：deleted=1 → 0；记录不存在或未被删除抛 404 */
    void restoreAidFundItem(Long id);

}