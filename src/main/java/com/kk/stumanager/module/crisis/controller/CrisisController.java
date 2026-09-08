package com.kk.stumanager.module.crisis.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.crisis.dto.CrisisActionCreate;
import com.kk.stumanager.module.crisis.dto.CrisisFinishCreate;
import com.kk.stumanager.module.crisis.dto.CrisisIncidentCreate;
import com.kk.stumanager.module.crisis.dto.CrisisIncidentQuery;
import com.kk.stumanager.module.crisis.dto.CrisisSummaryCreate;
import com.kk.stumanager.module.crisis.service.CrisisService;
import com.kk.stumanager.module.crisis.vo.CrisisActionVO;
import com.kk.stumanager.module.crisis.vo.CrisisIncidentDetailVO;
import com.kk.stumanager.module.crisis.vo.CrisisIncidentVO;
import com.kk.stumanager.module.crisis.vo.CrisisStatsVO;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 危机处理（突发事件）
 *
 * @module 学工管理系统
 *
 * <p>事件上报（★上报即存 + 重大事件即时通知书记/管理员）、处置时间线（append-only）、
 * 处置流转（待处置→处置中→已处置→已复盘）、总结复盘、分级分类统计。
 * 学生角色对本模块**完全不可见**（无权限点 + Service 范围兜底双保险）。
 * 完整 URL = {context-path}/crisis/...（dev=/api-dev，prod=/api）。</p>
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/crisis")
public class CrisisController {

    private final CrisisService crisisService;

    public CrisisController(CrisisService crisisService) {
        this.crisisService = crisisService;
    }

    // ===== 事件 =====

    /**
     * 事件分页（数据范围：dean/书记本院、辅导员本班）。
     *
     * 权限要求：需登录且拥有 crisis:incident:list 权限。
     *
     * @apiNote GET /crisis/incident/page?incidentLevel=3&pageNum=1&pageSize=10（需登录且拥有 crisis:incident:list 权限）
     */
    @SaCheckPermission("crisis:incident:list")
    @GetMapping("/incident/page")
    public Result<PageResult<CrisisIncidentVO>> incidentPage(@ModelAttribute CrisisIncidentQuery query,
                                                             HttpServletRequest request) {
        log.info("用户[{}] 请求[危机事件分页 level={} status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getIncidentLevel(), query.getStatus(),
                IPUtils.getClientIp(request));
        return Result.success(crisisService.incidentPage(query));
    }

    /**
     * 事件详情（含处置时间线 + 总结复盘）。
     *
     * 权限要求：需登录且拥有 crisis:incident:list 权限，且事件在本人数据范围内。
     *
     * @apiNote GET /crisis/incident/{id}（需登录且拥有 crisis:incident:list 权限）
     */
    @SaCheckPermission("crisis:incident:list")
    @GetMapping("/incident/{id}")
    public Result<CrisisIncidentDetailVO> incidentDetail(@PathVariable @Min(1) Long id,
                                                         HttpServletRequest request) {
        log.info("用户[{}] 请求[危机事件详情 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(crisisService.incidentDetail(id));
    }

    /**
     * 处置时间线（某事件全部处置记录，按时间正序）。
     *
     * 权限要求：需登录且拥有 crisis:incident:list 权限，且事件在本人数据范围内。
     *
     * @apiNote GET /crisis/incident/{id}/actions（需登录且拥有 crisis:incident:list 权限）
     */
    @SaCheckPermission("crisis:incident:list")
    @GetMapping("/incident/{id}/actions")
    public Result<List<CrisisActionVO>> actionTimeline(@PathVariable @Min(1) Long id,
                                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[处置时间线 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(crisisService.actionTimeline(id));
    }

    /**
     * 上报事件（★上报即存：自动生成编号；等级 ≥ 重大即时通知书记/管理员）。
     *
     * 权限要求：需登录且拥有 crisis:incident:add 权限（辅导员本班上报）。
     *
     * @apiNote POST /crisis/incident（需登录且拥有 crisis:incident:add 权限）
     */
    @SaCheckPermission("crisis:incident:add")
    @OperationLog(module = "危机处理", action = "上报事件")
    @PostMapping("/incident")
    public Result<Long> incidentReport(@RequestBody @Valid CrisisIncidentCreate dto,
                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[上报危机事件 {} 等级={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getTitle(), dto.getIncidentLevel(),
                IPUtils.getClientIp(request));
        return Result.success(crisisService.incidentReport(dto));
    }

    /**
     * 添加处置记录（首次添加自动把事件推进到"处置中"）。
     *
     * 权限要求：需登录且拥有 crisis:action:add 权限（辅导员/书记）。
     *
     * @apiNote POST /crisis/action（需登录且拥有 crisis:action:add 权限）
     */
    @SaCheckPermission("crisis:action:add")
    @OperationLog(module = "危机处理", action = "录入处置记录")
    @PostMapping("/action")
    public Result<Long> actionAdd(@RequestBody @Valid CrisisActionCreate dto,
                                  HttpServletRequest request) {
        log.info("用户[{}] 请求[录入处置记录 incident={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getIncidentId(), IPUtils.getClientIp(request));
        return Result.success(crisisService.actionAdd(dto));
    }

    /**
     * 标记已处置（处置中→已处置，写处置结论）。
     *
     * 权限要求：需登录且拥有 crisis:incident:handle 权限。
     *
     * @apiNote PUT /crisis/incident/{id}/finish（需登录且拥有 crisis:incident:handle 权限）
     */
    @SaCheckPermission("crisis:incident:handle")
    @OperationLog(module = "危机处理", action = "标记已处置")
    @PutMapping("/incident/{id}/finish")
    public Result<Void> incidentFinish(@PathVariable @Min(1) Long id,
                                       @RequestBody @Valid CrisisFinishCreate dto,
                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[标记已处置 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        crisisService.incidentFinish(id, dto);
        return Result.success();
    }

    /**
     * 提交总结复盘（已处置→已复盘；同一事件重复提交=覆盖）。
     *
     * 权限要求：需登录且拥有 crisis:summary:add 权限（书记/院长）。
     *
     * @apiNote POST /crisis/summary（需登录且拥有 crisis:summary:add 权限）
     */
    @SaCheckPermission("crisis:summary:add")
    @OperationLog(module = "危机处理", action = "提交总结复盘")
    @PostMapping("/summary")
    public Result<Long> summarySubmit(@RequestBody @Valid CrisisSummaryCreate dto,
                                      HttpServletRequest request) {
        log.info("用户[{}] 请求[提交总结复盘 incident={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getIncidentId(), IPUtils.getClientIp(request));
        return Result.success(crisisService.summarySubmit(dto));
    }

    /**
     * 分级分类统计（总数 + 按类型/等级/学院三个维度）。
     *
     * 权限要求：需登录且拥有 crisis:incident:stats 权限。
     *
     * @apiNote GET /crisis/stats?dateFrom=2026-09-01&dateTo=2026-09-30（需登录且拥有 crisis:incident:stats 权限）
     */
    @SaCheckPermission("crisis:incident:stats")
    @GetMapping("/stats")
    public Result<CrisisStatsVO> stats(@ModelAttribute CrisisIncidentQuery query,
                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[危机统计 {} ~ {}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getDateFrom(), query.getDateTo(),
                IPUtils.getClientIp(request));
        return Result.success(crisisService.stats(query));
    }
}
