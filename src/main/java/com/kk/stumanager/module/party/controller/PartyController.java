package com.kk.stumanager.module.party.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.party.dto.PartyAdvanceCreate;
import com.kk.stumanager.module.party.dto.PartyProfileCreate;
import com.kk.stumanager.module.party.dto.PartyProfileQuery;
import com.kk.stumanager.module.party.service.PartyService;
import com.kk.stumanager.module.party.vo.PartyProfileVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 党团管理/党团档案
 *
 * @module 学工管理系统
 *
 * <p>党团员档案建档、入党五阶段流程推进（第 17 课第一讲）。
 * 完整 URL = {context-path}/party/...（dev=/api-dev，prod=/api）。</p>
 *
 * Controller 是薄层：注解即配置（路径/权限/日志），方法体只做转发——已代建。
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/party")
public class PartyController {

    private final PartyService partyService;

    public PartyController(PartyService partyService) {
        this.partyService = partyService;
    }

    /**
     * 党团员建档（档案 + 流程第 1 阶段，同事务）
     *
     * 权限要求：需登录且拥有 party:profile:add 权限（辅导员本班/书记本院/管理员）。
     *
     * @param dto 建档入参（JSON 请求体，必填）：personType 人员类型（可空，默认 2 学生）、
     *            studentId 学生档案ID（personType=2 时必填）、userId 教师账号ID（personType=1 时必填）、
     *            profileType 档案身份 1~3（可空，默认 3 团员）、branchName 支部名称（可空，≤100 字）、
     *            joinDate 入团/入党日期（可空，yyyy-MM-dd）、remark 备注（可空，≤500 字）、
     *            currentStage 当前阶段 1~5（可空，默认 1 入党申请人）
     * @return 统一返回体，data 为新档案 ID（Long）
     * @apiNote POST /party/profile（需登录且拥有 party:profile:add 权限）
     */
    @SaCheckPermission("party:profile:add")
    @OperationLog(module = "党团管理", action = "党团员建档")
    @PostMapping("/profile")
    public Result<Long> createProfile(@RequestBody @Valid PartyProfileCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[党团员建档 studentId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getStudentId(), IPUtils.getClientIp(request));
        return Result.success(partyService.createProfile(dto));
    }

