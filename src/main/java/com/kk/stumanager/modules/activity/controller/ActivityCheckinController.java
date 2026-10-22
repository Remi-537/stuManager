package com.kk.stumanager.modules.activity.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.activity.dto.CheckinCodeCreate;
import com.kk.stumanager.modules.activity.dto.CheckinSubmit;
import com.kk.stumanager.modules.activity.dto.RemarkCreate;
import com.kk.stumanager.modules.activity.service.ActivityCheckinService;
import com.kk.stumanager.modules.activity.vo.CheckinCodeVO;
import com.kk.stumanager.modules.activity.vo.CheckinPreviewVO;
import com.kk.stumanager.modules.activity.vo.CheckinResultVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 活动签到 */
// 与 ActivityController 共用 /activity 前缀，但按"签到域"单独成类，避免把既有活动 CRUD 搅在一起。
// 鉴权：生成码要 activity:manage；签到/签退/预览只需登录（身份由 Sa-Token 认定，token 只做路由）。
@Slf4j
@Validated
@RestController
@RequestMapping("/activity")
public class ActivityCheckinController {

    private final ActivityCheckinService activityCheckinService;

    public ActivityCheckinController(ActivityCheckinService activityCheckinService) {
        this.activityCheckinService = activityCheckinService;
    }

    // 权限：需登录且拥有 activity:manage（教师管理岗，或该活动的发布人——club_leader 办活动即发布人）。
    /**
     * 生成签到码
     *
     * @param id   活动 ID（路径参数，≥1）
     * @param dto  可空：`{purpose: 1签到|2签退}`，不传默认签到
     * @param request HTTP 请求（取客户端 IP 记日志）
     * @return data 为 `{token, expireTime, qrContent, qrImageUrl}`；**有效期 10 秒，生成即作废旧码**
     */
    @SaCheckPermission("activity:manage")
    @OperationLog(module = "活动管理", action = "生成签到码")
    @PostMapping("/{id}/checkin-code")
    public Result<CheckinCodeVO> checkinCode(@PathVariable @Min(1) Long id,
                                             @RequestBody(required = false) CheckinCodeCreate dto,
                                             HttpServletRequest request) {
        Integer purpose = dto == null ? 1 : dto.getPurpose();
        log.info("用户[{}] 请求[生成签到码 activityId={} purpose={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, purpose, IPUtils.getClientIp(request));
        return Result.success(activityCheckinService.generateCode(id, purpose));
    }

    // 权限：仅需登录——扫码后先看"这是哪个活动、我能不能签"。
    /**
     * 扫码预览
     *
     * 只读接口：告诉学生"这是哪个活动、我报名了吗、这个身份能拿多少分、这张码是签到还是签退"。
     *
     * @param token 二维码里的随机 token（路径参数）
     * @param request HTTP 请求（取客户端 IP 记日志）
     * @return data 为 `CheckinPreviewVO`；token 过期或已失效 code=400
     */
    @SaCheckLogin
    @GetMapping("/checkin/{token}")
    public Result<CheckinPreviewVO> preview(@PathVariable String token, HttpServletRequest request) {
        log.info("用户[{}] 请求[扫码预览], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(activityCheckinService.preview(token));
    }

    // 权限：仅需登录——身份由 Sa-Token 认定，token 只是"哪个活动"。
    /**
     * 扫码签到
     *
     * 需签退的活动此处**不计分**（签退成功才产生 PU 待发放）；签到成功只产生待发放，
     * 需主办组织管理员确认后才到账。
     *
     * @param dto 入参：`{token}`（二维码里的 ticket）
     * @param request HTTP 请求（取客户端 IP 记日志）
     * @return data 为签到结果（含 PU 待发放说明）；未报名/不在时间窗/重复签到 code=400
     */
    @SaCheckLogin
    @OperationLog(module = "活动管理", action = "扫码签到")
    @PostMapping("/checkin")
    public Result<CheckinResultVO> checkin(@RequestBody @Valid CheckinSubmit dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[扫码签到], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(activityCheckinService.checkin(dto.getToken()));
    }

    // 权限：仅需登录；仅"需签退"的活动可调用（签退成功才产生 PU 待发放）。
    /**
     * 扫码签退
     *
     * @param dto 入参：`{token}`（签退码里的 ticket；拿签到码来调会 400）
     * @param request HTTP 请求（取客户端 IP 记日志）
     * @return data 为签退结果（含 PU 待发放说明）；活动未开签退/未签到先签退 code=400
     */
    @SaCheckLogin
    @OperationLog(module = "活动管理", action = "扫码签退")
    @PostMapping("/checkout")
    public Result<CheckinResultVO> checkout(@RequestBody @Valid CheckinSubmit dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[扫码签退], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(activityCheckinService.checkout(dto.getToken()));
    }

    // 权限：需登录且拥有 activity:manage（教师管理岗 / 该活动发布人，club_leader 限本组织）。
    /**
     * 教师补签
     *
     * 用于"学生到场了但没扫上码"：**不校验签到时间窗**（否则这功能永远用不上），
     * 但方式字段写 2 留痕，事后审计能区分"扫码给的"和"人给的"。
     *
     * @param id       活动 ID（报名行必须属于该活动，防张冠李戴）
     * @param signupId 报名记录 ID（路径参数，≥1）
     * @param dto      可空：`{remark: "补签原因"}`
     * @param request  HTTP 请求（取客户端 IP 记日志）
     * @return 统一返回体；报名不存在/越权 code=404；当前状态不允许补签 code=400
     */
    @SaCheckPermission("activity:manage")
    @OperationLog(module = "活动管理", action = "教师补签")
    @PutMapping("/{id}/signups/{signupId}/checkin")
    public Result<Void> manualCheckin(@PathVariable @Min(1) Long id,
                                      @PathVariable @Min(1) Long signupId,
                                      @RequestBody(required = false) RemarkCreate dto,
                                      HttpServletRequest request) {
        String remark = dto == null ? null : dto.getRemark();
        log.info("用户[{}] 请求[教师补签 activityId={} signupId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, signupId, IPUtils.getClientIp(request));
        activityCheckinService.manualCheckin(id, signupId, remark);
        return Result.success();
    }

    // 权限：需登录且拥有 activity:manage。
    /**
     * 教师补签退
     *
     * 需签退的活动：补签退成功才会产生 PU 待发放（只补签到不计分）。
     *
     * @param id       活动 ID
     * @param signupId 报名记录 ID（路径参数，≥1）
     * @param dto      可空：`{remark: "补签原因"}`
     * @param request  HTTP 请求（取客户端 IP 记日志）
     * @return 统一返回体；活动未开签退或学生尚未签到时 code=400
     */
    @SaCheckPermission("activity:manage")
    @OperationLog(module = "活动管理", action = "教师补签退")
    @PutMapping("/{id}/signups/{signupId}/checkout")
    public Result<Void> manualCheckout(@PathVariable @Min(1) Long id,
                                       @PathVariable @Min(1) Long signupId,
                                       @RequestBody(required = false) RemarkCreate dto,
                                       HttpServletRequest request) {
        String remark = dto == null ? null : dto.getRemark();
        log.info("用户[{}] 请求[教师补签退 activityId={} signupId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, signupId, IPUtils.getClientIp(request));
        activityCheckinService.manualCheckout(id, signupId, remark);
        return Result.success();
    }
}
