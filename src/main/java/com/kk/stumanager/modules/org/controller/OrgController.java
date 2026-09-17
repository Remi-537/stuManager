package com.kk.stumanager.modules.org.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.org.dto.OrgApplyCreate;
import com.kk.stumanager.modules.org.dto.OrgApplyQuery;
import com.kk.stumanager.modules.org.dto.OrgApplyReject;
import com.kk.stumanager.modules.org.dto.OrgMemberApplyCreate;
import com.kk.stumanager.modules.org.dto.OrgMemberApplyQuery;
import com.kk.stumanager.modules.org.dto.OrgMemberCreate;
import com.kk.stumanager.modules.org.dto.OrgMemberQuery;
import com.kk.stumanager.modules.org.dto.OrgMemberUpdate;
import com.kk.stumanager.modules.org.dto.OrgUnitCreate;
import com.kk.stumanager.modules.org.service.OrgService;
import com.kk.stumanager.modules.org.vo.MyOrgVO;
import com.kk.stumanager.modules.org.vo.OrgApplyVO;
import com.kk.stumanager.modules.org.vo.OrgMemberApplyVO;
import com.kk.stumanager.modules.org.vo.OrgMemberVO;
import com.kk.stumanager.modules.org.vo.OrgUnitTreeVO;
import com.kk.stumanager.modules.org.vo.OrgUnitVO;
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
import cn.dev33.satoken.annotation.SaCheckRole;
import com.kk.stumanager.modules.org.entity.OrgUnit;
import org.springframework.web.bind.annotation.RequestParam;
import com.kk.stumanager.modules.org.entity.OrgMember;

/** 社团与学生会 */
@Slf4j
@Validated
@RestController
@RequestMapping("/org")
public class OrgController {

    private final OrgService orgService;

    public OrgController(OrgService orgService) {
        this.orgService = orgService;
    }

    // ===== 组织（浏览 + 维护）=====