    /**
     * 推进入党流程（完成当前阶段 → 进入下一阶段）
     *
     * 权限要求：需登录且拥有 party:process:advance 权限（书记本院/院长）。
     *
     * @param id  档案 ID（路径参数，必填，≥1）
     * @param dto 推进入参（JSON 请求体，必填）：opinion 阶段意见（可空，≤500 字）
     * @return 统一返回体（data 恒为 null）；无进行中的阶段（未开始或已全部走完）code=400
     * @apiNote PUT /party/profile/{id}/advance（需登录且拥有 party:process:advance 权限）
     */
    @SaCheckPermission("party:process:advance")
    @OperationLog(module = "党团管理", action = "推进入党流程")
    @PutMapping("/profile/{id}/advance")
    public Result<Void> advance(@PathVariable @Min(1) Long id,
                                @RequestBody @Valid PartyAdvanceCreate dto,
                                HttpServletRequest request) {
        log.info("用户[{}] 请求[推进入党流程 profileId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        partyService.advance(id, dto);
        return Result.success();
    }

    /**
     * 分页查询党团档案
     *
     * 权限要求：需登录且拥有 party:profile:list 权限。
     * 数据范围：dean/书记本院 / 辅导员本班 / 学生本人。
     *
     * @param query 查询条件（URL 查询串，全部可空）：keyword 学生姓名模糊、profileType 档案身份 1~3、
     *              personType 人员类型 1教师 2学生、filterCollegeId 学院筛选、filterClassId 班级筛选、
     *              pageNum 页码（可空，小于 1 时按 1 处理）、pageSize 每页条数（可空，默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 PartyProfileVO（含当前阶段）
     * @apiNote GET /party/profile/page?keyword=张&pageNum=1&pageSize=10（需登录且拥有 party:profile:list 权限）
     */
    @SaCheckPermission("party:profile:list")
    @GetMapping("/profile/page")
    public Result<PageResult<PartyProfileVO>> profilePage(@ModelAttribute PartyProfileQuery query,
                                                          HttpServletRequest request) {
        log.info("用户[{}] 请求[党团档案分页 profileType={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getProfileType(), IPUtils.getClientIp(request));
        return Result.success(partyService.profilePage(query));
    }

    /**
     * 查询支部下拉选项（已存在支部名称去重）
     *
     * 权限要求：需登录且拥有 party:profile:list 权限。
     *
     * @return 统一返回体，data 为支部名称字符串数组（无数据时为空数组）
     * @apiNote GET /party/branch/options（需登录且拥有 party:profile:list 权限）
     */
    @SaCheckPermission("party:profile:list")
    @GetMapping("/branch/options")
    public Result<java.util.List<String>> branchOptions(HttpServletRequest request) {
        log.info("用户[{}] 请求[支部下拉选项], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(partyService.branchOptions());
    }

    /**
     * 编辑党团档案（身份/支部/入团日期/备注）
     *
     * 权限要求：需登录且拥有 party:profile:update 权限（辅导员本班 / 书记·院长本院）。
     *
     * @param id  档案 ID（路径参数，必填，≥1）
     * @param dto 编辑入参（JSON 请求体，必填，字段同建档）：personType 人员类型、studentId 学生档案ID、
     *            userId 教师账号ID、profileType 档案身份 1~3、branchName 支部名称（≤100 字）、
     *            joinDate 入团/入党日期（yyyy-MM-dd）、remark 备注（≤500 字）、currentStage 当前阶段 1~5
     * @return 统一返回体（data 恒为 null）；档案不存在 code=404，超出数据范围 code=403
     * @apiNote PUT /party/profile/{id}（需登录且拥有 party:profile:update 权限）
     */
    @SaCheckPermission("party:profile:update")
    @OperationLog(module = "党团管理", action = "编辑档案")
    @PutMapping("/profile/{id}")
    public Result<Void> updateProfile(@PathVariable @Min(1) Long id,
                                      @RequestBody @Valid PartyProfileCreate dto,
                                      HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑党团档案 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        partyService.updateProfile(id, dto);
        return Result.success();
    }

    /**
     * 软删除党团档案
     *
     * 权限要求：需登录且拥有 party:profile:delete 权限。
     *
     * @param id 档案 ID（路径参数，必填，≥1）
     * @return 统一返回体（data 恒为 null）；档案不存在或已删除 code=404，超出数据范围 code=403
     * @apiNote DELETE /party/profile/{id}（需登录且拥有 party:profile:delete 权限）
     */
    @SaCheckPermission("party:profile:delete")
    @OperationLog(module = "党团管理", action = "删除档案")
    @DeleteMapping("/profile/{id}")
    public Result<Void> deleteProfile(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除党团档案 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        partyService.deleteProfile(id);
        return Result.success();
    }

    /**
     * 彻底删除党团档案（物理删除）
     *
     * 权限要求：需登录且拥有 party:profile:delete 权限（仅院长/管理员）。
     *
     * @param id 档案 ID（路径参数，必填，≥1）
     * @return 统一返回体（data 恒为 null）；档案不存在 code=404
     * @apiNote DELETE /party/profile/{id}/hard（需登录且拥有 party:profile:delete 权限）
     */
    @SaCheckPermission("party:profile:delete")
    @OperationLog(module = "党团管理", action = "彻底删除档案")
    @DeleteMapping("/profile/{id}/hard")
    public Result<Void> deleteProfileHard(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[彻底删除党团档案 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        partyService.deleteProfileHard(id);
        return Result.success();
    }
}
