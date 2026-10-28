package com.kk.stumanager.modules.keyed.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.keyed.dto.KeyedCaseCreate;
import com.kk.stumanager.modules.keyed.dto.KeyedCaseQuery;
import com.kk.stumanager.modules.keyed.dto.KeyedRecordCreate;
import com.kk.stumanager.modules.keyed.dto.KeyedResolveCreate;
import com.kk.stumanager.modules.keyed.service.KeyedService;
import com.kk.stumanager.modules.keyed.vo.KeyedCaseDetailVO;
import com.kk.stumanager.modules.keyed.vo.KeyedCaseVO;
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
import cn.dev33.satoken.annotation.SaCheckRole;
import com.kk.stumanager.modules.keyed.entity.KeyedStudent;
import org.springframework.web.bind.annotation.RequestParam;

/** 重点关注 */
@Slf4j
@Validated
@RestController
@RequestMapping("/keyed")
public class KeyedController {

    private final KeyedService keyedService;

    public KeyedController(KeyedService keyedService) {
        this.keyedService = keyedService;
    }

    // 权限：需登录且拥有 keyed:case:list 权限。
    /**
     * 分页查询重点档案
     *
     * 数据范围：院长/书记本院、辅导员本班；学生不可见。
     *
     * @param query 查询条件（URL 查询串，全部可空）：category 关注类别 1心理健康 2宗教信仰
     *              3身体疾病 4学业困难 5行为困难 6经济困难 7其他、level 关注等级 1一般 2重点 3紧急、
     *              status 状态 0在档 1已解除、keyword 学生姓名/学号/建档原因模糊、
     *              filterCollegeId 学院筛选、filterClassId 班级筛选、
     *              pageNum 页码（可空，小于 1 时按 1 处理）、pageSize 每页条数（可空，默认 10，上限 100）
     * @return 统一返回体，data 为 {total, records}，records 为 KeyedCaseVO（含类别/等级/状态文案）
     */
    @SaCheckPermission("keyed:case:list")
    @GetMapping("/page")
    public Result<PageResult<KeyedCaseVO>> page(@ModelAttribute KeyedCaseQuery query,
                                                HttpServletRequest request) {
        log.info("用户[{}] 请求[重点档案分页 category={} status={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), query.getCategory(), query.getStatus(),
                IPUtils.getClientIp(request));
        return Result.success(keyedService.page(query));
    }

