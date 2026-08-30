package com.kk.stumanager.module.student.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.student.dto.EduClassCreate;
import com.kk.stumanager.module.student.dto.EduClassQuery;
import com.kk.stumanager.module.student.service.EduClassService;
import com.kk.stumanager.module.student.vo.EduClassVO;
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

/**
 * 系统维护/班级管理
 *
 * @module 学工管理系统
 *
 * <p>班级分页查询、详情、新增、修改、软删除、彻底删除。三级组织（学院→专业→班级）的最后一环。</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/edu/class")
public class EduClassController {

    private final EduClassService eduClassService;

    public EduClassController(EduClassService eduClassService) {
        this.eduClassService = eduClassService;
    }

    /**
     * 分页查询班级
     *
     * 权限要求：需登录且拥有 system:class:list 权限。
     *
     * @param query 查询条件：keyword（编码/名称模糊）、collegeId、majorId、grade、pageNum、pageSize
     * @return 统一返回体，data 为分页结果：records 含 collegeName、majorName（三表联查带出）
     * @apiNote GET /api/edu/class/page?collegeId=1&majorId=1&grade=2024（需登录且拥有 system:class:list 权限）
     */
    @SaCheckPermission("system:class:list")
    @GetMapping("/page")
    public Result<PageResult<EduClassVO>> page(@ModelAttribute EduClassQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[分页查询班级 条件={}], IP地址为 {}", StpUtil.getLoginIdAsString(), query, IPUtils.getClientIp(request));
        // TODO-1: return Result.success(eduClassService.page(query));
        return Result.success(eduClassService.page(query));
    }

    /**
     * 按 ID 查询班级
     *
     * 权限要求：需登录且拥有 system:class:list 权限。
     *
     * @param id 班级 ID
     * @return 统一返回体，data 为 {@code EduClassVO}（含学院名+专业名）；不存在时 code=404
     * @apiNote GET /api/edu/class/{id}（需登录且拥有 system:class:list 权限）
     */
    @SaCheckPermission("system:class:list")
    @GetMapping("/{id}")
    public Result<EduClassVO> getById(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[查询班级详情 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // TODO-2: return Result.success(eduClassService.findById(id));
        return Result.success(eduClassService.findById(id));
    }

    /**
     * 新增班级
     *
     * 权限要求：需登录且拥有 system:class:add 权限。
     *
     * @param dto 班级入参：classCode 编码（唯一）、className 名称、grade 年级、collegeId 学院、majorId 专业（必须属于该学院）、sort、status
     * @return 统一返回体，data 为新班级 ID；编码重复/学院或专业不存在/专业不属于学院时 code=400
     * @apiNote POST /api/edu/class（需登录且拥有 system:class:add 权限）
     */
    @SaCheckPermission("system:class:add")
    @OperationLog(module = "班级管理", action = "新增班级")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid EduClassCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增班级 {}], IP地址为 {}", StpUtil.getLoginIdAsString(), dto.getClassCode(), IPUtils.getClientIp(request));
        // TODO-3: return Result.success(eduClassService.create(dto));
        return Result.success(eduClassService.create(dto));
    }

    /**
     * 修改班级
     *
     * 权限要求：需登录且拥有 system:class:update 权限。班级编码不可修改，可调整学院/专业/年级。
     *
     * @param id  班级 ID
     * @param dto 班级入参（编码仅作占位，不生效）
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote PUT /api/edu/class/{id}（需登录且拥有 system:class:update 权限）
     */
    @SaCheckPermission("system:class:update")
    @OperationLog(module = "班级管理", action = "修改班级")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody @Valid EduClassCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[修改班级 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // TODO-4: eduClassService.update(id, dto); return Result.success();
        eduClassService.update(id, dto);
        return Result.success();
    }

    /**
     * 删除班级（软删除）
     *
     * 权限要求：需登录且拥有 system:class:delete 权限。
     *
     * @param id 班级 ID
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /api/edu/class/{id}（需登录且拥有 system:class:delete 权限）
     */
    @SaCheckPermission("system:class:delete")
    @OperationLog(module = "班级管理", action = "删除班级")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除班级 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // TODO-5: eduClassService.delete(id); return Result.success();
        eduClassService.delete(id);
        return Result.success();
    }

    /**
     * 彻底删除班级（物理删除）
     *
     * 权限要求：需登录且拥有 system:class:delete 权限。操作不可恢复，前端需弹窗二次确认。
     *
     * @param id 班级 ID
     * @return 统一返回体（data 恒为 null）；不存在时 code=404
     * @apiNote DELETE /api/edu/class/{id}/hard（需登录且拥有 system:class:delete 权限）
     */
    @SaCheckPermission("system:class:delete")
    @OperationLog(module = "班级管理", action = "彻底删除班级")
    @DeleteMapping("/{id}/hard")
    public Result<Void> deleteHard(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[彻底删除班级 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        // TODO-6: eduClassService.deleteHard(id); return Result.success();
        eduClassService.deleteHard(id);
        return Result.success();
    }
}
