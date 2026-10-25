package com.kk.stumanager.modules.award.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.award.dto.AwardApplicationCreate;
import com.kk.stumanager.modules.award.dto.AwardApplicationQuery;
import com.kk.stumanager.modules.award.dto.AwardItemCreate;
import com.kk.stumanager.modules.award.dto.AwardItemQuery;
import com.kk.stumanager.modules.award.dto.AwardReviewCreate;
import com.kk.stumanager.modules.award.service.AwardService;
import com.kk.stumanager.modules.award.vo.AwardApplicationVO;
import com.kk.stumanager.modules.award.vo.AwardEligibilityVO;
import com.kk.stumanager.modules.award.vo.AwardItemVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 评奖评优（院级、两级审核）。 */
@Slf4j
@Validated
@RestController
@RequestMapping("/award")
public class AwardController {

    private final AwardService awardService;

    public AwardController(AwardService awardService) {
        this.awardService = awardService;
    }

    /**
     * 奖项分页
     *
     * @param query 关键字、学年、状态与分页；数据范围由 Service 按登录角色收口
     * @return 奖项分页
     */
    @SaCheckPermission("award:item:list")
    @GetMapping("/item/page")
    public Result<PageResult<AwardItemVO>> itemPage(@ModelAttribute AwardItemQuery query,
                                                    HttpServletRequest request) {
        log.info("用户[{}] 请求[奖项分页 year={} status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getAcademicYear(), query.getStatus(),
                IPUtils.getClientIp(request));
        return Result.success(awardService.itemPage(query));
    }