    // 权限：需登录且拥有 org:list 权限（全员可见本院组织树，admin 全量）。
    /**
     * 组织树查询
     *
     * 平铺查回后按 parent_id 组装成 children 嵌套；除 admin 外只返回本院组织（院级口径）。
     *
     * @return 统一返回体，data 为顶层组织列表（children 嵌套下级，叶子 children 为空列表）
     */
    @SaCheckPermission("org:list")
    @GetMapping("/unit/tree")
    public Result<List<OrgUnitTreeVO>> tree(HttpServletRequest request) {
        log.info("用户[{}] 请求[组织树查询], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(orgService.unitTree());
    }

    // 权限：需登录且拥有 org:list 权限；跨院组织返回 404（防 ID 探测）。
    /**
     * 组织详情查询
     *
     * @param id 组织 ID（路径参数，≥1）
     * @return 统一返回体，data 为 OrgUnitVO（含学院名/负责人拼接/在册人数）；不存在或跨院 code=404
     */
    @SaCheckPermission("org:list")
    @GetMapping("/unit/{id}")
    public Result<OrgUnitVO> detail(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[组织详情查询 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(orgService.unitDetail(id));
    }

    // 权限：需登录且拥有 org:manage 权限（本院 secretary/student_admin/admin）；负责人走申请流程不能直接建。
    /**
     * 新建组织
     *
     * @param dto 组织入参（JSON 请求体）：unitName 必填（同学院不可重名）；unitType 必填（1社团 2学生会）；
     *            unitCode 可空（自动生成）；parentId 可空（0=顶层，部门挂学生会）；collegeId 可空（取操作人本院）；
     *            advisor/description/foundedDate/sort 可空
     * @return 统一返回体，data 为新组织 ID；编号或同名冲突 code=400；无权创建 code=403
     */
    @SaCheckPermission("org:manage")
    @OperationLog(module = "社团与学生会", action = "新建组织")
    @PostMapping("/unit")
    public Result<Long> createUnit(@RequestBody @Valid OrgUnitCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新建组织 name={}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getUnitName(), IPUtils.getClientIp(request));
        return Result.success(orgService.createUnit(dto));
    }

    // 权限：需登录且拥有 org:manage 权限（本院管理者，或本组织正职/团委副书记——副职不能改组织信息）。
    /**
     * 编辑组织
     *
     * @param id 组织 ID（路径参数，≥1）
     * @param dto 组织入参（JSON 请求体）：unitName 必填；advisor/description/foundedDate/sort 可空；
     *            编号/类型/上级/学院建后不可改
     * @return 统一返回体，data 恒为 null；同名冲突 code=400；非本院/非本组织正职 code=403
     */
    @SaCheckPermission("org:manage")
    @OperationLog(module = "社团与学生会", action = "编辑组织")
    @PutMapping("/unit/{id}")
    public Result<Void> updateUnit(@PathVariable @Min(1) Long id,
                                   @RequestBody @Valid OrgUnitCreate dto,
                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑组织 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        orgService.updateUnit(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 org:manage 权限（仅院级管理者）；须无子组织且无在册成员。
    /**
     * 删除组织
     *
     * @param id 组织 ID（路径参数，≥1）
     * @return 统一返回体，data 恒为 null；有子组织/在册成员 code=400；非院级管理者 code=403
     */
    @SaCheckPermission("org:manage")
    @OperationLog(module = "社团与学生会", action = "删除组织")
    @DeleteMapping("/unit/{id}")
    public Result<Void> deleteUnit(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除组织 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        orgService.deleteUnit(id);
        return Result.success();
    }

    // 权限：需登录且拥有 org:manage 权限（仅院级管理者）；成员全部置退出（同一事务）。
    /**
     * 解散组织
     *
     * @param id 组织 ID（路径参数，≥1）
     * @return 统一返回体，data 恒为 null；已解散 code=400；非院级管理者 code=403
     */
    @SaCheckPermission("org:manage")
    @OperationLog(module = "社团与学生会", action = "解散组织")
    @PutMapping("/unit/{id}/dissolve")
    public Result<Void> dissolveUnit(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[解散组织 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        orgService.dissolveUnit(id);
        return Result.success();
    }

    // ===== 成员 =====

    // 权限：需登录且拥有 org:member:list 权限（院级限本院；本组织正职/副职/团委副书记可看）。
    /**
     * 成员分页查询
     *
     * @param id 组织 ID（路径参数，≥1）
     * @param query 查询条件（查询参数，均可空）：keyword 姓名/学号模糊；status 状态（1在册 2已退出）；
     *              pageNum 页码；pageSize 每页条数
     * @return 统一返回体，data 为 {total, records}，records 为 OrgMemberVO（含姓名/学号/班级/身份）；
     *         跨院或非本组织管理身份 code=403
     */
    @SaCheckPermission("org:member:list")
    @GetMapping("/unit/{id}/member/page")
    public Result<PageResult<OrgMemberVO>> memberPage(@PathVariable @Min(1) Long id,
                                                      @ModelAttribute OrgMemberQuery query,
                                                      HttpServletRequest request) {
        log.info("用户[{}] 请求[成员分页查询 unit={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(orgService.memberPage(id, query));
    }

    // 权限：需登录且拥有 org:member:manage 权限（本组织正职/团委副书记或院级管理者——副职不能增删成员）。
    /**
     * 添加组织成员
     *
     * @param id 组织 ID（路径参数，≥1）
     * @param dto 成员入参（JSON 请求体）：studentId 必填；memberRole 必填（1正职 2副职 3团委副书记 4干事 5成员）；
     *            joinDate 可空（默认今天）；remark 可空
     * @return 统一返回体，data 为新成员行 ID；重复入册 code=400；非本组织管理者 code=403
     */
    @SaCheckPermission("org:member:manage")
    @OperationLog(module = "社团与学生会", action = "添加组织成员")
    @PostMapping("/unit/{id}/member")
    public Result<Long> addMember(@PathVariable @Min(1) Long id,
                                  @RequestBody @Valid OrgMemberCreate dto,
                                  HttpServletRequest request) {
        log.info("用户[{}] 请求[添加组织成员 unit={} student={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, dto.getStudentId(), IPUtils.getClientIp(request));
        return Result.success(orgService.addMember(id, dto));
    }

    // 权限：需登录且拥有 org:member:manage 权限（本组织正职/团委副书记或院级管理者）。
    /**
     * 编辑组织成员
     *
     * @param id 成员行 ID（路径参数，≥1）
     * @param dto 成员入参（JSON 请求体）：memberRole 可空（1~5）；status 可空（1在册 2已退出，置 2 回填退出日期）；
     *            remark 可空
     * @return 统一返回体，data 恒为 null；成员行不存在 code=404；非本组织管理者 code=403
     */
    @SaCheckPermission("org:member:manage")
    @OperationLog(module = "社团与学生会", action = "编辑组织成员")
    @PutMapping("/member/{id}")
    public Result<Void> updateMember(@PathVariable @Min(1) Long id,
                                     @RequestBody @Valid OrgMemberUpdate dto,
                                     HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑组织成员 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        orgService.updateMember(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 org:member:manage 权限（本组织正职/团委副书记或院级管理者）。
    /**
     * 删除组织成员
     *
     * @param id 成员行 ID（路径参数，≥1）
     * @return 统一返回体，data 恒为 null；成员行不存在 code=404；非本组织管理者 code=403
     */
    @SaCheckPermission("org:member:manage")
    @OperationLog(module = "社团与学生会", action = "删除组织成员")
    @DeleteMapping("/member/{id}")
    public Result<Void> deleteMember(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除组织成员 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        orgService.deleteMember(id);
        return Result.success();
    }

    // ===== 我的组织 / 申请与审批 =====

    // 权限：需登录且拥有 org:my 权限；无学生档案返回空列表（不是错误）。
    /**
     * 我的组织查询
     *
     * @return 统一返回体，data 为 MyOrgVO 列表（组织信息 + 我的身份 + 在册人数）
     */
    @SaCheckPermission("org:my")
    @GetMapping("/my")
    public Result<List<MyOrgVO>> my(HttpServletRequest request) {
        log.info("用户[{}] 请求[我的组织查询], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(orgService.myOrgs());
    }

    // 权限：需登录且拥有 org:apply 权限（学生/学生管理员/社团负责人）；归属学院由服务端从档案推导。
    /**
     * 提交组织申请
     *
     * @param dto 申请入参（JSON 请求体）：applyType 必填（1成立 2解散）；reason 必填（≤500 字）；
     *            成立时 unitType/unitName 必填、parentId 可空（挂学生会）；解散时 targetUnitId 必填
     *            （须为申请人任正职的组织）
     * @return 统一返回体，data 为新申请 ID；同名组织已存在 code=400；非正职发起解散 code=403
     */
    @SaCheckPermission("org:apply")
    @OperationLog(module = "社团与学生会", action = "提交组织申请")
    @PostMapping("/apply")
    public Result<Long> submitApply(@RequestBody @Valid OrgApplyCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[提交组织申请 type={}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getApplyType(), IPUtils.getClientIp(request));
        return Result.success(orgService.submitApply(dto));
    }

    // 权限：需登录且拥有 org:apply 权限；只返回本人申请。
    /**
     * 我的申请查询
     *
     * @param query 查询条件（查询参数，均可空）：applyType 类型（1成立 2解散）；status 状态（0待审批 1通过 2驳回 3撤回）；
     *              pageNum 页码；pageSize 每页条数
     * @return 统一返回体，data 为 {total, records}，records 为 OrgApplyVO（含审批人/意见/状态文案）
     */
    @SaCheckPermission("org:apply")
    @GetMapping("/apply/page")
    public Result<PageResult<OrgApplyVO>> myApplyPage(@ModelAttribute OrgApplyQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[我的申请查询], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(orgService.myApplyPage(query));
    }

    // 权限：需登录且拥有 org:approve 权限（本院团委 secretary；admin 全量）。
    /**
     * 待审申请查询
     *
     * @param query 查询条件（查询参数，均可空）：applyType 类型；status 状态（不传=全部，前端常传 0 只看待审批）；
     *              pageNum 页码；pageSize 每页条数
     * @return 统一返回体，data 为 {total, records}，records 为 OrgApplyVO；非审批角色 code=403
     */
    @SaCheckPermission("org:approve")
    @GetMapping("/apply/audit/page")
    public Result<PageResult<OrgApplyVO>> auditApplyPage(@ModelAttribute OrgApplyQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[待审申请查询], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(orgService.auditApplyPage(query));
    }

    // 权限：需登录且拥有 org:approve 权限（本院团委 secretary；admin 全量）；本院之外 code=403。
    /**
     * 审批组织申请
     *
     * @param id 申请 ID（路径参数，≥1）
     * @return 统一返回体，data 恒为 null；成立副作用=建组织+申请人成为正职，解散副作用=组织解散+成员退出；
     *         非待审批状态或已被处理 code=400
     */
    @SaCheckPermission("org:approve")
    @OperationLog(module = "社团与学生会", action = "审批组织申请")
    @PutMapping("/apply/{id}/approve")
    public Result<Void> approveApply(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[审批组织申请 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        orgService.approveApply(id);
        return Result.success();
    }

    // 权限：需登录且拥有 org:approve 权限（本院团委 secretary；admin 全量）；意见必填。
    /**
     * 驳回组织申请
     *
     * @param id 申请 ID（路径参数，≥1）
     * @param dto 驳回入参（JSON 请求体）：opinion 必填（≤255 字，申请人可见）
     * @return 统一返回体，data 恒为 null；非待审批状态或已被处理 code=400
     */
    @SaCheckPermission("org:approve")
    @OperationLog(module = "社团与学生会", action = "驳回组织申请")
    @PutMapping("/apply/{id}/reject")
    public Result<Void> rejectApply(@PathVariable @Min(1) Long id,
                                    @RequestBody @Valid OrgApplyReject dto,
                                    HttpServletRequest request) {
        log.info("用户[{}] 请求[驳回组织申请 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        orgService.rejectApply(id, dto);
        return Result.success();
    }

    // ===== 入社 / 任职申请 =====

    // 权限：需登录且拥有 org:apply 权限（学生/学生管理员/社团负责人）；申请人由登录态推导。
    /**
     * 提交入社任职申请
     *
     * @param dto 申请入参（JSON 请求体）：applyType 必填（1入社 2任职）；unitId 必填（可选喜欢的部门）；
     *            reason 必填；任职时 targetRole 必填（1正职 2副职 3团委副书记）
     * @return 统一返回体，data 为新申请 ID；重复申请/已在册/无学生档案 code=400
     */
    @SaCheckPermission("org:apply")
    @OperationLog(module = "社团与学生会", action = "提交入社任职申请")
    @PostMapping("/apply/member")
    public Result<Long> submitMemberApply(@RequestBody @Valid OrgMemberApplyCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[提交入社任职申请 type={} unit={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getApplyType(), dto.getUnitId(), IPUtils.getClientIp(request));
        return Result.success(orgService.submitMemberApply(dto));
    }

    // 权限：需登录且拥有 org:apply 权限；只返回本人申请。
    /**
     * 我的入社任职申请
     *
     * @param query 查询条件（查询参数，均可空）：applyType 类型（1入社 2任职）；status 状态（0待审批 1通过 2驳回）；
     *              pageNum 页码；pageSize 每页条数
     * @return 统一返回体，data 为 {total, records}，records 为 OrgMemberApplyVO（含组织/身份/审批信息）
     */
    @SaCheckPermission("org:apply")
    @GetMapping("/apply/member/page")
    public Result<PageResult<OrgMemberApplyVO>> myMemberApplyPage(@ModelAttribute OrgMemberApplyQuery query,
                                                                  HttpServletRequest request) {
        log.info("用户[{}] 请求[我的入社任职申请], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(orgService.myMemberApplyPage(query));
    }

    // 权限：需登录且拥有 org:member:manage 权限（组织管理身份按所管组织；院级按本院；admin 全量）。
    /**
     * 待审成员申请查询
     *
     * @param query 查询条件（查询参数，均可空）：applyType 类型；status 状态（不传=全部，前端常传 0）；
     *              pageNum 页码；pageSize 每页条数
     * @return 统一返回体，data 为 {total, records}，records 为 OrgMemberApplyVO；非管理身份看不到数据
     */
    @SaCheckPermission("org:member:manage")
    @GetMapping("/apply/member/audit/page")
    public Result<PageResult<OrgMemberApplyVO>> auditMemberApplyPage(@ModelAttribute OrgMemberApplyQuery query,
                                                                     HttpServletRequest request) {
        log.info("用户[{}] 请求[待审成员申请查询], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(orgService.auditMemberApplyPage(query));
    }

    // 权限：需登录且拥有 org:member:manage 权限；入社=管理身份或院级，任职=正职/团委副书记或院级（副职不能批）。
    /**
     * 审批成员申请
     *
     * @param id 申请 ID（路径参数，≥1）
     * @return 统一返回体，data 恒为 null；入社副作用=自动入册（成员），任职副作用=身份变更+补绑角色；
     *         非待审批状态或已被处理 code=400
     */
    @SaCheckPermission("org:member:manage")
    @OperationLog(module = "社团与学生会", action = "审批成员申请")
    @PutMapping("/apply/member/{id}/approve")
    public Result<Void> approveMemberApply(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[审批成员申请 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        orgService.approveMemberApply(id);
        return Result.success();
    }

    // 权限：需登录且拥有 org:member:manage 权限；意见必填。
    /**
     * 驳回成员申请
     *
     * @param id 申请 ID（路径参数，≥1）
     * @param dto 驳回入参（JSON 请求体）：opinion 必填（≤255 字，申请人可见）
     * @return 统一返回体，data 恒为 null；非待审批状态或已被处理 code=400
     */
    @SaCheckPermission("org:member:manage")
    @OperationLog(module = "社团与学生会", action = "驳回成员申请")
    @PutMapping("/apply/member/{id}/reject")
    public Result<Void> rejectMemberApply(@PathVariable @Min(1) Long id,
                                          @RequestBody @Valid OrgApplyReject dto,
                                          HttpServletRequest request) {
        log.info("用户[{}] 请求[驳回成员申请 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        orgService.rejectMemberApply(id, dto);
        return Result.success();
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 社团与学生会回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/unit/recycle/page")
    public Result<PageResult<OrgUnit>> recycleOrgUnitPage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[社团与学生会回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(orgService.recycleOrgUnitPage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 社团与学生会回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "社团与学生会", action = "回收站恢复")
    @PutMapping("/unit/recycle/{id}/restore")
    public Result<Void> restoreOrgUnit(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[社团与学生会回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        orgService.restoreOrgUnit(id);
        return Result.success();
    }


    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 社团与学生会回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/member/recycle/page")
    public Result<PageResult<OrgMember>> recycleOrgMemberPage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[社团与学生会回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(orgService.recycleOrgMemberPage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 社团与学生会回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "社团与学生会", action = "回收站恢复")
    @PutMapping("/member/recycle/{id}/restore")
    public Result<Void> restoreOrgMember(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[社团与学生会回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        orgService.restoreOrgMember(id);
        return Result.success();
    }

}