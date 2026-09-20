package com.kk.stumanager.modules.party.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.party.dto.PartyApplyCreate;
import com.kk.stumanager.modules.party.dto.PartyMaterialAuditCreate;
import com.kk.stumanager.modules.party.dto.PartyMaterialCreate;
import com.kk.stumanager.modules.party.dto.PartyMaterialUpdate;
import com.kk.stumanager.modules.party.dto.PartyProfileCreate;
import com.kk.stumanager.modules.party.dto.PartyProfileQuery;
import com.kk.stumanager.modules.party.entity.PartyStage;
import com.kk.stumanager.modules.party.service.PartyService;
import com.kk.stumanager.modules.party.vo.PartyDevelopDetailVO;
import com.kk.stumanager.modules.party.vo.PartyProfileVO;
import com.kk.stumanager.modules.party.vo.PartyStepDictVO;
import com.kk.stumanager.modules.party.vo.PartyStageVO;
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

import java.util.List;
import java.util.Arrays;
import cn.dev33.satoken.annotation.SaCheckRole;
import com.kk.stumanager.modules.party.entity.PartyProfile;
import org.springframework.web.bind.annotation.RequestParam;
import com.kk.stumanager.modules.party.entity.PartyDevMaterial;

/** 党团档案 */
@Slf4j
@Validated
@RestController
@RequestMapping("/party")
public class PartyController {

    private final PartyService partyService;

    public PartyController(PartyService partyService) {
        this.partyService = partyService;
    }

