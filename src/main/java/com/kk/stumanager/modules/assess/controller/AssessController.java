package com.kk.stumanager.modules.assess.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.assess.dto.AssessScoreQuery;
import com.kk.stumanager.modules.assess.dto.AssessCultureScoreSaveDTO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.kk.stumanager.modules.assess.service.AssessService;
import com.kk.stumanager.modules.assess.vo.AssessScorePageVO;
import com.kk.stumanager.modules.assess.vo.AssessScoreVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 综合素质测评（实时五维成绩）。 */
@Slf4j
@Validated
@RestController
@RequestMapping("/assess")
public class AssessController {

    private final AssessService assessService;

    public AssessController(AssessService assessService) {
        this.assessService = assessService;
    }

    /**
     * 分页查询实时综测成绩
     *
     * 按所选学年（缺省当前学年；all=全部学年）已到账 PU 与官方五维口径即时计算；
     * 数据范围：admin 全量、院长/书记本院、辅导员本班、学生本人。
     *
     * @param query 学生关键字、学院/班级筛选、学年与分页参数
     * @return 统一返回体，data 为学年口径、汇总与成绩行
     */
    @SaCheckPermission("assess:result:list")
    @GetMapping("/score/page")
    public Result<AssessScorePageVO> scorePage(@ModelAttribute AssessScoreQuery query,
                                               HttpServletRequest request) {
        log.info("用户[{}] 请求[综测成绩分页 keyword={} year={} college={} class={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getKeyword(), query.getAcademicYear(),
                query.getFilterCollegeId(), query.getFilterClassId(), IPUtils.getClientIp(request));
        return Result.success(assessService.scorePage(query));
    }

    /** 保存最终 B 成绩，既有查询实时重新计算总分与排名。 */
    @SaCheckPermission("assess:culture:edit")
    @OperationLog(module = "综合素质测评", action = "录入B维度成绩")
    @PutMapping("/culture-score")
    public Result<Void> saveCultureScore(@Valid @RequestBody AssessCultureScoreSaveDTO dto) {
        assessService.saveCultureScore(dto);
        return Result.success();
    }

    /**
     * 查询本人某学年实时综测成绩
     *
     * 返回本人五维得分、班级/学院排名与 PU 类别构成；无学生档案时 data 为 null。
     *
     * @param academicYear 学年（可空 = 当前学年；如 2026-2027）
     * @return 统一返回体，data 为本人成绩
     */
    @SaCheckPermission("assess:result:list")
    @GetMapping("/score/me")
    public Result<AssessScoreVO> myScore(@RequestParam(required = false) String academicYear,
                                         HttpServletRequest request) {
        log.info("用户[{}] 请求[本人综测成绩 year={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), academicYear, IPUtils.getClientIp(request));
        return Result.success(assessService.myScore(academicYear));
    }

    /**
     * 查询本人全部学年综测成绩
     *
     * 每年一条（总分、班排、院排、PU 合计），按学年倒序；不跨学年求和。
     *
     * @return 统一返回体，data 为学年成绩列表
     */
    @SaCheckPermission("assess:result:list")
    @GetMapping("/score/me/history")
    public Result<java.util.List<AssessScoreVO>> myHistory(HttpServletRequest request) {
        log.info("用户[{}] 请求[本人综测历年成绩], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(assessService.myHistory());
    }
}
