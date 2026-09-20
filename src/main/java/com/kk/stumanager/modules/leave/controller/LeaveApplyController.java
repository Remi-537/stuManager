package com.kk.stumanager.modules.leave.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.leave.dto.LeaveApproveCreate;
import com.kk.stumanager.modules.leave.dto.LeaveApplyCreate;
import com.kk.stumanager.modules.leave.dto.LeaveApplyQuery;
import com.kk.stumanager.modules.leave.service.LeaveApplyService;
import com.kk.stumanager.modules.leave.vo.LeaveApplyVO;
import com.kk.stumanager.modules.leave.vo.LeaveApproverVO;
import com.kk.stumanager.modules.leave.vo.LeaveApproveVO;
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

import java.util.List;

/** 请假申请 */
@Slf4j
@Validated
@RestController
@RequestMapping("/leave")
public class LeaveApplyController {

    private final LeaveApplyService leaveApplyService;

    public LeaveApplyController(LeaveApplyService leaveApplyService) {
        this.leaveApplyService = leaveApplyService;
    }

    // 权限：需登录且拥有 leave:apply 权限；仅学生可提交（Service 按登录态推导学生档案）。
    /**
     * 提交请假申请
     *
     * @param dto 申请入参（必填）：leaveType 请假类型（必填，字典：sick病假/personal事假/official公假）；
     *            startTime 开始时间（必填，ISO-8601）；endTime 结束时间（必填，须晚于 startTime）；
     *            reason 请假事由（必填，≤500 字符）
     * @return 统一返回体，data 为新申请 ID；非学生提交时 code=403；结束时间不晚于开始时间、请假类型不在字典中时 code=400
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

    // 权限：需登录且拥有 leave:apply 权限；数据范围恒为"本人" （Service 从登录态推导，不信任前端参数）。
    /**
     * 查询我的请假申请
     *
     * 分页返回本人请假记录。
     *
     * @param pageNum  页码（可空，默认 1；取值 ≥1，<1 时收敛为 1）
     * @param pageSize 每页条数（可空，默认 10；取值 1~100，>100 时收敛为 100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 LeaveApplyVO（含类型文案、状态文案、请假天数）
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

    // 权限：需登录且拥有 leave:apply 权限；数据范围恒为"本人"（Service 从登录态推导，非本人与不存在同返 404）。
    /**
     * 撤回请假申请
     *
     * 学生本人撤回尚未审批完成的申请（待辅导员/待书记），撤回后状态变为"已撤销"。
     *
     * @param id 请假申请 ID（必填，路径参数，取值 ≥1）
     * @return 统一返回体，data 恒为 null；申请不存在或不属于本人 code=404；当前状态不允许撤回、或已被并发处理 code=400
     */
    @SaCheckPermission("leave:apply")
    @OperationLog(module = "请假管理", action = "撤回请假申请")
    @PutMapping("/apply/{id}/withdraw")
    public Result<Void> withdraw(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[撤回请假申请 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        leaveApplyService.withdraw(id);
        return Result.success();
    }

    // 权限：需登录且拥有 leave:approve 权限；另有三重业务校验： 状态机（可转移）、级别匹配（一级辅导员/二级书记）、数据范围（本班/本院）。 同意且天数超过 leave.maxDays 阈值时，一级审批转入"待书记审批"。
    /**
     * 审批请假申请
     *
     * 一级由辅导员审批，二级由书记审批。
     *
     * @param id  申请 ID（必填，路径参数，≥1）
     * @param dto 审批入参（必填）：result 审批结果（必填，1同意 0驳回）；opinion 审批意见（可空，驳回时建议填写，≤500 字符）
     * @return 统一返回体（data 恒为 null）；申请不存在 code=404；当前状态不允许审批或状态流转不合法 code=400；审批级别不匹配/越出数据范围 code=403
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

    // 权限：需登录且拥有 leave:approve 权限。数据范围：dean/书记本院 / 辅导员本班。
    /**
     * 查询请假审批列表
     *
     * 分页返回。
     *
     * @param query 查询条件（可空，未传字段不参与过滤）：keyword 学生姓名模糊匹配；
     *              status 状态筛选（1待辅导员 2待书记，不传=全部）；
     *              filterCollegeId 学院筛选；filterClassId 班级筛选；
     *              pageNum 页码（默认 1）；pageSize 每页条数（默认 10，1~100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 LeaveApplyVO（含学生姓名/班级/状态文案）；
     *         数据范围限定为 dean/书记本院、辅导员本班，辅导员无班级时返回空页
     */
    @SaCheckPermission("leave:approve")
    @GetMapping("/approve/page")
    public Result<PageResult<LeaveApplyVO>> approvePage(@ModelAttribute LeaveApplyQuery query,
                                                        HttpServletRequest request) {
        log.info("用户[{}] 请求[审批列表 status={} keyword={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), query.getKeyword(), IPUtils.getClientIp(request));
        return Result.success(leaveApplyService.approvePage(query));
    }

    // 权限：需登录且拥有 leave:approve 权限。 数据范围与审批列表同口径：dean/书记本院 / 辅导员本班；越权与不存在同返 404（防探测）。
    /**
     * 查询请假审批记录
     *
     * 返回某请假单的审批历史时间线（按审批顺序正序：先辅导员后书记）。
     *
     * @param id 请假申请 ID（必填，路径参数，取值 ≥1）
     * @return 统一返回体，data 为 LeaveApproveVO 数组（审批级别/审批人姓名/结论/意见/时间，级别与结论带文案）；
     *         申请不存在或不在本人数据范围 code=404；尚无审批记录时为空数组
     */
    @SaCheckPermission("leave:approve")
    @GetMapping("/apply/{id}/approves")
    public Result<List<LeaveApproveVO>> approveRecords(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询请假审批记录 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(leaveApplyService.approveRecords(id));
    }

    // 权限：仅需登录——学生（本人单据）与审批人（范围内单据）都要能看到"这单该谁批"；
    //      可见性由 Service 复核（本人 或 审批数据范围内；越权与不存在同口径 404，防探测）。
    /**
     * 查询该请假单**有权限审批的人**
     *
     * 名单 = 管理员在「系统管理 → 请假流程配置」里配置的审批角色对应人员（按各自数据范围取人：
     * 辅导员=本班、院长/书记=本院、管理员=全量）+ 角色闸恒放行的兜底角色（院长 / 管理员）。
     * 这是"谁能批"，不是"谁批过"——审批历史见 /leave/apply/{id}/approves。
     *
     * @param id 请假申请 ID（必填，路径参数，取值 ≥1）
     * @return 统一返回体，data 为 LeaveApproverVO 数组
     *         （level/levelText/roleCode/roleText/userId/realName/sourceText/fallback）；
     *         申请不在本人或审批数据范围内 code=404
     */
    @SaCheckLogin
    @GetMapping("/apply/{id}/approvers")
    public Result<List<LeaveApproverVO>> approvers(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询请假可审批人 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(leaveApplyService.approvers(id));
    }
}
