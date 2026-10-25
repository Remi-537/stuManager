package com.kk.stumanager.modules.assess.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.assess.dto.AssessScoreQuery;
import com.kk.stumanager.modules.assess.service.AssessService;
import com.kk.stumanager.modules.assess.vo.AssessScorePageVO;
import com.kk.stumanager.modules.assess.vo.AssessScoreVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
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
     * 按当前学年已到账 PU 与官方五维口径即时计算；数据范围：admin 全量、
     * 院长/书记本院、辅导员本班、学生本人。
     *
     * @param query 学生关键字、学院/班级筛选与分页参数
     * @return 统一返回体，data 为学年口径、汇总与成绩行
     */
    @SaCheckPermission("assess:result:list")
    @GetMapping("/score/page")
    public Result<AssessScorePageVO> scorePage(@ModelAttribute AssessScoreQuery query,
                                               HttpServletRequest request) {
        log.info("用户[{}] 请求[综测成绩分页 keyword={} college={} class={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getKeyword(),
                query.getFilterCollegeId(), query.getFilterClassId(), IPUtils.getClientIp(request));
        return Result.success(assessService.scorePage(query));
    }

    /**
     * 查询本人实时综测成绩
     *
     * 返回本人五维得分、班级/学院排名与 PU 类别构成；无学生档案时 data 为 null。
     *
     * @return 统一返回体，data 为本人成绩
     */
    @SaCheckPermission("assess:result:list")
    @GetMapping("/score/me")
    public Result<AssessScoreVO> myScore(HttpServletRequest request) {
        log.info("用户[{}] 请求[本人综测成绩], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(assessService.myScore());
    }
}
