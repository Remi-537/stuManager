package com.kk.stumanager.modules.student.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.student.dto.EduMajorCreate;
import com.kk.stumanager.modules.student.dto.EduMajorQuery;
import com.kk.stumanager.modules.student.service.EduMajorService;
import com.kk.stumanager.modules.student.vo.EduMajorVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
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
import com.kk.stumanager.modules.student.entity.EduMajor;
import org.springframework.web.bind.annotation.RequestParam;

/** 专业管理 */
@Slf4j
@RestController
@RequestMapping("/edu/major")
public class EduMajorController {

    private final EduMajorService eduMajorService;

    public EduMajorController(EduMajorService eduMajorService) {
        this.eduMajorService = eduMajorService;
    }

    // 权限：需登录且拥有 system:major:list 权限。
    /**
     * 分页查询专业
     *
     * @param query 分页查询条件（所有字段可空）：keyword 专业编码/名称模糊匹配；collegeId 所属学院 ID；
     *              pageNum 页码（默认 1）；pageSize 每页条数（默认 10）；
     *              deleted 删除状态（0正常 1已删除；当前接口仅返回未删除数据）
     * @return 统一返回体，data 为分页结果：total 总条数 + records `EduMajorVO` 列表（含 collegeName，联表带出）
     */
    @SaCheckPermission("system:major:list")
    @GetMapping("/page")
    public Result<PageResult<EduMajorVO>> page(@ModelAttribute EduMajorQuery query, HttpServletRequest request) {
        // 操作日志：谁（登录ID）+ 做什么 + 从哪来（IP）
        log.info("用户[{}] 请求[分页查询专业 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        // Controller 只转发，业务全在 Service
        return Result.success(eduMajorService.page(query));
    }

    // 权限：需登录且拥有 system:major:list 权限。
    /**
     * 按 ID 查询专业
     *
     * @param id 专业 ID（路径参数，必须为正整数）
     * @return 统一返回体，data 为 `EduMajorVO`（含学院名 collegeName）；不存在时 code=404
     */
    @SaCheckPermission("system:major:list")
    @GetMapping("/{id}")
    public Result<EduMajorVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询专业详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // Service 自带 404 兜底，这里直接包装成统一返回体
        return Result.success(eduMajorService.findById(id));
    }

    // 权限：需登录且拥有 system:major:add 权限。
    /**
     * 新增专业
     *
     * @param dto 专业入参（JSON，字段详见 `EduMajorCreate`）：majorCode 编码（必填，2~20 位，未删除记录内唯一，软删后可复用）；
     *            majorName 名称（必填，≤50 字）；collegeId 所属学院 ID（必填，学院必须存在）；
     *            sort 排序（可空，默认 0）；status 状态（0正常 1停用，默认 0）
     * @return 统一返回体，data 为新专业 ID；编码重复或学院不存在时 code=400
     */
    @SaCheckPermission("system:major:add")
    @OperationLog(module = "专业管理", action = "新增专业")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid EduMajorCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增专业 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getMajorCode(), IPUtils.getClientIp(request));
        // @Valid 触发 DTO 校验注解，失败由全局异常处理器转 400
        return Result.success(eduMajorService.create(dto));
    }

    // 权限：需登录且拥有 system:major:update 权限。专业编码不可修改，可调整所属学院。
    /**
     * 修改专业
     *
     * @param id  专业 ID（路径参数，必须为正整数）
     * @param dto 专业入参（JSON，字段同新增）：majorCode 编码仅作占位、不生效；
     *            majorName 名称（必填）、collegeId 所属学院（必填，可调整）、sort/status（可空）按需覆盖
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     */
    @SaCheckPermission("system:major:update")
    @OperationLog(module = "专业管理", action = "修改专业")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid EduMajorCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[修改专业 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // 修改类接口不返回数据，用 Result<Void> 表示「无业务数据」
        eduMajorService.update(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 system:major:delete 权限。专业下存在班级时 code=400。
    /**
     * 逻辑删除专业
     *
     * 逻辑删除：仅标记删除状态，记录仍保留。
     *
     * @param id 专业 ID（路径参数，必须为正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     */
    @SaCheckPermission("system:major:delete")
    @OperationLog(module = "专业管理", action = "删除专业")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除专业 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        eduMajorService.delete(id);
        return Result.success();
    }

    // 权限：需登录且拥有 system:major:delete 权限。操作不可恢复，前端需弹窗二次确认；专业下存在班级时 code=400。
    /**
     * 彻底删除专业
     *
     * 物理删除，无需先逻辑删除。
     *
     * @param id 专业 ID（路径参数，必须为正整数）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     */
    @SaCheckPermission("system:major:delete")
    @OperationLog(module = "专业管理", action = "彻底删除专业")
    @DeleteMapping("/{id}/hard")
    public Result<Void> deleteHard(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[彻底删除专业 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        eduMajorService.deleteHard(id);
        return Result.success();
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 专业管理回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/recycle/page")
    public Result<PageResult<EduMajor>> recycleEduMajorPage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[专业管理回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(eduMajorService.recycleEduMajorPage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 专业管理回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404；编码已被未删除记录占用时 code=400，msg 含占用者名称及 ID
     */
    @SaCheckRole("admin")
    @OperationLog(module = "专业管理", action = "回收站恢复")
    @PutMapping("/recycle/{id}/restore")
    public Result<Void> restoreEduMajor(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[专业管理回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        eduMajorService.restoreEduMajor(id);
        return Result.success();
    }

}