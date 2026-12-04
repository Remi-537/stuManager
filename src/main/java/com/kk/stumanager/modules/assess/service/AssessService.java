package com.kk.stumanager.modules.assess.service;

import com.kk.stumanager.modules.assess.dto.AssessScoreQuery;
import com.kk.stumanager.modules.assess.dto.AssessCultureScoreSaveDTO;
import com.kk.stumanager.modules.assess.vo.AssessScorePageVO;
import com.kk.stumanager.modules.assess.vo.AssessScoreVO;

import java.util.List;

/**
 * 综合素质测评业务接口（实时五维计分）。
 *
 * 不依赖测评方案或结果快照：
 * 每次查询按所选学年已生效截图 PU 与人工录入的最终 B 成绩计算得分与排名。
 */
public interface AssessService {

    /**
     * 实时综测成绩分页。
     *
     * @param query 关键字 / 学院 / 班级 / 学年（all=全部学年）/ 分页；数据范围由 Service 按登录角色填充
     * @return 学年口径 + 筛选范围内汇总 + 分学年汇总 + 当前页成绩行
     */
    AssessScorePageVO scorePage(AssessScoreQuery query);

    /** 录入或修改最终 B 成绩，权限与数据范围在后端复核。 */
    void saveCultureScore(AssessCultureScoreSaveDTO dto);

    /** 学生本人某学年实时综测成绩（含班排/院排与五维 PU 构成）；无学生档案时返回 null。 */
    AssessScoreVO myScore(String academicYear);

    /** 学生本人全部学年成绩（每年一条，按学年倒序）；不跨学年求和。 */
    List<AssessScoreVO> myHistory();

    /**
     * 指定学生指定学年的综测成绩（跨模块资格校验入口：评奖按奖项学年取排名）。
     *
     * @param studentId    学生档案 ID
     * @param academicYear 学年（可空 = 当前学年）
     * @return 成绩；学生不存在或无班级时返回 null
     */
    AssessScoreVO scoreOf(Long studentId, String academicYear);
}
