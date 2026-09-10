package com.kk.stumanager.module.leave.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.leave.dto.LeaveApproveCreate;
import com.kk.stumanager.module.leave.dto.LeaveApplyCreate;
import com.kk.stumanager.module.leave.dto.LeaveApplyQuery;
import com.kk.stumanager.module.leave.service.LeaveApplyService;
import com.kk.stumanager.module.leave.vo.LeaveApplyVO;
import jakarta.servlet.http.HttpServletRequest;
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

/**
 * 请假管理/请假申请
 *
 * @module 学工管理系统
 *
 * <p>学生提交请假申请、查看自己的申请记录；辅导员/书记/管理员审批与销假（阶段 3 第一个业务闭环）。</p>
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/leave")
public class LeaveApplyController {

    private final LeaveApplyService leaveApplyService;

    public LeaveApplyController(LeaveApplyService leaveApplyService) {
        this.leaveApplyService = leaveApplyService;
    }

    /**
     * 提交请假申请
     *
     * 权限要求：需登录且拥有 leave:apply 权限；仅学生可提交（Service 按登录态推导学生档案）。
     *
     * @param dto 申请入参（必填）：leaveType 请假类型（必填，字典 leave_type：sick病假/personal事假/official公假，≤50 字符）；
     *            startTime 开始时间（必填，ISO-8601，如 2026-09-01T08:00:00）；
     *            endTime 结束时间（必填，ISO-8601，须晚于 startTime，否则 code=400）；
     *            reason 请假事由（必填，≤500 字符）
     * @return 统一返回体，data 为新申请 ID；非学生提交时 code=403；结束时间不晚于开始时间、请假类型不在字典 leave_type 中时 code=400
     * @apiNote POST /leave/apply（需登录且拥有 leave:apply 权限）
     */
    @SaCheckPermission("leave:apply")
    @OperationLog(module = "请假管理", action = "提交请假申请")
    @PostMapping("/apply")
    public Result<Long> apply(@RequestBody @Valid LeaveApplyCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[提交请假申请 type={} start={} end={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getLeaveType(), dto.getStartTime(), dto.getEndTime(),
                IPUtils.getClientIp(request));
        return Result.success(leaveApplyService.apply(dto));
    }

    /**
     * 查询我的请假申请（分页）
     *
     * 权限要求：需登录且拥有 leave:apply 权限；数据范围恒为"本人"
     * （Service 从登录态推导，不信任前端参数）。
     *
     * @param pageNum  页码（可空，默认 1；取值 ≥1，<1 时收敛为 1）
     * @param pageSize 每页条数（可空，默认 10；取值 1~100，>100 时收敛为 100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 LeaveApplyVO（含类型文案 leaveTypeText、状态文案 statusText、请假天数 days）
     * @apiNote GET /leave/my/page?pageNum=1&pageSize=10（需登录且拥有 leave:apply 权限）
     */
    @SaCheckPermission("leave:apply")
    @GetMapping("/my/page")
    public Result<PageResult<LeaveApplyVO>> myPage(@RequestParam(defaultValue = "1") @Min(1) int pageNum,
                                                   @RequestParam(defaultValue = "10") @Min(1) int pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[查询我的请假 pageNum={} pageSize={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), pageNum, pageSize, IPUtils.getClientIp(request));
        return Result.success(leaveApplyService.myPage(pageNum, pageSize));
    }

    /**
     * 审批请假申请（一级辅导员/二级书记）
     *
     * 权限要求：需登录且拥有 leave:approve 权限；另有三重业务校验：
     * 状态机（可转移）、级别匹配（一级辅导员/二级书记）、数据范围（本班/本院）。
     * 同意且天数超过 leave.maxDays 阈值时，一级审批转入"待书记审批"。
     *
     * @param id  申请 ID（必填，路径参数，≥1）
     * @param dto 审批入参（必填）：result 审批结果（必填，1同意 0驳回）；opinion 审批意见（可空，驳回时建议填写，≤500 字符）
     * @return 统一返回体（data 恒为 null）；申请不存在 code=404；当前状态不允许审批或状态流转不合法 code=400；审批级别不匹配/越出数据范围 code=403
     * @apiNote POST /leave/approve/{id}（需登录且拥有 leave:approve 权限）
     */
    @SaCheckPermission("leave:approve")
    @OperationLog(module = "请假管理", action = "请假审批")
    @PostMapping("/approve/{id}")
    public Result<Void> approve(@PathVariable @Min(1) Long id,
                                @RequestBody @Valid LeaveApproveCreate dto,
                                HttpServletRequest request) {
        log.info("用户[{}] 请求[审批请假 id={} result={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, dto.getResult(), IPUtils.getClientIp(request));
        leaveApplyService.approve(id, dto);
        return Result.success();
    }

    /**
     * 查询请假审批列表（分页）
     *
     * 权限要求：需登录且拥有 leave:approve 权限。数据范围：dean/书记本院 / 辅导员本班。
     *
     * @param query 查询条件（可空，未传字段不参与过滤）：keyword 学生姓名模糊匹配（可空）；
     *              status 状态筛选（可空，1待辅导员 2待书记，不传=全部）；
     *              filterCollegeId 学院筛选（可空，仅前端筛选用）；filterClassId 班级筛选（可空，仅前端筛选用）；
     *              pageNum 页码（可空，默认 1，取值 ≥1）；pageSize 每页条数（可空，默认 10，取值 1~100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 LeaveApplyVO（含学生姓名/班级/状态文案）；
     *         数据范围限定为 dean/书记本院、辅导员本班，辅导员无班级时返回空页
     * @apiNote GET /leave/approve/page?status=1&pageNum=1&pageSize=10（需登录且拥有 leave:approve 权限）
     */
    @SaCheckPermission("leave:approve")
    @GetMapping("/approve/page")
    public Result<PageResult<LeaveApplyVO>> approvePage(@ModelAttribute LeaveApplyQuery query,
                                                        HttpServletRequest request) {
        log.info("用户[{}] 请求[审批列表 status={} keyword={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), query.getKeyword(), IPUtils.getClientIp(request));
        return Result.success(leaveApplyService.approvePage(query));
    }
}