    /**
     * 新建奖项（草稿）
     *
     * @param dto 奖项配置（含 6 条资格线）
     * @return 新奖项 ID
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "新建奖项")
    @PostMapping("/item")
    public Result<Long> createItem(@RequestBody @Valid AwardItemCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新建奖项 {}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getItemName(), IPUtils.getClientIp(request));
        return Result.success(awardService.createItem(dto));
    }

    /**
     * 编辑奖项（仅草稿）
     *
     * @param id  奖项 ID
     * @param dto 同新建
     * @return 统一返回体
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "编辑奖项")
    @PutMapping("/item/{id}")
    public Result<Void> updateItem(@PathVariable @Min(1) Long id,
                                   @RequestBody @Valid AwardItemCreate dto,
                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑奖项 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.updateItem(id, dto);
        return Result.success();
    }

    /** 发布奖项：草稿 → 申报中。 */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "发布奖项")
    @PutMapping("/item/{id}/publish")
    public Result<Void> publish(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[发布奖项 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.publishItem(id);
        return Result.success();
    }

    /** 开始审核：申报中 → 审核中。 */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "开始审核")
    @PutMapping("/item/{id}/start-review")
    public Result<Void> startReview(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[开始审核 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.startReview(id);
        return Result.success();
    }

    /** 结束奖项：审核中 → 已结束。 */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "结束奖项")
    @PutMapping("/item/{id}/finish")
    public Result<Void> finish(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[结束奖项 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.finishItem(id);
        return Result.success();
    }

    /** 取消奖项：任意非终态 → 已取消。 */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "取消奖项")
    @PutMapping("/item/{id}/cancel")
    public Result<Void> cancel(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[取消奖项 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.cancelItem(id);
        return Result.success();
    }

    /** 删除奖项（仅草稿，软删）。 */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "删除奖项")
    @DeleteMapping("/item/{id}")
    public Result<Void> delete(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除奖项 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.deleteItem(id);
        return Result.success();
    }

    /**
     * 学生可申报奖项
     *
     * @return 本院申报中的奖项 + 资格摘要 + 本人报名状态
     */
    @SaCheckPermission("award:apply:add")
    @GetMapping("/eligible/list")
    public Result<List<AwardItemVO>> eligibleList(HttpServletRequest request) {
        log.info("用户[{}] 请求[可申报奖项], IP地址为 {}", StpUtil.getLoginIdAsString(),
                IPUtils.getClientIp(request));
        return Result.success(awardService.eligibleList());
    }

    /**
     * 单奖项资格自检
     *
     * @param itemId 奖项 ID
     * @return 逐条资格线（✔/✘ + 实际值/要求）
     */
    @SaCheckPermission("award:apply:add")
    @GetMapping("/eligibility")
    public Result<AwardEligibilityVO> eligibility(@RequestParam @Min(1) Long itemId,
                                                  HttpServletRequest request) {
        log.info("用户[{}] 请求[资格自检 itemId={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                itemId, IPUtils.getClientIp(request));
        return Result.success(awardService.eligibility(itemId));
    }

    /**
     * 学生报名（驳回后可重提）
     *
     * @param dto 奖项 ID + 申请理由
     * @return 报名记录 ID
     */
    @SaCheckPermission("award:apply:add")
    @OperationLog(module = "评奖评优", action = "报名")
    @PostMapping("/application")
    public Result<Long> apply(@RequestBody @Valid AwardApplicationCreate dto,
                              HttpServletRequest request) {
        log.info("用户[{}] 请求[评奖报名 itemId={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                dto.getItemId(), IPUtils.getClientIp(request));
        return Result.success(awardService.apply(dto));
    }

    /**
     * 我的申请分页
     *
     * @param query 状态/关键字/分页
     * @return 本人申请
     */
    @SaCheckPermission("award:my:list")
    @GetMapping("/my/page")
    public Result<PageResult<AwardApplicationVO>> myPage(@ModelAttribute AwardApplicationQuery query,
                                                         HttpServletRequest request) {
        log.info("用户[{}] 请求[我的评奖 status={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                query.getStatus(), IPUtils.getClientIp(request));
        return Result.success(awardService.myPage(query));
    }

    /**
     * 教师审核列表
     *
     * @param query 奖项/状态/关键字/分页
     * @return 数据范围内的报名记录
     */
    @SaCheckPermission("award:item:list")
    @GetMapping("/application/page")
    public Result<PageResult<AwardApplicationVO>> applicationPage(
            @ModelAttribute AwardApplicationQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[评奖审核列表 itemId={} status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getItemId(), query.getStatus(),
                IPUtils.getClientIp(request));
        return Result.success(awardService.applicationPage(query));
    }

    /**
     * 报名详情
     *
     * @param id 报名记录 ID
     * @return 报名详情（含快照）
     */
    @SaCheckPermission("award:item:list")
    @GetMapping("/application/{id}")
    public Result<AwardApplicationVO> applicationDetail(@PathVariable @Min(1) Long id,
                                                        HttpServletRequest request) {
        log.info("用户[{}] 请求[评奖报名详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                id, IPUtils.getClientIp(request));
        return Result.success(awardService.applicationDetail(id));
    }

    /**
     * 审核报名
     *
     * 待一审走 award:review:level1（辅导员）；待二审走 award:review:level2（权限点可自行配置）。
     *
     * @param dto 报名 ID + 结论 + 意见
     * @return 统一返回体
     */
    @SaCheckPermission("award:item:list")
    @OperationLog(module = "评奖评优", action = "审核报名")
    @PostMapping("/review")
    public Result<Void> review(@RequestBody @Valid AwardReviewCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[评奖审核 applicationId={} result={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getApplicationId(), dto.getResult(),
                IPUtils.getClientIp(request));
        awardService.review(dto);
        return Result.success();
    }

    /**
     * 某奖项已通过人数（名额提示）
     *
     * @param itemId 奖项 ID
     * @return 已通过人数
     */
    @SaCheckPermission("award:item:list")
    @GetMapping("/approved-count")
    public Result<Integer> approvedCount(@RequestParam @Min(1) Long itemId,
                                         HttpServletRequest request) {
        log.info("用户[{}] 请求[奖项已通过人数 itemId={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                itemId, IPUtils.getClientIp(request));
        return Result.success(awardService.approvedCount(itemId));
    }
}
