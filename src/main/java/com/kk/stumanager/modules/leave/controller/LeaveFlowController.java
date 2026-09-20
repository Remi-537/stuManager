package com.kk.stumanager.modules.leave.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.leave.dto.LeaveFlowLevelSaveRequest;
import com.kk.stumanager.modules.leave.service.LeaveFlowLevelService;
import com.kk.stumanager.modules.leave.vo.LeaveFlowLevelVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 请假审批流程配置（第 57 课：多层级可配置） */
@Slf4j
@RestController
@RequestMapping("/leave/flow")
public class LeaveFlowController {

    private final LeaveFlowLevelService leaveFlowLevelService;

    public LeaveFlowController(LeaveFlowLevelService leaveFlowLevelService) {
        this.leaveFlowLevelService = leaveFlowLevelService;
    }

    // 权限：仅需登录——审批页要按级别出页签、流程图要显示"第几级由谁批"，这些都不是敏感配置
    //       （真正的敏感动作是"改配置"，见下面的 PUT）。"谁有权限批"本身在流程图里也对学生可见。
    /**
     * 查询请假审批层级配置
     *
     * @return 统一返回体，data 为 LeaveFlowLevelVO 数组（按级别升序）：
     *         levelNo/roleCodes/roleText/levelText/maxDays/remark
     */
    @SaCheckLogin
    @GetMapping("/levels")
    public Result<List<LeaveFlowLevelVO>> levels(HttpServletRequest request) {
        log.info("用户[{}] 请求[查询请假审批层级配置], IP地址为 {}", StpUtilId(), IPUtils.getClientIp(request));
        return Result.success(leaveFlowLevelService.listLevels());
    }

    // 权限：需登录且拥有 system:config:update 权限（与系统参数管理同一权限点，管理员专属）。
    /**
     * 覆盖式保存审批层级配置
     *
     * 级别序号按数组顺序重排为 1..N；校验规则见 LeaveFlowLevelServiceImpl.validate
     * （角色必须可用于审批、天数上限逐级递增、只有最后一级可不设上限）。
     *
     * @param dto 层级列表（必填，≥1 级）
     * @return 统一返回体（data 恒为 null）；校验不通过 code=400
     */
    @SaCheckPermission("system:config:update")
    @OperationLog(module = "请假流程", action = "保存审批层级配置")
    @PutMapping("/levels")
    public Result<Void> save(@RequestBody @Valid LeaveFlowLevelSaveRequest dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[保存请假审批层级配置 级数={}], IP地址为 {}",
                StpUtilId(), dto.getLevels().size(), IPUtils.getClientIp(request));
        leaveFlowLevelService.replaceLevels(dto.getLevels());
        return Result.success();
    }

    /** 登录账号（与其它 Controller 一致的日志口径） */
    private String StpUtilId() {
        return cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
    }
}
