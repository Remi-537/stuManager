package com.kk.stumanager.modules.employment.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.employment.dto.EmploymentConfirmCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentFillCreate;
import com.kk.stumanager.modules.employment.dto.EmploymentRecordQuery;
import com.kk.stumanager.modules.employment.service.EmploymentService;
import com.kk.stumanager.modules.employment.vo.EmploymentRecordVO;
import com.kk.stumanager.modules.employment.vo.EmploymentStatsVO;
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

/** 就业升学 */
@Slf4j
@Validated
@RestController
@RequestMapping("/employment")
public class EmploymentController {

    private final EmploymentService employmentService;

    public EmploymentController(EmploymentService employmentService) {
        this.employmentService = employmentService;
    }

    // 权限：需登录且拥有 employment:fill 权限（学生本人填报）。
    /**
     * 填报就业升学信息
     *
     * 学生本人填报；一人一年一条，驳回后可重新填报（新记录）。
     *
     * @param dto 填报入参（JSON 请求体）：graduateYear 毕业年份、destinationType 去向类型、
     *            companyName 单位、position 职位、schoolName 院校、major 专业、salary 薪资、remark 备注
     * @return 统一返回体，data 为新记录 ID；无学生档案 code=400；当年已有在途记录 code=400
     */
    @SaCheckPermission("employment:fill")
    @OperationLog(module = "就业升学", action = "填报")
    @PostMapping("/fill")
    public Result<Long> fill(@RequestBody @Valid EmploymentFillCreate dto,
                             HttpServletRequest request) {
        log.info("用户[{}] 请求[填报就业 year={} type={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getGraduateYear(), dto.getDestinationType(),
                IPUtils.getClientIp(request));
        return Result.success(employmentService.fill(dto));
    }

    // 权限：需登录且拥有 employment:fill 权限（学生本人查看）。
    /**
     * 分页查询我的就业信息
     *
     * @param query 查询条件（URL 查询串）：graduateYear、destinationType、status、pageNum、pageSize
     * @return 统一返回体，data 为 {total, records}
     */
    @SaCheckPermission("employment:fill")
    @GetMapping("/my/page")
    public Result<PageResult<EmploymentRecordVO>> myPage(@ModelAttribute EmploymentRecordQuery query,
                                                          HttpServletRequest request) {
        log.info("用户[{}] 请求[我的就业信息分页], IP地址为 {}", StpUtil.getLoginIdAsString(),
                IPUtils.getClientIp(request));
        return Result.success(employmentService.myPage(query));
    }

    // 权限：需登录且拥有 employment:list 权限（辅导员本班、书记/院长本院）。
    /**
     * 分页查询就业信息
     *
     * 数据范围：院长/书记本院、辅导员本班。
     *
     * @param query 查询条件（URL 查询串）：graduateYear、destinationType、status、keyword、
     *              filterCollegeId、filterClassId、pageNum、pageSize
     * @return 统一返回体，data 为 {total, records}
     */
    @SaCheckPermission("employment:list")
    @GetMapping("/page")
    public Result<PageResult<EmploymentRecordVO>> page(@ModelAttribute EmploymentRecordQuery query,
                                                        HttpServletRequest request) {
        log.info("用户[{}] 请求[就业信息分页], IP地址为 {}", StpUtil.getLoginIdAsString(),
                IPUtils.getClientIp(request));
        return Result.success(employmentService.page(query));
    }

    // 权限：需登录且拥有 employment:confirm 权限（辅导员本班确认/驳回）。
    /**
     * 确认/驳回就业填报
     *
     * 辅导员本班操作；确认通过无须原因，驳回须写明原因。
     *
     * @param id  记录ID（路径参数，必填，≥1；须为「待确认」状态）
     * @param dto 确认入参（JSON 请求体）：approved 是否通过、rejectReason 驳回原因
     * @return 统一返回体（data 恒为 null）；不存在 code=404；越权 code=403；状态不允许 code=400
     */
    @SaCheckPermission("employment:confirm")
    @OperationLog(module = "就业升学", action = "确认填报")
    @PutMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable @Min(1) Long id,
                                @RequestBody @Valid EmploymentConfirmCreate dto,
                                HttpServletRequest request) {
        log.info("用户[{}] 请求[确认就业 id={} approved={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, dto.getApproved(), IPUtils.getClientIp(request));
        employmentService.confirm(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 employment:list 权限（辅导员/书记/院长查看统计）。
    /**
     * 统计就业去向
     *
     * 按去向类型汇总已确认记录，含占比。
     *
     * @param graduateYear 毕业年份（URL 查询参数，可空=全部）
     * @return 统一返回体，data 为 EmploymentStatsVO 列表
     */
    @SaCheckPermission("employment:list")
    @GetMapping("/stats")
    public Result<List<EmploymentStatsVO>> stats(@RequestParam(required = false) String graduateYear,
                                                  HttpServletRequest request) {
        log.info("用户[{}] 请求[就业统计 year={}], IP地址为 {}", StpUtil.getLoginIdAsString(),
                graduateYear, IPUtils.getClientIp(request));
        return Result.success(employmentService.stats(graduateYear));
    }
}