    // 权限：需登录且拥有 keyed:case:list 权限，且档案在本人数据范围内。
    /**
     * 查询重点档案详情
     *
     * 返回档案主体信息 + 跟踪帮扶记录时间线（按帮扶时间正序）+ 建档附件。
     *
     * @param id 档案 ID（路径参数，必填，≥1）
     * @return 统一返回体，data 为 KeyedCaseDetailVO（主体信息 + records 跟踪时间线 + attachments 附件）；
     *         档案不存在或不在此人范围 code=404/403
     */
    @SaCheckPermission("keyed:case:list")
    @GetMapping("/{id}")
    public Result<KeyedCaseDetailVO> detail(@PathVariable @Min(1) Long id,
                                            HttpServletRequest request) {
        log.info("用户[{}] 请求[重点档案详情 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        return Result.success(keyedService.detail(id));
    }

    // 权限：需登录且拥有 keyed:case:add 权限（辅导员本班建档）。
    /**
     * 新建重点档案
     *
     * 同一学生同类别在档不允许重复建档；班级/学院由学生档案冗余带出。
     *
     * @param dto 建档入参（JSON 请求体，必填）：studentId 学生档案ID（必填）、
     *            category 关注类别 1心理健康 2宗教信仰 3身体疾病 4学业困难 5行为困难 6经济困难 7其他（必填）、
     *            level 关注等级 1一般 2重点 3紧急（必填）、reason 建档原因（必填，≤1000 字）、
     *            attachments 附件列表（可空，≤10 个；元素 name/url/size 由 /file/upload 返回）
     * @return 统一返回体，data 为新档案 ID（Long）；学生不存在 code=404；
     *         越权建档 code=403；同类别已在档 code=400
     */
    @SaCheckPermission("keyed:case:add")
    @OperationLog(module = "重点关注", action = "新建重点档案")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid KeyedCaseCreate dto,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[新建重点档案 student={} category={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getStudentId(), dto.getCategory(),
                IPUtils.getClientIp(request));
        return Result.success(keyedService.create(dto));
    }

    // 权限：需登录且拥有 keyed:case:update 权限。
    /**
     * 编辑重点档案
     *
     * 只能修改类别/等级/原因；关联学生不可改（解除后另建新档）。
     *
     * @param id  档案 ID（路径参数，必填，≥1）
     * @param dto 编辑入参（JSON 请求体，必填）：studentId 学生档案ID（必填，须与原档案一致）、
     *            category 关注类别（必填）、level 关注等级（必填）、reason 建档原因（必填）、
     *            attachments 附件列表（可空：null=不改动；数组含空数组=整体替换，≤10 个）
     * @return 统一返回体（data 恒为 null）；档案不存在 code=404；越权 code=403；
     *         改关联学生或换到已有同类在档类别 code=400
     */
    @SaCheckPermission("keyed:case:update")
    @OperationLog(module = "重点关注", action = "编辑重点档案")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id,
                               @RequestBody @Valid KeyedCaseCreate dto,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑重点档案 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        keyedService.update(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 keyed:case:resolve 权限（辅导员/书记）。
    /**
     * 解除重点档案
     *
     * 在档 → 已解除（终态，不可回退）；解除时必须写明原因。
     *
     * @param id  档案 ID（路径参数，必填，≥1；须为「在档」状态）
     * @param dto 解除入参（JSON 请求体，必填）：resolveReason 解除原因（必填，≤500 字）
     * @return 统一返回体（data 恒为 null）；档案不存在 code=404；已解除 code=400
     */
    @SaCheckPermission("keyed:case:resolve")
    @OperationLog(module = "重点关注", action = "解除重点档案")
    @PutMapping("/{id}/resolve")
    public Result<Void> resolve(@PathVariable @Min(1) Long id,
                                @RequestBody @Valid KeyedResolveCreate dto,
                                HttpServletRequest request) {
        log.info("用户[{}] 请求[解除重点档案 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        keyedService.resolve(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 keyed:case:delete 权限。
    /**
     * 删除重点档案
     *
     * 逻辑删除（deleted=1），列表不再展示。
     *
     * @param id 档案 ID（路径参数，必填，≥1）
     * @return 统一返回体（data 恒为 null）；档案不存在 code=404
     */
    @SaCheckPermission("keyed:case:delete")
    @OperationLog(module = "重点关注", action = "删除重点档案")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Min(1) Long id,
                               HttpServletRequest request) {
        log.info("用户[{}] 请求[删除重点档案 id={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        keyedService.delete(id);
        return Result.success();
    }

    // 权限：需登录且拥有 keyed:record:add 权限（辅导员/书记）。
    /**
     * 追加跟踪帮扶记录
     *
     * 仅「在档」档案可追加；记录 append-only，添加后不可修改删除。
     *
     * @param dto 记录入参（JSON 请求体，必填）：keyedId 档案ID（必填，≥1，须为在档状态）、
     *            recordTime 帮扶时间（必填）、content 帮扶内容（必填，≤1000 字）、
     *            effect 帮扶效果（可空，≤500 字）；帮扶人由登录态推导
     * @return 统一返回体，data 为新记录 ID（Long）；档案已解除 code=400
     */
    @SaCheckPermission("keyed:record:add")
    @OperationLog(module = "重点关注", action = "录入跟踪记录")
    @PostMapping("/record")
    public Result<Long> addRecord(@RequestBody @Valid KeyedRecordCreate dto,
                                  HttpServletRequest request) {
        log.info("用户[{}] 请求[录入跟踪记录 keyed={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), dto.getKeyedId(), IPUtils.getClientIp(request));
        return Result.success(keyedService.addRecord(dto));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 重点关注回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/recycle/page")
    public Result<PageResult<KeyedStudent>> recycleKeyedStudentPage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[重点关注回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(keyedService.recycleKeyedStudentPage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 重点关注回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "重点关注", action = "回收站恢复")
    @PutMapping("/recycle/{id}/restore")
    public Result<Void> restoreKeyedStudent(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[重点关注回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        keyedService.restoreKeyedStudent(id);
        return Result.success();
    }

}