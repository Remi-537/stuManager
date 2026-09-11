package com.kk.stumanager.modules.enlist.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.enlist.dto.EnlistApplyCreate;
import com.kk.stumanager.modules.enlist.dto.EnlistRecordQuery;
import com.kk.stumanager.modules.enlist.dto.EnlistRejectCreate;
import com.kk.stumanager.modules.enlist.service.EnlistService;
import com.kk.stumanager.modules.enlist.vo.EnlistRecordVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 征兵入伍 */
@Slf4j
@Validated
@RestController
@RequestMapping("/enlist")
public class EnlistController {

    private final EnlistService enlistService;

    public EnlistController(EnlistService enlistService) {
        this.enlistService = enlistService;
    }

    // 权限：需登录且拥有 enlist:apply 权限（学生本人登记）。
    /**
     * 登记应征
     *
     * 学生本人登记；一人一年一条在途记录，驳回后可重新登记（产生新记录）。
     *
     * @param dto 登记入参（JSON 请求体，必填）：applyYear 应征年份（必填，yyyy）、
     *            branch 军种意向 1陆军 2海军 3空军 4火箭军 5武警 6其他（必填）、
     *            contactPhone 联系电话（可空）、remark 备注（可空，≤500 字）
     * @return 统一返回体，data 为新登记 ID（Long）；无学生档案 code=400；
     *         当年已有在途记录 code=400
     */
    @SaCheckPermission("enlist:apply")
    @OperationLog(module = "征兵入伍", action = "登记应征")
    @PostMapping
    public Result<Long> apply(@RequestBody @Valid EnlistApplyCreate dto,
                              HttpServletRequest request) {
        log.info("用户[{}] 请求[登记应征 year={} branch={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getApplyYear(), dto.getBranch(),
                IPUtils.getClientIp(request));
        return Result.success(enlistService.apply(dto));
    }

    // 权限：需登录且拥有 enlist:apply 权限（学生本人）。
    /**
     * 分页查询我的应征
     *
     * 仅返回登录学生本人的登记记录，按登记时间倒序。
     *
     * @param query 查询条件（URL 查询串，全部可空）：applyYear 应征年份、branch 军种意向、
     *              status 状态 0已登记 1初审通过 2终审通过 3已入伍 9已驳回、
     *              pageNum 页码（可空，小于 1 时按 1 处理）、pageSize 每页条数（可空，默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 EnlistRecordVO（含状态/军种文案）
     */
    @SaCheckPermission("enlist:apply")
    @GetMapping("/my/page")
    public Result<PageResult<EnlistRecordVO>> myPage(@ModelAttribute EnlistRecordQuery query,
                                                     HttpServletRequest request) {
        log.info("用户[{}] 请求[我的应征分页], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(enlistService.myPage(query));
    }

    // 权限：需登录且拥有 enlist:record:list 权限。
    /**
     * 分页查询应征记录
     *
     * 数据范围：院长/书记本院、辅导员本班。
     *
     * @param query 查询条件（URL 查询串，全部可空）：applyYear 应征年份、branch 军种意向、
     *              status 状态 0已登记 1初审通过 2终审通过 3已入伍 9已驳回、
     *              keyword 学生姓名/学号模糊、filterCollegeId 学院筛选、filterClassId 班级筛选、
     *              pageNum 页码（可空，小于 1 时按 1 处理）、pageSize 每页条数（可空，默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 EnlistRecordVO（含审核人与文案）
     */
    @SaCheckPermission("enlist:record:list")
    @GetMapping("/page")
    public Result<PageResult<EnlistRecordVO>> page(@ModelAttribute EnlistRecordQuery query,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[应征记录分页 status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), IPUtils.getClientIp(request));
        return Result.success(enlistService.page(query));
    }

    // 权限：需登录且拥有 enlist:record:confirm 权限（辅导员本班）。
    /**
     * 初审应征登记
     *
     * 已登记 → 初审通过；仅辅导员可操作，且记录须在本班范围内。
     *
     * @param id 登记ID（路径参数，必填，≥1；须为「已登记」状态）
     * @param opinion 初审意见（查询参数，可空，≤500 字）
     * @return 统一返回体（data 恒为 null）；记录不存在 code=404；越权 code=403；
     *         状态不允许 code=400
     */
    @SaCheckPermission("enlist:record:confirm")
    @OperationLog(module = "征兵入伍", action = "初审应征")
    @PutMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable @Min(1) Long id,
                                @RequestParam(required = false) @Size(max = 500, message = "审批意见最长 500 个字符") String opinion,
                                HttpServletRequest request) {
        log.info("用户[{}] 请求[初审应征 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        enlistService.confirm(id, opinion);
        return Result.success();
    }

    // 权限：需登录且拥有 enlist:record:audit 权限（书记/院长本院）。
    /**
     * 终审应征登记
     *
     * 初审通过 → 终审通过，站内通知学生；仅书记/院长可操作，记录须在本院范围内。
     *
     * @param id 登记ID（路径参数，必填，≥1；须为「初审通过」状态）
     * @param opinion 终审意见（查询参数，可空，≤500 字）
     * @return 统一返回体（data 恒为 null）；记录不存在 code=404；越权 code=403；
     *         状态不允许 code=400
     */
    @SaCheckPermission("enlist:record:audit")
    @OperationLog(module = "征兵入伍", action = "终审应征")
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable @Min(1) Long id,
                              @RequestParam(required = false) @Size(max = 500, message = "审批意见最长 500 个字符") String opinion,
                              HttpServletRequest request) {
        log.info("用户[{}] 请求[终审应征 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        enlistService.audit(id, opinion);
        return Result.success();
    }

    // 权限：需登录且拥有 enlist:record:audit 权限（辅导员/书记两级均可驳回本级记录）。
    /**
     * 驳回应征登记
     *
     * 已登记/初审通过 → 已驳回（终态）；必须写明原因并站内通知学生。
     *
     * @param id  登记ID（路径参数，必填，≥1；须为「已登记」或「初审通过」状态）
     * @param dto 驳回入参（JSON 请求体，必填）：rejectReason 驳回原因（必填，≤500 字）
     * @return 统一返回体（data 恒为 null）；记录不存在 code=404；越权 code=403；
     *         状态不允许 code=400
     */
    @SaCheckPermission("enlist:record:audit")
    @OperationLog(module = "征兵入伍", action = "驳回应征")
    @PutMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable @Min(1) Long id,
                               @RequestBody @Valid EnlistRejectCreate dto,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[驳回应征 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        enlistService.reject(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 enlist:record:complete 权限（书记/院长）。
    /**
     * 标记已入伍
     *
     * 终审通过 → 已入伍，站内通知学生。
     *
     * @param id 登记ID（路径参数，必填，≥1；须为「终审通过」状态）
     * @return 统一返回体（data 恒为 null）；记录不存在 code=404；越权 code=403；
     *         状态不允许 code=400
     */
    @SaCheckPermission("enlist:record:complete")
    @OperationLog(module = "征兵入伍", action = "标记入伍")
    @PutMapping("/{id}/complete")
    public Result<Void> complete(@PathVariable @Min(1) Long id,
                                 HttpServletRequest request) {
        log.info("用户[{}] 请求[标记入伍 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        enlistService.complete(id);
        return Result.success();
    }
}