package com.kk.stumanager.modules.activity.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.activity.dto.PuIssueRequest;
import com.kk.stumanager.modules.activity.dto.RemarkCreate;
import com.kk.stumanager.modules.activity.service.ActivityPuService;
import com.kk.stumanager.modules.activity.vo.PuMyVO;
import com.kk.stumanager.modules.activity.vo.PuPendingVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 活动PU */
// 【最关键的产品口径】签到/签退只产生"待发放"，**必须由主办组织管理员确认后才到账**。
// 因此这里的三个写动作（多选发放 / 一键发放 / 撤销冲正）都是管理动作，
// 而 /pu/my 是学生本人视角、/pu/student/{id} 是教师复核视角。
@Slf4j
@Validated
@RestController
public class ActivityPuController {

    private final ActivityPuService activityPuService;

    public ActivityPuController(ActivityPuService activityPuService) {
        this.activityPuService = activityPuService;
    }

    // 权限：需登录且拥有 activity:manage；数据范围由 Service 复核（教师看本院、club_leader 限本组织）。
    /**
     * 待发放名单
     *
     * 返回本活动**已签到/已签退**的学生：姓名学号班级 + 所选身份档位 + 分值 + 发放状态 +
     * `eligible`（能否发放）与 `reason`（不能发放的原因，如"未签退"）。
     * 判定放在后端：发放不可逆，不让前端凭状态猜。
     *
     * @param id 活动 ID
     * @return `PuPendingVO` 列表；活动不存在/越权 code=404
     */
    @SaCheckPermission("activity:manage")
    @GetMapping("/activity/{id}/pu/pending")
    public Result<List<PuPendingVO>> pending(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[PU 待发放名单 activityId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(activityPuService.pendingList(id));
    }

    // 权限：需登录且拥有 activity:manage。
    /**
     * 多选发放
     *
     * @param id   活动 ID
     * @param dto  入参：signupIds 报名记录 ID 列表（必填，≤500 条）、remark 发放备注（可空）
     * @return data 为实际发放人数；一个都没发出去 code=400（附原因，不静默成功）
     */
    @SaCheckPermission("activity:manage")
    @OperationLog(module = "活动管理", action = "发放PU(多选)")
    @PostMapping("/activity/{id}/pu/issue")
    public Result<Integer> issue(@PathVariable @Min(1) Long id,
                                 @RequestBody @Valid PuIssueRequest dto,
                                 HttpServletRequest request) {
        log.info("用户[{}] 请求[多选发放 PU activityId={} 选中 {} 人], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, dto.getSignupIds().size(), IPUtils.getClientIp(request));
        return Result.success(activityPuService.issue(id, dto));
    }

    // 权限：需登录且拥有 activity:manage。
    /**
     * 一键发放本活动全部符合条件的待发放 PU
     *
     * @param id   活动 ID
     * @param dto  可空：`{remark: "发放备注"}`
     * @param request HTTP 请求（取客户端 IP 记日志）
     * @return data 为实际发放人数；本活动没有待发放记录时 code=400
     */
    @SaCheckPermission("activity:manage")
    @OperationLog(module = "活动管理", action = "一键发放PU")
    @PostMapping("/activity/{id}/pu/issue-all")
    public Result<Integer> issueAll(@PathVariable @Min(1) Long id,
                                    @RequestBody(required = false) RemarkCreate dto,
                                    HttpServletRequest request) {
        String remark = dto == null ? null : dto.getRemark();
        log.info("用户[{}] 请求[一键发放 PU activityId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(activityPuService.issueAll(id, remark));
    }

    // 权限：需登录且拥有 activity:manage（活动来源）；其他来源由 Service 限教师侧兜底。
    /**
     * 撤销单笔已到账 PU（插负值冲正留痕）
     *
     * @param id   流水 ID
     * @param dto  可空：`{remark: "撤销原因"}`
     * @param request HTTP 请求（取客户端 IP 记日志）
     * @return 统一返回体；流水不存在/越权 code=404；非"已到账"状态 code=400
     */
    @SaCheckPermission("activity:manage")
    @OperationLog(module = "活动管理", action = "撤销PU")
    @PostMapping("/pu/ledger/{id}/revoke")
    public Result<Void> revoke(@PathVariable @Min(1) Long id,
                               @RequestBody(required = false) RemarkCreate dto,
                               HttpServletRequest request) {
        String remark = dto == null ? null : dto.getRemark();
        log.info("用户[{}] 请求[撤销 PU 流水 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        activityPuService.revoke(id, remark);
        return Result.success();
    }

    // 权限：仅需登录（身份由登录态认定，非学生一律 403）。
    /**
     * 我的 PU（学生本人）
     *
     * @param academicYear 学年（可空 = 当前学年，9/1 起算，格式 2026-2027）
     * @return `PuMyVO`：totalPu 已到账合计（评奖口径）、pendingPu 待发放合计（不计入资格）、items 明细
     */
    @SaCheckLogin
    @GetMapping("/pu/my")
    public Result<PuMyVO> my(@RequestParam(required = false) String academicYear, HttpServletRequest request) {
        log.info("用户[{}] 请求[我的 PU academicYear={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), academicYear, IPUtils.getClientIp(request));
        return Result.success(activityPuService.mySummary(academicYear));
    }

    // 权限：需登录且拥有 activity:manage（教师复核/评奖用）；可见性由学生范围闸控制（本院/本班）。
    /**
     * 指定学生的 PU 明细
     *
     * @param studentId    学生档案 ID
     * @param academicYear 学年（可空 = 当前学年）
     * @return `PuMyVO`；学生不存在或不在数据范围内 code=404（防 ID 探测）
     */
    @SaCheckPermission("activity:manage")
    @GetMapping("/pu/student/{studentId}")
    public Result<PuMyVO> student(@PathVariable @Min(1) Long studentId,
                                  @RequestParam(required = false) String academicYear,
                                  HttpServletRequest request) {
        log.info("用户[{}] 请求[学生 PU 明细 studentId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), studentId, IPUtils.getClientIp(request));
        return Result.success(activityPuService.studentSummary(studentId, academicYear));
    }
}
