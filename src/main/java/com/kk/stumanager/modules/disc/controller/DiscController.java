package com.kk.stumanager.modules.disc.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.disc.dto.DiscAppealCreate;
import com.kk.stumanager.modules.disc.dto.DiscAppealHandleCreate;
import com.kk.stumanager.modules.disc.dto.DiscAppealQuery;
import com.kk.stumanager.modules.disc.dto.DiscCaseCreate;
import com.kk.stumanager.modules.disc.dto.DiscCaseQuery;
import com.kk.stumanager.modules.disc.dto.DiscDecisionCreate;
import com.kk.stumanager.modules.disc.dto.DiscRemoveApproveCreate;
import com.kk.stumanager.modules.disc.dto.DiscRemoveCreate;
import com.kk.stumanager.modules.disc.dto.DiscRemoveQuery;
import com.kk.stumanager.modules.disc.service.DiscService;
import com.kk.stumanager.modules.disc.vo.DiscAppealVO;
import com.kk.stumanager.modules.disc.vo.DiscCaseDetailVO;
import com.kk.stumanager.modules.disc.vo.DiscCaseVO;
import com.kk.stumanager.modules.disc.vo.DiscRemoveVO;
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

/** 违纪事件 */
@Slf4j
@Validated
@RestController
@RequestMapping("/disc")
public class DiscController {

    private final DiscService discService;

    public DiscController(DiscService discService) {
        this.discService = discService;
    }

