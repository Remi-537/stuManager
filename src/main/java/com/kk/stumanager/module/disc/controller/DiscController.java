package com.kk.stumanager.module.disc.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.disc.dto.DiscAppealCreate;
import com.kk.stumanager.module.disc.dto.DiscAppealHandleCreate;
import com.kk.stumanager.module.disc.dto.DiscAppealQuery;
import com.kk.stumanager.module.disc.dto.DiscCaseCreate;
import com.kk.stumanager.module.disc.dto.DiscCaseQuery;
import com.kk.stumanager.module.disc.dto.DiscDecisionCreate;
import com.kk.stumanager.module.disc.dto.DiscRemoveApproveCreate;
import com.kk.stumanager.module.disc.dto.DiscRemoveCreate;
import com.kk.stumanager.module.disc.dto.DiscRemoveQuery;
import com.kk.stumanager.module.disc.service.DiscService;
import com.kk.stumanager.module.disc.vo.DiscAppealVO;
import com.kk.stumanager.module.disc.vo.DiscCaseVO;
import com.kk.stumanager.module.disc.vo.DiscRemoveVO;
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

/**
 * 违纪处分/违纪事件
 *
 * @module 学工管理系统
 *
 * <p>违纪事件登记、处分决定与告知生效（阶段 4 审计类第一个模块的第一讲）。
 * 完整 URL = {context-path}/disc/...（dev=/api-dev，prod=/api）。</p>
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/disc")
public class DiscController {

    private final DiscService discService;

    /**
     * 【知识点】Controller 的"瘦"：
     * 控制层只做四件事——接参数、记日志、调 Service、包 Result；
     * 任何业务判断（存在性/权限/状态机）都不许出现在这里（分层职责，架构文档 6.1）。
     */
    public DiscController(DiscService discService) {
        this.discService = discService;
    }

    /**
     * 登记违纪事件
     *
     * 权限要求：需登录且拥有 disc:case:add 权限；仅辅导员（本班）/书记（本院）/管理员可登记。
     *
     * @param dto 登记入参（必填）：studentId 违纪学生档案 ID（必填，取值 ≥1）；
     *            occurTime 违纪发生时间（必填，ISO-8601，不能晚于当前时间，否则 code=400）；
     *            location 违纪地点（可空，≤100 字符）；description 违纪事实描述（必填，≤1000 字符）
     * @return 统一返回体，data 为新事件 ID；学生档案不存在时 code=404；越权（角色不足或学生不在本人数据范围）code=403；违纪发生时间晚于当前时间 code=400
     * @apiNote POST /disc/case（需登录且拥有 disc:case:add 权限）
     */
    @SaCheckPermission("disc:case:add")
    @OperationLog(module = "违纪处分", action = "登记违纪事件")
    @PostMapping("/case")
    public Result<Long> createCase(@RequestBody @Valid DiscCaseCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[登记违纪事件 studentId={} occurTime={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getStudentId(), dto.getOccurTime(), IPUtils.getClientIp(request));
        return Result.success(discService.createCase(dto));
    }

    /**
     * 查询违纪事件列表（分页）
     *
     * 权限要求：需登录且拥有 disc:case:list 权限。
     * 数据范围：dean/书记本院 / 书记本院 / 辅导员本班 / 学生本人。
     *
     * @param query 查询条件（可空，未传字段不参与过滤）：keyword 学生姓名模糊匹配（可空）；
     *              status 事件状态筛选（可空，0待处理 1已处分，不传=全部）；
     *              filterCollegeId 学院筛选（可空，仅前端筛选用）；filterClassId 班级筛选（可空，仅前端筛选用）；
     *              pageNum 页码（可空，默认 1，取值 ≥1）；pageSize 每页条数（可空，默认 10，取值 1~100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 DiscCaseVO（含处分决定信息与级别/状态文案）；
     *         数据范围限定为 dean/书记本院、辅导员本班、学生本人，辅导员无班级时返回空页
     * @apiNote GET /disc/case/page?keyword=张&status=0&pageNum=1&pageSize=10（需登录且拥有 disc:case:list 权限）
     */
    @SaCheckPermission("disc:case:list")
    @GetMapping("/case/page")
    public Result<PageResult<DiscCaseVO>> page(@ModelAttribute DiscCaseQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[违纪事件分页 status={} keyword={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), query.getKeyword(), IPUtils.getClientIp(request));
        return Result.success(discService.page(query));
    }

    /**
     * 作出处分决定
     *
     * 权限要求：需登录且拥有 disc:decision:add 权限；仅书记（本院）/管理员可作出决定。
     * 决定落库为"决定中"，告知生效走 PUT /disc/decision/{id}/effect。
     *
     * @param caseId 违纪事件 ID（必填，路径参数，取值 ≥1，须为"待处理"状态，重复处分 code=400）
     * @param dto    决定入参（必填）：discLevel 处分级别（必填，取值 1警告/2严重警告/3记过/4留校察看/5开除学籍）；
     *               decisionNo 处分决定文号（必填，≤50 字符）；decisionDate 决定日期（必填，格式 yyyy-MM-dd）；
     *               validPeriod 处分期限/月（可空，取值 1~120，开除学籍可不传=NULL）；
     *               remark 备注（可空，≤500 字符）
     * @return 统一返回体，data 为新决定 ID；违纪事件不存在 code=404；事件非"待处理"状态（重复处分）code=400；越权 code=403
     * @apiNote POST /disc/decision/{caseId}（需登录且拥有 disc:decision:add 权限）
     */
    @SaCheckPermission("disc:decision:add")
    @OperationLog(module = "违纪处分", action = "作出处分决定")
    @PostMapping("/decision/{caseId}")
    public Result<Long> createDecision(@PathVariable @Min(1) Long caseId,
                                       @RequestBody @Valid DiscDecisionCreate dto,
                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[作出处分决定 caseId={} level={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), caseId, dto.getDiscLevel(), IPUtils.getClientIp(request));
        return Result.success(discService.createDecision(caseId, dto));
    }

    /**
     * 生效处分决定（告知生效）
     *
     * 权限要求：需登录且拥有 disc:decision:add 权限；仅书记（本院）/管理员可执行。
     * 状态机：决定中(0) → 已生效(1)；非法流转 code=400。
     *
     * @param id 处分决定 ID（必填，路径参数，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；处分决定不存在 code=404；状态机非法流转（非"决定中"）code=400；越权 code=403
     * @apiNote PUT /disc/decision/{id}/effect（需登录且拥有 disc:decision:add 权限）
     */
    @SaCheckPermission("disc:decision:add")
    @OperationLog(module = "违纪处分", action = "处分告知生效")
    @PutMapping("/decision/{id}/effect")
    public Result<Void> effect(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[处分生效 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        discService.effect(id);
        return Result.success();
    }

    // ==================== 第 14 课：申诉 + 解除申请 ====================

    /**
     * 提交申诉
     *
     * 权限要求：需登录且拥有 disc:appeal:add 权限；仅学生可申诉，且只能申诉本人"已生效"的处分。
     *
     * @param dto 申诉入参（必填）：decisionId 被申诉的处分决定 ID（必填，取值 ≥1）；
     *            reason 申诉理由（必填，≤1000 字符）
     * @return 统一返回体，data 为新申诉 ID；处分决定不存在 code=404；重复申诉/状态不允许 code=400；非本人 code=403
     * @apiNote POST /disc/appeal（需登录且拥有 disc:appeal:add 权限）
     */
    @SaCheckPermission("disc:appeal:add")
    @OperationLog(module = "违纪处分", action = "提交申诉")
    @PostMapping("/appeal")
    public Result<Long> appeal(@RequestBody @Valid DiscAppealCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[提交申诉 decisionId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getDecisionId(), IPUtils.getClientIp(request));
        return Result.success(discService.appeal(dto));
    }

    /**
     * 申请解除处分
     *
     * 权限要求：需登录且拥有 disc:remove:add 权限；仅学生可申请，且只能申请解除本人"已生效"的处分。
     *
     * @param dto 解除申请入参（必填）：decisionId 处分决定 ID（必填，取值 ≥1）；
     *            reason 表现总结/解除理由（必填，≤1000 字符）
     * @return 统一返回体，data 为新申请 ID；处分决定不存在 code=404；有进行中的申请 code=400；非本人 code=403
     * @apiNote POST /disc/remove（需登录且拥有 disc:remove:add 权限）
     */
    @SaCheckPermission("disc:remove:add")
    @OperationLog(module = "违纪处分", action = "申请解除处分")
    @PostMapping("/remove")
    public Result<Long> removeApply(@RequestBody @Valid DiscRemoveCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[申请解除处分 decisionId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getDecisionId(), IPUtils.getClientIp(request));
        return Result.success(discService.removeApply(dto));
    }

    /**
     * 审批解除申请
     *
     * 权限要求：需登录且拥有 disc:remove:approve 权限；仅书记（本院）/院长可审批。
     * 批准时联动处分状态机（已生效→已解除）；驳回仅结束本次申请，可重新提交。
     *
     * @param id  解除申请 ID（必填，路径参数，取值 ≥1）
     * @param dto 审批入参（必填）：result 审批结果（必填，1批准 0驳回）；remark 审批意见（可空，≤500 字符）
     * @return 统一返回体，data 为审批结果文案（已批准/已驳回）；解除申请不存在 code=404；非法流转 code=400；越权 code=403
     * @apiNote PUT /disc/remove/{id}/approve（需登录且拥有 disc:remove:approve 权限）
     */
    @SaCheckPermission("disc:remove:approve")
    @OperationLog(module = "违纪处分", action = "审批解除申请")
    @PutMapping("/remove/{id}/approve")
    public Result<String> approveRemove(@PathVariable @Min(1) Long id,
                                        @RequestBody @Valid DiscRemoveApproveCreate dto,
                                        HttpServletRequest request) {
        log.info("用户[{}] 请求[审批解除申请 id={} result={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, dto.getResult(), IPUtils.getClientIp(request));
        return Result.success(discService.approveRemove(id, dto));
    }

    /**
     * 处理申诉
     *
     * 权限要求：需登录且拥有 disc:appeal:handle 权限；仅书记（本院）/管理员可处理。
     * 撤销处分时联动决定状态机（已生效→已解除）。
     *
     * @param id  申诉 ID（必填，路径参数，取值 ≥1）
     * @param dto 处理入参（必填）：result 处理结果（必填，1维持原决定 0撤销处分）；remark 处理意见（可空，≤500 字符）
     * @return 统一返回体，data 为处理结果文案；申诉不存在 code=404；非待处理状态 code=400；越权 code=403
     * @apiNote PUT /disc/appeal/{id}/handle（需登录且拥有 disc:appeal:handle 权限）
     */
    @SaCheckPermission("disc:appeal:handle")
    @OperationLog(module = "违纪处分", action = "处理申诉")
    @PutMapping("/appeal/{id}/handle")
    public Result<String> handleAppeal(@PathVariable @Min(1) Long id,
                                       @RequestBody @Valid DiscAppealHandleCreate dto,
                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[处理申诉 id={} result={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, dto.getResult(), IPUtils.getClientIp(request));
        return Result.success(discService.handleAppeal(id, dto));
    }

    /**
     * 查询申诉列表（分页）
     *
     * 权限要求：需登录且拥有 disc:appeal:handle 权限。
     * 数据范围：dean/书记本院 / 书记本院 / 学生本人。
     *
     * @param query 查询条件（可空，未传字段不参与过滤）：keyword 学生姓名模糊匹配（可空）；
     *              status 申诉状态筛选（可空，0待处理 1已处理，不传=全部）；
     *              filterCollegeId 学院筛选（可空，仅前端筛选用）；filterClassId 班级筛选（可空，仅前端筛选用）；
     *              pageNum 页码（可空，默认 1，取值 ≥1）；pageSize 每页条数（可空，默认 10，取值 1~100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 DiscAppealVO（含学生姓名/处分信息与状态文案）；
     *         数据范围限定为 dean/书记本院、学生本人
     * @apiNote GET /disc/appeal/page?status=0&pageNum=1&pageSize=10（需登录且拥有 disc:appeal:handle 权限）
     */
    @SaCheckPermission("disc:appeal:handle")
    @GetMapping("/appeal/page")
    public Result<PageResult<DiscAppealVO>> appealPage(@ModelAttribute DiscAppealQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[申诉列表 status={} keyword={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), query.getKeyword(), IPUtils.getClientIp(request));
        return Result.success(discService.appealPage(query));
    }

    /**
     * 查询解除申请列表（分页）
     *
     * 权限要求：需登录且拥有 disc:remove:approve 权限。
     * 数据范围：dean/书记本院 / 书记本院 / 学生本人。
     *
     * @param query 查询条件（可空，未传字段不参与过滤）：keyword 学生姓名模糊匹配（可空）；
     *              status 申请状态筛选（可空，0待审批 1已批准 2已驳回，不传=全部）；
     *              filterCollegeId 学院筛选（可空，仅前端筛选用）；filterClassId 班级筛选（可空，仅前端筛选用）；
     *              pageNum 页码（可空，默认 1，取值 ≥1）；pageSize 每页条数（可空，默认 10，取值 1~100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 DiscRemoveVO（含学生姓名/处分信息与状态文案）；
     *         数据范围限定为 dean/书记本院、学生本人
     * @apiNote GET /disc/remove/page?status=0&pageNum=1&pageSize=10（需登录且拥有 disc:remove:approve 权限）
     */
    @SaCheckPermission("disc:remove:approve")
    @GetMapping("/remove/page")
    public Result<PageResult<DiscRemoveVO>> removePage(@ModelAttribute DiscRemoveQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[解除申请列表 status={} keyword={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), query.getKeyword(), IPUtils.getClientIp(request));
        return Result.success(discService.removePage(query));
    }
}
