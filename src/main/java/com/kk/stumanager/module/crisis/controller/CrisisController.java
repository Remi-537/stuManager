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
 * 危机处理/突发事件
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
     * 分页查询突发事件（数据范围：dean/书记本院、辅导员本班）
     *
     * 权限要求：需登录且拥有 crisis:incident:list 权限。
     *
     * @param query 查询条件（URL 查询串，全部可空）：incidentType 事件类型 1人身安全 2心理危机 3舆情
     *              4公共卫生 5自然灾害 6其他、incidentLevel 事件等级 1一般 2较大 3重大 4特别重大、
     *              status 状态 0待处置 1处置中 2已处置 3已复盘、keyword 标题/编号/学生姓名模糊、
     *              dateFrom 发生时间起（含，yyyy-MM-dd）、dateTo 发生时间止（含，yyyy-MM-dd）、
     *              filterCollegeId 学院筛选、filterClassId 班级筛选、
     *              pageNum 页码（可空，小于 1 时按 1 处理）、pageSize 每页条数（可空，默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 CrisisIncidentVO（含类型/等级/状态/发生时间）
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
     * 查询突发事件详情（含处置时间线 + 总结复盘）
     *
     * 权限要求：需登录且拥有 crisis:incident:list 权限，且事件在本人数据范围内。
     *
     * @param id 事件 ID（路径参数，必填，≥1）
     * @return 统一返回体，data 为 CrisisIncidentDetailVO（事件主体信息 + actions 处置时间线 + summary 总结复盘）；
     *         事件不存在或不在此人范围 code=400/403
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
     * 查询处置时间线（某事件全部处置记录，按处置时间正序）
     *
     * 权限要求：需登录且拥有 crisis:incident:list 权限，且事件在本人数据范围内。
     *
     * @param id 事件 ID（路径参数，必填，≥1）
     * @return 统一返回体，data 为处置记录列表（CrisisActionVO：处置时间/措施/效果/执行人，无记录时为空数组）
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
     * 上报突发事件（★上报即存：自动生成编号；等级 ≥ 重大即时通知书记/管理员）
     *
     * 权限要求：需登录且拥有 crisis:incident:add 权限（辅导员本班上报）。
     *
     * @param dto 上报入参（JSON 请求体，必填）：incidentType 事件类型 1人身安全 2心理危机 3舆情
     *            4公共卫生 5自然灾害 6其他（必填）、incidentLevel 事件等级 1一般 2较大 3重大 4特别重大（必填）、
     *            title 事件标题（必填，≤100 字）、occurTime 发生时间（必填，yyyy-MM-dd HH:mm:ss）、
     *            location 发生地点（可空，≤200 字）、description 事件描述（必填，≤2000 字）、
     *            studentId 主责学生档案ID（可空）、involveStudentIds 涉及学生ID列表（可空，英文逗号分隔，≤500 字）
     * @return 统一返回体，data 为新事件 ID（Long）；状态固定写入「待处置」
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
     * 添加处置记录（首次添加自动把事件推进到「处置中」）
     *
     * 权限要求：需登录且拥有 crisis:action:add 权限（辅导员/书记）。
     *
     * @param dto 处置入参（JSON 请求体，必填）：incidentId 事件ID（必填，≥1，须为待处置/处置中状态）、
     *            actionTime 处置时间（必填，yyyy-MM-dd HH:mm:ss）、measure 处置措施（必填，≤1000 字）、
     *            effect 处置效果（可空，≤500 字）；执行人由登录态推导，不由前端传
     * @return 统一返回体，data 为新处置记录 ID（Long）；事件不存在/越权/状态不允许 code=400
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
     * 标记事件已处置（处置中→已处置，写处置结论）
     *
     * 权限要求：需登录且拥有 crisis:incident:handle 权限。
     *
     * @param id  事件 ID（路径参数，必填，≥1；须为「处置中」状态）
     * @param dto 处置结论入参（JSON 请求体，必填）：conclusion 处置结论（必填，≤500 字，会拼进事件最终说明）
     * @return 统一返回体（data 恒为 null）；状态不符 code=400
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
     * 提交总结复盘（已处置→已复盘；同一事件重复提交=覆盖）
     *
     * 权限要求：需登录且拥有 crisis:summary:add 权限（书记/院长）。
     *
     * @param dto 复盘入参（JSON 请求体，必填）：incidentId 事件ID（必填，≥1，须为已处置/已复盘状态）、
     *            causeAnalysis 原因分析（可空，≤2000 字）、handlingProcess 处置经过（可空，≤2000 字）、
     *            lesson 经验教训（可空，≤2000 字）、improvement 改进措施（可空，≤2000 字）
     * @return 统一返回体，data 为总结复盘记录 ID（已存在则返回原 ID，覆盖更新）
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
     * 查询分级分类统计（总数 + 按类型/等级/学院三个维度）
     *
     * 权限要求：需登录且拥有 crisis:incident:stats 权限。
     *
     * @param query 统计条件（URL 查询串，全部可空）：dateFrom 发生时间起（含，yyyy-MM-dd）、
     *              dateTo 发生时间止（含，yyyy-MM-dd）、incidentType 事件类型、incidentLevel 事件等级、
     *              status 状态 0待处置 1处置中 2已处置 3已复盘、keyword 标题/编号/学生姓名模糊、
     *              filterCollegeId 学院筛选、filterClassId 班级筛选；统计口径与列表一致（数据范围同样生效）
     *              // TODO: [待确认] dateFrom/dateTo 的取值范围是否与分页查询完全一致（含边界、仅传其一时的行为），请与前端约定后固化
     * @return 统一返回体，data 为 CrisisStatsVO：total 总数 + byType/byLevel/byCollege 三个维度分组计数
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