    // 权限：需登录且拥有 disc:case:add 权限；仅辅导员（本班）/书记（本院）/管理员可登记。
    /**
     * 登记违纪事件
     *
     * @param dto 登记入参（必填）：studentId 违纪学生档案 ID（必填，取值 ≥1）；
     *            occurTime 违纪发生时间（必填，ISO-8601，不能晚于当前时间，否则 code=400）；
     *            location 违纪地点（可空，≤100 字符）；description 违纪事实描述（必填，≤1000 字符）
     * @return 统一返回体，data 为新事件 ID；学生档案不存在时 code=404；越权（角色不足或学生不在本人数据范围）code=403；违纪发生时间晚于当前时间 code=400
     */
    @SaCheckPermission("disc:case:add")
    @OperationLog(module = "违纪处分", action = "登记违纪事件")
    @PostMapping("/case")
    public Result<Long> createCase(@RequestBody @Valid DiscCaseCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[登记违纪事件 studentId={} occurTime={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getStudentId(), dto.getOccurTime(), IPUtils.getClientIp(request));
        return Result.success(discService.createCase(dto));
    }

    // 权限：需登录且拥有 disc:case:list 权限。 数据范围：dean/书记本院 / 辅导员本班 / 学生本人。
    /**
     * 查询违纪事件列表
     *
     * 分页返回。
     *
     * @param query 查询条件（可空，未传字段不参与过滤）：keyword 学生姓名模糊匹配；
     *              status 事件状态筛选（0待处理 1已处分 2已处理无处分，不传=全部）；
     *              filterCollegeId 学院筛选；filterClassId 班级筛选；
     *              pageNum 页码（默认 1）；pageSize 每页条数（默认 10，1~100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 DiscCaseVO（含处分决定信息与级别/状态文案）；
     *         数据范围限定为 dean/书记本院、辅导员本班、学生本人，辅导员无班级时返回空页
     */
    @SaCheckPermission("disc:case:list")
    @GetMapping("/case/page")
    public Result<PageResult<DiscCaseVO>> page(@ModelAttribute DiscCaseQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[违纪事件分页 status={} keyword={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), query.getKeyword(), IPUtils.getClientIp(request));
        return Result.success(discService.page(query));
    }

    /** 导出全部匹配事件；复用列表权限，数据范围仍由服务端强制。 */
    @SaCheckPermission("disc:case:list")
    @OperationLog(module = "违纪处分", action = "导出违纪事件")
    @GetMapping("/case/export")
    public void exportCases(@ModelAttribute DiscCaseQuery query,
                            jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        byte[] data = discService.exportCases(query);
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        String filename = java.net.URLEncoder.encode("违纪记录.xlsx", java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + filename);
        response.getOutputStream().write(data);
    }

    // 权限：需登录且拥有 disc:case:list 权限。 数据范围：dean/书记本院 / 辅导员本班 / 学生本人；越权与不存在同返 404（防探测）。
    /**
     * 查询违纪事件详情
     *
     * 聚合返回：事件 + 最新处分决定（含决定状态文案）+ 申诉记录列表 + 解除申请记录列表。
     *
     * @param id 违纪事件 ID（必填，路径参数，取值 ≥1）
     * @return 统一返回体，data 为 DiscCaseDetailVO（在列表 VO 基础上追加决定日期/期限与 appeals/removes 两组记录，
     *         各状态文案由后端翻译）；事件不存在或不在本人数据范围 code=404
     */
    @SaCheckPermission("disc:case:list")
    @GetMapping("/case/{id}/detail")
    public Result<DiscCaseDetailVO> caseDetail(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[违纪事件详情 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(discService.caseDetail(id));
    }

    // 权限：需登录且拥有 disc:decision:add 权限；仅书记（本院）/管理员可作出决定。 决定落库为"决定中"，告知生效走 PUT /disc/decision/{id}/effect。
    /**
     * 作出处分决定
     *
     * @param caseId 违纪事件 ID（必填，路径参数，取值 ≥1，须为"待处理"状态，重复处分 code=400）
     * @param dto    决定入参（必填）：discLevel 处分级别（必填，取值 0无/1警告/2严重警告/3记过/4留校察看/5开除学籍）；
     *               decisionNo 处分决定文号（必填，≤50 字符）；decisionDate 决定日期（必填，格式 yyyy-MM-dd）；
     *               validPeriod 处分期限/月（可空，取值 1~120，开除学籍可不传=NULL）；
     *               remark 备注（可空，≤500 字符）
     * @return 统一返回体，data 为新决定 ID；违纪事件不存在 code=404；事件非"待处理"状态（重复处分）code=400；越权 code=403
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

    // 权限：需登录且拥有 disc:decision:add 权限；仅书记（本院）/管理员可执行。 状态机：决定中(0) → 已生效(1)；非法流转 code=400。
    /**
     * 生效处分决定
     *
     * 即告知生效。
     *
     * @param id 处分决定 ID（必填，路径参数，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；处分决定不存在 code=404；状态机非法流转（非"决定中"）code=400；越权 code=403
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

    // ==================== 申诉 + 解除申请 ====================

    // 权限：需登录且拥有 disc:appeal:add 权限；仅学生可申诉，且只能申诉本人"已生效"的处分。
    /**
     * 提交申诉
     *
     * @param dto 申诉入参（必填）：decisionId 被申诉的处分决定 ID（必填，取值 ≥1）；
     *            reason 申诉理由（必填，≤1000 字符）
     * @return 统一返回体，data 为新申诉 ID；处分决定不存在 code=404；重复申诉/状态不允许 code=400；非本人 code=403
     */
    @SaCheckPermission("disc:appeal:add")
    @OperationLog(module = "违纪处分", action = "提交申诉")
    @PostMapping("/appeal")
    public Result<Long> appeal(@RequestBody @Valid DiscAppealCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[提交申诉 decisionId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getDecisionId(), IPUtils.getClientIp(request));
        return Result.success(discService.appeal(dto));
    }

    // 权限：需登录且拥有 disc:remove:add 权限；仅学生可申请，且只能申请解除本人"已生效"的处分。
    /**
     * 申请解除处分
     *
     * @param dto 解除申请入参（必填）：decisionId 处分决定 ID（必填，取值 ≥1）；
     *            reason 表现总结/解除理由（必填，≤1000 字符）
     * @return 统一返回体，data 为新申请 ID；处分决定不存在 code=404；有进行中的申请 code=400；非本人 code=403
     */
    @SaCheckPermission("disc:remove:add")
    @OperationLog(module = "违纪处分", action = "申请解除处分")
    @PostMapping("/remove")
    public Result<Long> removeApply(@RequestBody @Valid DiscRemoveCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[申请解除处分 decisionId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getDecisionId(), IPUtils.getClientIp(request));
        return Result.success(discService.removeApply(dto));
    }

    // 权限：需登录且拥有 disc:remove:approve 权限；仅书记（本院）/院长可审批。 批准时联动处分状态机（已生效→已解除）；驳回仅结束本次申请，可重新提交。
    /**
     * 审批解除申请
     *
     * @param id  解除申请 ID（必填，路径参数，取值 ≥1）
     * @param dto 审批入参（必填）：result 审批结果（必填，1批准 0驳回）；remark 审批意见（可空，≤500 字符）
     * @return 统一返回体，data 为审批结果文案（已批准/已驳回）；解除申请不存在 code=404；非法流转 code=400；越权 code=403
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

    // 权限：需登录且拥有 disc:appeal:handle 权限；仅书记（本院）/管理员可处理。 撤销处分时联动决定状态机（已生效→已解除）。
    /**
     * 处理申诉
     *
     * @param id  申诉 ID（必填，路径参数，取值 ≥1）
     * @param dto 处理入参（必填）：result 处理结果（必填，1维持原决定 0撤销处分）；remark 处理意见（可空，≤500 字符）
     * @return 统一返回体，data 为处理结果文案；申诉不存在 code=404；非待处理状态 code=400；越权 code=403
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

    // 权限：需登录且拥有 disc:appeal:handle 权限。 数据范围：dean/书记本院 / 学生本人。
    /**
     * 查询申诉列表
     *
     * 分页返回。
     *
     * @param query 查询条件（可空，未传字段不参与过滤）：keyword 学生姓名模糊匹配；
     *              status 申诉状态筛选（0待处理 1已处理，不传=全部）；
     *              filterCollegeId 学院筛选；filterClassId 班级筛选；
     *              pageNum 页码（默认 1）；pageSize 每页条数（默认 10，1~100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 DiscAppealVO（含学生姓名/处分信息与状态文案）；
     *         数据范围限定为 dean/书记本院、学生本人
     */
    @SaCheckPermission("disc:appeal:handle")
    @GetMapping("/appeal/page")
    public Result<PageResult<DiscAppealVO>> appealPage(@ModelAttribute DiscAppealQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[申诉列表 status={} keyword={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), query.getKeyword(), IPUtils.getClientIp(request));
        return Result.success(discService.appealPage(query));
    }

    // 权限：需登录且拥有 disc:remove:approve 权限。 数据范围：dean/书记本院 / 学生本人。
    /**
     * 查询解除申请列表
     *
     * 分页返回。
     *
     * @param query 查询条件（可空，未传字段不参与过滤）：keyword 学生姓名模糊匹配；
     *              status 申请状态筛选（0待审批 1已批准 2已驳回，不传=全部）；
     *              filterCollegeId 学院筛选；filterClassId 班级筛选；
     *              pageNum 页码（默认 1）；pageSize 每页条数（默认 10，1~100）
     * @return 统一返回体，data 为 {total 总条数, records 当前页列表}，records 为 DiscRemoveVO（含学生姓名/处分信息与状态文案）；
     *         数据范围限定为 dean/书记本院、学生本人
     */
    @SaCheckPermission("disc:remove:approve")
    @GetMapping("/remove/page")
    public Result<PageResult<DiscRemoveVO>> removePage(@ModelAttribute DiscRemoveQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[解除申请列表 status={} keyword={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getStatus(), query.getKeyword(), IPUtils.getClientIp(request));
        return Result.success(discService.removePage(query));
    }
}
