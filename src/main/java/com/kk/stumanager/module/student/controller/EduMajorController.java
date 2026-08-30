package com.kk.stumanager.module.student.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.student.dto.EduMajorCreate;
import com.kk.stumanager.module.student.dto.EduMajorQuery;
import com.kk.stumanager.module.student.service.EduMajorService;
import com.kk.stumanager.module.student.vo.EduMajorVO;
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

import java.util.List;

/**
 * 系统维护/专业管理
 *
 * @module 学工管理系统
 *
 * <p>专业分页查询、详情、新增、修改、软删除、彻底删除。</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/edu/major")
public class EduMajorController {

    private final EduMajorService eduMajorService;

    public EduMajorController(EduMajorService eduMajorService) {
        this.eduMajorService = eduMajorService;
    }

    /**
     * 分页查询专业
     *
     * 权限要求：需登录且拥有 system:major:list 权限。
     *
     * @param query 查询条件：keyword（专业编码/名称模糊）、collegeId（所属学院）、pageNum、pageSize
     * @return 统一返回体，data 为分页结果：records 含 collegeName（联表带出）
     * @apiNote GET /api/edu/major/page?collegeId=1&keyword=软件（需登录且拥有 system:major:list 权限）
     */
    @SaCheckPermission("system:major:list")
    @GetMapping("/page")
    public Result<PageResult<EduMajorVO>> page(@ModelAttribute EduMajorQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询专业 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        // TODO-1: return Result.success(eduMajorService.page(query));
        return Result.success(eduMajorService.page(query));
    }

    /**
     * 按 ID 查询专业
     *
     * 权限要求：需登录且拥有 system:major:list 权限。
     *
     * @param id 专业 ID
     * @return 统一返回体，data 为 {@code EduMajorVO}（含学院名）；不存在时 code=404
     * @apiNote GET /api/edu/major/{id}（需登录且拥有 system:major:list 权限）
     */
    @SaCheckPermission("system:major:list")
    @GetMapping("/{id}")
    public Result<EduMajorVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询专业详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // TODO-2: return Result.success(eduMajorService.findById(id));
        return Result.success(eduMajorService.findById(id));
    }

    /**
     * 新增专业
     *
     * 权限要求：需登录且拥有 system:major:add 权限。
     *
     * @param dto 专业入参：majorCode 编码（唯一）、majorName 名称、collegeId 所属学院（必须存在）、sort、status
     * @return 统一返回体，data 为新专业 ID；编码重复或学院不存在时 code=400
     * @apiNote POST /api/edu/major（需登录且拥有 system:major:add 权限）
     */
    @SaCheckPermission("system:major:add")
    @OperationLog(module = "专业管理", action = "新增专业")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid EduMajorCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增专业 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getMajorCode(), IPUtils.getClientIp(request));
        // TODO-3: return Result.success(eduMajorService.create(dto));
        return Result.success(eduMajorService.create(dto));
    }

    /**
     * 修改专业
     *
     * 权限要求：需登录且拥有 system:major:update 权限。专业编码不可修改，可调整所属学院。
     *
     * @param id  专业 ID
     * @param dto 专业入参（编码仅作占位，不生效）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote PUT /api/edu/major/{id}（需登录且拥有 system:major:update 权限）
     */
    @SaCheckPermission("system:major:update")
    @OperationLog(module = "专业管理", action = "修改专业")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid EduMajorCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[修改专业 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // TODO-4: eduMajorService.update(id, dto); return Result.success();
        eduMajorService.update(id, dto); return Result.success();
    }

    /**
     * 删除专业（软删除）
     *
     * 权限要求：需登录且拥有 system:major:delete 权限。
     *
     * @param id 专业 ID
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /api/edu/major/{id}（需登录且拥有 system:major:delete 权限）
     */
    @SaCheckPermission("system:major:delete")
    @OperationLog(module = "专业管理", action = "删除专业")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除专业 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // TODO-5: eduMajorService.delete(id); return Result.success();
        eduMajorService.delete(id);
        return Result.success();
    }

    /**
     * 彻底删除专业（物理删除，无需先软删除）
     *
     * 权限要求：需登录且拥有 system:major:delete 权限。操作不可恢复，前端需弹窗二次确认。
     *
     * @param id 专业 ID
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /api/edu/major/{id}/hard（需登录且拥有 system:major:delete 权限）
     */
    @SaCheckPermission("system:major:delete")
    @OperationLog(module = "专业管理", action = "彻底删除专业")
    @DeleteMapping("/{id}/hard")
    public Result<Void> deleteHard(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[彻底删除专业 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // TODO-6: eduMajorService.deleteHard(id); return Result.success();
        eduMajorService.deleteHard(id);
        return Result.success();
    }
}
