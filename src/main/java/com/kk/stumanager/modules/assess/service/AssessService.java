package com.kk.stumanager.modules.assess.service;

import com.kk.stumanager.modules.assess.dto.AssessScoreQuery;
import com.kk.stumanager.modules.assess.vo.AssessScorePageVO;
import com.kk.stumanager.modules.assess.vo.AssessScoreVO;

/**
 * 综合素质测评业务接口（实时五维计分）。
 *
 * 不再依赖测评方案、人工评分或结果快照：
 * 每次查询按当前学年已到账的活动 PU 即时计算得分与排名。
 */
public interface AssessService {

    /**
     * 实时综测成绩分页。
     *
     * @param query 关键字 / 学院 / 班级 / 分页；数据范围由 Service 按登录角色填充
     * @return 当前学年口径 + 筛选范围内汇总 + 当前页成绩行
     */
    AssessScorePageVO scorePage(AssessScoreQuery query);

    /** 学生本人实时综测成绩（含班排/院排与五维 PU 构成）；无学生档案时返回 null。 */
    AssessScoreVO myScore();
}
