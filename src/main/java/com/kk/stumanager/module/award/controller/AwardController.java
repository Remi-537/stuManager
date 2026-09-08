package com.kk.stumanager.module.award.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.award.dto.AwardApplicationCreate;
import com.kk.stumanager.module.award.dto.AwardApplicationQuery;
import com.kk.stumanager.module.award.dto.AwardItemCreate;
import com.kk.stumanager.module.award.dto.AwardItemQuery;
import com.kk.stumanager.module.award.dto.AwardResultQuery;
import com.kk.stumanager.module.award.dto.AwardReviewCreate;
import com.kk.stumanager.module.award.service.AwardService;
import com.kk.stumanager.module.award.vo.AwardApplicationVO;
import com.kk.stumanager.module.award.vo.AwardItemVO;
import com.kk.stumanager.module.award.vo.AwardResultVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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

/**
 * 评奖评优
 *
 * @module 学工管理系统
 *
 * <p>奖项全生命周期（草稿→申报→学院审核→学校审定→公示→发文）、
 * 申请/推荐（★资格自动校验：跨模块查综测排名/违纪/困难认定）、
 * 两级审核（append-only 留痕）、名额竞争定名单、公示发文。
 * 完整 URL = {context-path}/award/...（dev=/api-dev，prod=/api）。</p>
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/award")
public class AwardController {

    private final AwardService awardService;

    public AwardController(AwardService awardService) {
        this.awardService = awardService;
    }

    // ===== 奖项 =====

    /**
     * 奖项分页（全校发布数据，无数据范围）。
     *
     * 权限要求：需登录且拥有 award:item:list 权限。
     *
     * @apiNote GET /award/item/page?status=1&pageNum=1&pageSize=10（需登录且拥有 award:item:list 权限）
     */
    @SaCheckPermission("award:item:list")
    @GetMapping("/item/page")
    public Result<PageResult<AwardItemVO>> itemPage(@ModelAttribute AwardItemQuery query,
                                                    HttpServletRequest request) {
        log.info("用户[{}] 请求[奖项分页 status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), IPUtils.getClientIp(request));
        return Result.success(awardService.itemPage(query));
    }

    /**
     * 新建/编辑奖项（id null=新建；编辑仅限草稿）。
     *
     * 权限要求：需登录且拥有 award:item:manage 权限（院长/管理员）。
     *
     * @apiNote POST /award/item（需登录且拥有 award:item:manage 权限）
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "保存奖项")
    @PostMapping("/item")
    public Result<Long> itemSave(@RequestBody @Valid AwardItemCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[保存奖项 {}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getItemName(), IPUtils.getClientIp(request));
        return Result.success(awardService.itemSave(dto));
    }

    /**
     * 删除奖项（仅草稿且无申请——引用保护）。
     *
     * 权限要求：需登录且拥有 award:item:manage 权限。
     *
     * @apiNote DELETE /award/item/{id}（需登录且拥有 award:item:manage 权限）
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "删除奖项")
    @DeleteMapping("/item/{id}")
    public Result<Void> itemDelete(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除奖项 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.itemDelete(id);
        return Result.success();
    }

    /**
     * 发布申报（草稿→申报中；校验日期合法，开放学生申请）。
     *
     * 权限要求：需登录且拥有 award:item:manage 权限。
     *
     * @apiNote PUT /award/item/{id}/publish（需登录且拥有 award:item:manage 权限）
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "发布奖项")
    @PutMapping("/item/{id}/publish")
    public Result<Void> itemPublish(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[发布奖项 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.itemPublish(id);
        return Result.success();
    }

    /**
     * 开始学院审核（申报中→学院审核中）。
     *
     * 权限要求：需登录且拥有 award:item:manage 权限。
     *
     * @apiNote PUT /award/item/{id}/college-review（需登录且拥有 award:item:manage 权限）
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "开始学院审核")
    @PutMapping("/item/{id}/college-review")
    public Result<Void> itemStartCollegeReview(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[开始学院审核 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.itemStartCollegeReview(id);
        return Result.success();
    }

    /**
     * 开始学校审定（学院审核中→学校审定中）。
     *
     * 权限要求：需登录且拥有 award:item:manage 权限。
     *
     * @apiNote PUT /award/item/{id}/school-review（需登录且拥有 award:item:manage 权限）
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "开始学校审定")
    @PutMapping("/item/{id}/school-review")
    public Result<Void> itemStartSchoolReview(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[开始学校审定 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.itemStartSchoolReview(id);
        return Result.success();
    }

    /**
     * 定名单并进入公示（学校审定中→公示中；★名额竞争）。
     *
     * 权限要求：需登录且拥有 award:result:publish 权限（院长/书记）。
     *
     * @apiNote PUT /award/item/{id}/publicity（需登录且拥有 award:result:publish 权限）
     */
    @SaCheckPermission("award:result:publish")
    @OperationLog(module = "评奖评优", action = "定名单进入公示")
    @PutMapping("/item/{id}/publicity")
    public Result<Void> itemStartPublicity(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[定名单进入公示 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.itemStartPublicity(id);
        return Result.success();
    }

    /**
     * 发文结束（公示中→已结束；结果生效 + 回填发文号）。
     *
     * 权限要求：需登录且拥有 award:result:publish 权限。
     *
     * @apiNote PUT /award/item/{id}/finish?docNo=校学字〔2026〕8号（需登录且拥有 award:result:publish 权限）
     */
    @SaCheckPermission("award:result:publish")
    @OperationLog(module = "评奖评优", action = "发文结束")
    @PutMapping("/item/{id}/finish")
    public Result<Void> itemFinish(@PathVariable @Min(1) Long id,
                                   @RequestParam @NotBlank(message = "发文号不能为空") String docNo,
                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[发文结束 id={} docNo={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, docNo, IPUtils.getClientIp(request));
        awardService.itemFinish(id, docNo);
        return Result.success();
    }

    /**
     * 取消奖项（申报中/学院审核中/学校审定中→已取消；公示后不可取消）。
     *
     * 权限要求：需登录且拥有 award:item:manage 权限。
     *
     * @apiNote PUT /award/item/{id}/cancel（需登录且拥有 award:item:manage 权限）
     */
    @SaCheckPermission("award:item:manage")
    @OperationLog(module = "评奖评优", action = "取消奖项")
    @PutMapping("/item/{id}/cancel")
    public Result<Void> itemCancel(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[取消奖项 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        awardService.itemCancel(id);
        return Result.success();
    }

    // ===== 申请 / 推荐 =====

    /**
     * 申请/推荐（★资格自动校验：跨模块查综测排名、未解除处分、困难认定）。
     *
     * 权限要求：需登录且拥有 award:apply:add 权限（学生自荐 / 辅导员推荐）。
     *
     * @apiNote POST /award/application（需登录且拥有 award:apply:add 权限）
     */
    @SaCheckPermission("award:apply:add")
    @OperationLog(module = "评奖评优", action = "申请/推荐")
    @PostMapping("/application")
    public Result<Long> apply(@RequestBody @Valid AwardApplicationCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[申请奖项 item={} student={} type={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getItemId(), dto.getStudentId(),
                dto.getApplyType(), IPUtils.getClientIp(request));
        return Result.success(awardService.apply(dto));
    }

    /**
     * 申请分页（数据权限：dean/书记本院、辅导员本班、学生本人）。
     *
     * 权限要求：需登录且拥有 award:item:list 权限。
     *
     * @apiNote GET /award/application/page?itemId=1&status=0&pageNum=1&pageSize=10（需登录且拥有 award:item:list 权限）
     */
    @SaCheckPermission("award:item:list")
    @GetMapping("/application/page")
    public Result<PageResult<AwardApplicationVO>> applicationPage(@ModelAttribute AwardApplicationQuery query,
                                                                  HttpServletRequest request) {
        log.info("用户[{}] 请求[申请分页 item={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getItemId(), IPUtils.getClientIp(request));
        return Result.success(awardService.applicationPage(query));
    }

    // ===== 审核 =====

    /**
     * 审核（学院/学校两级共用；状态机校验 + 审核记录 append-only）。
     *
     * 权限要求：需登录且拥有 award:review:handle 权限（学院级=院长/书记；学校级=管理员）。
     *
     * @apiNote POST /award/review（需登录且拥有 award:review:handle 权限）
     */
    @SaCheckPermission("award:review:handle")
    @OperationLog(module = "评奖评优", action = "审核申请")
    @PostMapping("/review")
    public Result<Void> review(@RequestBody @Valid AwardReviewCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[审核申请 app={} level={} result={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getApplicationId(), dto.getReviewLevel(),
                dto.getResult(), IPUtils.getClientIp(request));
        awardService.review(dto);
        return Result.success();
    }

    // ===== 结果 =====

    /**
     * 结果分页（数据权限：dean/书记本院、辅导员本班、学生本人且仅已公示）。
     *
     * 权限要求：需登录且拥有 award:result:list 权限。
     *
     * @apiNote GET /award/result/page?itemId=1&pageNum=1&pageSize=10（需登录且拥有 award:result:list 权限）
     */
    @SaCheckPermission("award:result:list")
    @GetMapping("/result/page")
    public Result<PageResult<AwardResultVO>> resultPage(@ModelAttribute AwardResultQuery query,
                                                        HttpServletRequest request) {
        log.info("用户[{}] 请求[获奖结果分页 item={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getItemId(), IPUtils.getClientIp(request));
        return Result.success(awardService.resultPage(query));
    }

    /**
     * 开始公示（结果 0→1，奖项级批量；同时写公示起止日期）。
     *
     * 权限要求：需登录且拥有 award:result:publish 权限（院长/书记）。
     *
     * @apiNote PUT /award/result/{itemId}/publicize（需登录且拥有 award:result:publish 权限）
     */
    @SaCheckPermission("award:result:publish")
    @OperationLog(module = "评奖评优", action = "开始公示")
    @PutMapping("/result/{itemId}/publicize")
    public Result<Void> resultPublicize(@PathVariable @Min(1) Long itemId, HttpServletRequest request) {
        log.info("用户[{}] 请求[开始公示 item={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), itemId, IPUtils.getClientIp(request));
        awardService.resultPublicize(itemId);
        return Result.success();
    }
}