    // 权限：需登录（字典是流程页面的公共底料，学生/教师都要渲染步骤清单）。
    /**
     * 查询发展步骤字典
     *
     * 入党发展 39 步全量返回，按阶段与阶段内排序升序。
     *
     * @return 统一返回体，data 为步骤字典数组（无数据时为空数组）
     */
    @SaCheckLogin
    @GetMapping("/step/list")
    public Result<List<PartyStepDictVO>> stepList(HttpServletRequest request) {
        log.info("用户[{}] 请求[查询发展步骤字典], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(partyService.stepList());
    }

    // 权限：仅需登录——阶段文案是枚举事实源，任何登录用户（含学生看自己的流程）都需要它。
    /**
     * 查询入党发展阶段字典
     *
     * 返回 6 个阶段的码与文案（含"正式党员"终态），供前端做阶段筛选、建档起始阶段与流程步骤条。
     *
     * @return 统一返回体，data 为 PartyStageVO 数组（code/text/selectable，按阶段升序）
     */
    @SaCheckLogin
    @GetMapping("/stage/list")
    public Result<List<PartyStageVO>> stageList(HttpServletRequest request) {
        log.info("用户[{}] 请求[查询入党阶段字典], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(Arrays.stream(PartyStage.values()).map(PartyStageVO::from).toList());
    }

    // 权限：需登录且拥有 party:profile:list 权限（数据范围：admin 全量；教师本院/本班，学生仅本人）。
    /**
     * 查询入党流程详情
     *
     * 五阶段全量矩阵：阶段状态 + 步骤清单 + 各步材料（含未到阶段的历史纠正材料）。
     *
     * @param profileId 党团档案 ID（路径参数，必填，≥1，须为入党流程档案）
     * @return 统一返回体，data 为发展详情；档案不存在、非入党流程档案或超出数据范围 code=404（同文案防探测）
     */
    @SaCheckPermission("party:profile:list")
    @GetMapping("/develop/{profileId}")
    public Result<PartyDevelopDetailVO> developDetail(@PathVariable @Min(1) Long profileId,
                                                      HttpServletRequest request) {
        log.info("用户[{}] 请求[查询入党流程详情 profileId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), profileId, IPUtils.getClientIp(request));
        return Result.success(partyService.developDetail(profileId));
    }

    // 权限：需登录且拥有 party:my:develop 权限（学生本人，登录态取人）。
    /**
     * 查询我的入党流程
     *
     * 与教师端详情同一数据结构；无入党流程档案返回 null 而非 404，前端据此显示"递交入党申请书"入口。
     *
     * @return 统一返回体，data 为发展详情；本人无入党流程档案时 data 为 null
     */
    @SaCheckPermission("party:my:develop")
    @GetMapping("/my/develop")
    public Result<PartyDevelopDetailVO> myDevelop(HttpServletRequest request) {
        log.info("用户[{}] 请求[查询我的入党流程], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(partyService.myDevelop());
    }

    // 权限：需登录且拥有 party:my:league 权限（学生本人，登录态取人）。
    /**
     * 查询我的团员档案
     *
     * @return 统一返回体，data 为团员档案（含推导身份文案）；本人无团员档案时 data 为 null
     */
    @SaCheckPermission("party:my:league")
    @GetMapping("/my/league")
    public Result<PartyProfileVO> myLeague(HttpServletRequest request) {
        log.info("用户[{}] 请求[查询我的团员档案], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(partyService.myLeague());
    }

    // 权限：需登录且拥有 party:apply:submit 权限（学生本人）。
    /**
     * 递交入党申请书
     *
     * 三步一体：创建入党流程档案 + 初始化阶段1流程行 + 图片登记为「入党申请书」步骤材料。
     *
     * @param dto 入参（JSON 请求体，@Valid 校验）：imageUrl 申请书图片地址（必填，须为系统上传接口返回地址）、
     *            title 材料标题（可空，默认「入党申请书」）
     * @return 统一返回体，data 为新建档案 ID；已有入党流程档案 code=400"已提交过入党申请"；
     *         图片地址非法/非学生本人 code=400/403
     */
    @SaCheckPermission("party:apply:submit")
    @OperationLog(module = "党团管理", action = "递交入党申请书")
    @PostMapping("/apply")
    public Result<Long> apply(@RequestBody @Valid PartyApplyCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[递交入党申请书], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(partyService.apply(dto));
    }

    // 权限：需登录且拥有 party:material:add 权限（学生限本人当前阶段；教师本院全部阶段代传）。
    /**
     * 上传发展材料
     *
     * 一步多图（每步 ≤9 张）；同档案同步骤禁止重复图片；地址过白名单校验后入库。
     *
     * @param dto 入参（JSON 请求体，@Valid 校验）：profileId 党团档案ID（必填）、stepId 步骤ID（必填）、
     *            imageUrl 图片地址（必填，须为系统上传接口返回地址）、title 材料标题（可空默认步骤名）
     * @return 统一返回体，data 为新上传材料 ID；档案/步骤不存在 code=404；
     *         非当前阶段、重复图、超 9 张、地址非法 code=400
     */
    @SaCheckPermission("party:material:add")
    @OperationLog(module = "党团管理", action = "上传发展材料")
    @PostMapping("/material")
    public Result<Long> addMaterial(@RequestBody @Valid PartyMaterialCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[上传发展材料 profileId={} stepId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getProfileId(), dto.getStepId(), IPUtils.getClientIp(request));
        return Result.success(partyService.addMaterial(dto));
    }

    // 权限：需登录且拥有 party:material:edit 权限（学生限本人当前阶段未过审材料；教师不限）。
    /**
     * 编辑发展材料
     *
     * 换图会把该材料重置回"待审核"（旧图审核痕迹对新图无效）。
     *
     * @param id  材料 ID（路径参数，必填，≥1）
     * @param dto 入参（JSON 请求体，@Valid 校验）：imageUrl 新图片地址（可空）、title 新标题（可空），至少传一项
     * @return 统一返回体（data 恒为 null）；材料/档案不存在或越权 code=404；
     *         非当前阶段、已过审材料、重复图、地址非法 code=400
     */
    @SaCheckPermission("party:material:edit")
    @OperationLog(module = "党团管理", action = "编辑发展材料")
    @PutMapping("/material/{id}")
    public Result<Void> updateMaterial(@PathVariable @Min(1) Long id,
                                       @RequestBody @Valid PartyMaterialUpdate dto,
                                       HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑发展材料 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        partyService.updateMaterial(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 party:material:delete 权限（学生限本人当前阶段未过审材料；教师不限）。
    /**
     * 删除发展材料
     *
     * 软删除，审核痕迹留在库里可追溯。
     *
     * @param id 材料 ID（路径参数，必填，≥1）
     * @return 统一返回体（data 恒为 null）；材料/档案不存在或越权 code=404；
     *         学生删非当前阶段或已过审材料 code=400
     */
    @SaCheckPermission("party:material:delete")
    @OperationLog(module = "党团管理", action = "删除发展材料")
    @DeleteMapping("/material/{id}")
    public Result<Void> deleteMaterial(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除发展材料 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        partyService.deleteMaterial(id);
        return Result.success();
    }

    // 权限：需登录且拥有 party:material:audit 权限（书记/院长/辅导员本院）。
    /**
     * 审核发展材料
     *
     * 通过=计入阶段完成度；打回必填意见并把所属阶段自动退回"进行中"（学生恢复可改）。
     *
     * @param id  材料 ID（路径参数，必填，≥1）
     * @param dto 入参（JSON 请求体，@Valid 校验）：pass 是否通过（必填）、opinion 审核意见（打回必填，≤200 字）
     * @return 统一返回体（data 恒为 null）；材料/档案不存在或越权 code=404；无审核权限 code=403；打回缺意见 code=400
     */
    @SaCheckPermission("party:material:audit")
    @OperationLog(module = "党团管理", action = "审核发展材料")
    @PutMapping("/material/{id}/audit")
    public Result<Void> auditMaterial(@PathVariable @Min(1) Long id,
                                      @RequestBody @Valid PartyMaterialAuditCreate dto,
                                      HttpServletRequest request) {
        log.info("用户[{}] 请求[审核发展材料 id={} pass={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, dto.getPass(), IPUtils.getClientIp(request));
        partyService.auditMaterial(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 party:process:apply 权限（学生本人提交）；教师侧以 party:material:audit 权限点放行（代提交）。
    /**
     * 提交阶段审核
     *
     * 校验当前阶段全部"计入必答"步骤各 ≥1 张材料后，阶段状态 CAS 0进行中→1已提交待审。
     * 教师端授权矩阵不发 125 按钮点（学生菜单），故以"或"方式放行持有材料审核权限的教师——
     * 与 Service 层教师侧判定（party:material:audit）同口径。
     *
     * @param profileId 党团档案 ID（路径参数，必填，≥1）
     * @return 统一返回体（data 恒为 null）；档案不存在或越权 code=404；
     *         无进行中阶段、已提交过 code=400；材料不齐 code=400，消息带缺项清单（如"材料未齐全：谈话、入党申请人公示"）
     */
    @SaCheckPermission(value = {"party:process:apply", "party:material:audit"}, mode = SaMode.OR)
    @OperationLog(module = "党团管理", action = "提交阶段审核")
    @PutMapping("/process/{profileId}/submit")
    public Result<Void> submitStage(@PathVariable @Min(1) Long profileId, HttpServletRequest request) {
        log.info("用户[{}] 请求[提交阶段审核 profileId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), profileId, IPUtils.getClientIp(request));
        partyService.submitStage(profileId);
        return Result.success();
    }

    // 权限：需登录且拥有 party:process:advance 权限（书记本院/院长）。
    /**
     * 推进入党流程
     *
     * 前置：当前阶段已提交待审且必答步骤每张材料全部过审；完成后开下一阶段行（阶段5推完即毕业，不再开行）。
     *
     * @param profileId 党团档案 ID（路径参数，必填，≥1）
     * @return 统一返回体（data 恒为 null）；档案不存在或跨院 code=404（防探测同文案）；
     *         未提交审核、材料未全过审 code=400（缺项消息如"以下材料未审核通过：谈话、入党申请人公示"）；
     *         并发已推进 code=400"该阶段已被推进，请刷新后重试"
     */
    @SaCheckPermission("party:process:advance")
    @OperationLog(module = "党团管理", action = "推进入党流程")
    @PutMapping("/process/{profileId}/advance")
    public Result<Void> advance(@PathVariable @Min(1) Long profileId, HttpServletRequest request) {
        log.info("用户[{}] 请求[推进入党流程 profileId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), profileId, IPUtils.getClientIp(request));
        partyService.advance(profileId);
        return Result.success();
    }

    // 权限：需登录且拥有 party:profile:add 权限（辅导员本班/书记本院/管理员）。
    /**
     * 党团员建档
     *
     * 同事务创建档案；入党流程档案（profileType=1，学生）同步初始化起始阶段流程行。
     *
     * @param dto 建档入参（JSON 请求体，@Valid 校验）：personType 人员类型（可空，默认 2 学生）、
     *            studentId 学生档案ID（personType=2 时必填）、userId 教师账号ID（personType=1 时必填）、
     *            profileType 档案类型 1入党流程 3团员（可空，默认 3 团员；2 已停用）、
     *            branchName 支部名称（可空，≤100 字）、
     *            joinDate 入团/入党日期（可空，yyyy-MM-dd）、remark 备注（可空，≤500 字）、
     *            currentStage 起始阶段 1~5，6=直接录为正式党员（可空，默认 1；仅入党流程档案生效）
     * @return 统一返回体，data 为新档案 ID；档案类型 2 停用 code=400；同类型档案已存在 code=400
     */
    @SaCheckPermission("party:profile:add")
    @OperationLog(module = "党团管理", action = "党团员建档")
    @PostMapping("/profile")
    public Result<Long> createProfile(@RequestBody @Valid PartyProfileCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[党团员建档 studentId={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getStudentId(), IPUtils.getClientIp(request));
        return Result.success(partyService.createProfile(dto));
    }

    // 权限：需登录且拥有 party:profile:list 权限。 数据范围：院长/书记本院、辅导员本班、学生本人。
    /**
     * 分页查询党团档案
     *
     * 党员管理页传 profileType=1、团员管理页传 profileType=3；"身份"列取推导值 derivedIdentityText。
     *
     * @param query 查询条件（全部可空）：keyword 学生姓名模糊、profileType 档案类型 1入党流程 3团员、
     *              personType 人员类型 1教师 2学生、currentStage 当前阶段筛选 1~6、currentStageStatus 阶段状态筛选 0/1/2、
     *              filterCollegeId 学院筛选、filterClassId 班级筛选、
     *              pageNum 页码（小于 1 时按 1 处理）、pageSize 每页条数（默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为党团档案
     *         （含当前阶段/阶段状态/finished、推导身份 derivedIdentityText 与材料进度 stageProgressText）
     */
    @SaCheckPermission("party:profile:list")
    @GetMapping("/profile/page")
    public Result<PageResult<PartyProfileVO>> profilePage(@ModelAttribute PartyProfileQuery query,
                                                          HttpServletRequest request) {
        log.info("用户[{}] 请求[党团档案分页 profileType={} stage={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getProfileType(), query.getCurrentStage(), IPUtils.getClientIp(request));
        return Result.success(partyService.profilePage(query));
    }

    // 权限：需登录且拥有 party:profile:list 权限。
    /**
     * 查询支部下拉选项
     *
     * 已存在支部名称去重。
     *
     * @return 统一返回体，data 为支部名称字符串数组（无数据时为空数组）
     */
    @SaCheckPermission("party:profile:list")
    @GetMapping("/branch/options")
    public Result<List<String>> branchOptions(HttpServletRequest request) {
        log.info("用户[{}] 请求[支部下拉选项], IP地址为 {}",
                StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(partyService.branchOptions());
    }

    // 权限：需登录且拥有 party:profile:update 权限（辅导员本班 / 书记·院长本院）。
    /**
     * 编辑党团档案
     *
     * 可修改档案类型、支部、入团/入党日期、备注；类型改为入党流程时自动补开阶段1流程行。
     *
     * @param id  档案 ID（路径参数，必填，≥1）
     * @param dto 编辑入参，字段同建档：personType 人员类型、studentId 学生档案ID、
     *            userId 教师账号ID、profileType 档案类型 1入党流程 3团员（2 已停用）、branchName 支部名称（≤100 字）、
     *            joinDate 入团/入党日期（yyyy-MM-dd）、remark 备注（≤500 字）、
     *            currentStage 起始阶段 1~6
     * @return 统一返回体（data 恒为 null）；档案不存在 code=404，超出数据范围 code=403，档案类型 2 停用 code=400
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

    // 权限：需登录且拥有 party:profile:delete 权限。
    /**
     * 软删除党团档案
     *
     * @param id 档案 ID（路径参数，必填，≥1）
     * @return 统一返回体（data 恒为 null）；档案不存在或已删除 code=404，超出数据范围 code=403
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

    // 权限：需登录且拥有 party:profile:delete 权限（仅院长/管理员）。
    /**
     * 彻底删除党团档案
     *
     * 物理删除，不可恢复。
     *
     * @param id 档案 ID（路径参数，必填，≥1）
     * @return 统一返回体（data 恒为 null）；档案不存在 code=404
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

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 党团档案回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/profile/recycle/page")
    public Result<PageResult<PartyProfile>> recyclePartyProfilePage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[党团档案回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(partyService.recyclePartyProfilePage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 党团档案回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "党团档案", action = "回收站恢复")
    @PutMapping("/profile/recycle/{id}/restore")
    public Result<Void> restorePartyProfile(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[党团档案回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        partyService.restorePartyProfile(id);
        return Result.success();
    }


    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 党团档案回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/material/recycle/page")
    public Result<PageResult<PartyDevMaterial>> recyclePartyDevMaterialPage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[党团档案回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(partyService.recyclePartyDevMaterialPage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 党团档案回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "党团档案", action = "回收站恢复")
    @PutMapping("/material/recycle/{id}/restore")
    public Result<Void> restorePartyDevMaterial(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[党团档案回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        partyService.restorePartyDevMaterial(id);
        return Result.success();
    }

}
