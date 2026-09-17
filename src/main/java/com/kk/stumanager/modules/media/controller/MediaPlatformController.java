package com.kk.stumanager.modules.media.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.media.dto.MediaPlatformCreate;
import com.kk.stumanager.modules.media.dto.MediaPlatformQuery;
import com.kk.stumanager.modules.media.dto.MediaPlatformUpdate;
import com.kk.stumanager.modules.media.entity.MediaPlatform;
import com.kk.stumanager.modules.media.service.MediaPlatformService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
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
import org.springframework.web.bind.annotation.RequestParam;

/** 媒体平台字典 */
// 宣传统计的平台维护：外媒、学校网站、微信原创等渠道可随时增删（字典表非枚举）。
@Slf4j
@Validated
@RestController
@RequestMapping("/media/platform")
@RequiredArgsConstructor
public class MediaPlatformController {

    private final MediaPlatformService mediaPlatformService;

    // 权限：仅需登录（作品登记的下拉数据源，有查看作品权限的人都应能取到平台名）。
    /**
     * 查启用平台列表
     *
     * @return 统一返回体，data 为启用平台数组（sort_order 升序）
     */
    @SaCheckLogin
    @OperationLog(module = "媒体宣传", action = "查启用平台列表")
    @GetMapping("/list")
    public Result<List<MediaPlatform>> list(HttpServletRequest request) {
        log.info("用户[{}] 请求[启用平台列表], IP地址为 {}", StpUtil.getLoginIdAsLong(), IPUtils.getClientIp(request));
        return Result.success(mediaPlatformService.listEnabled());
    }

    // 权限：需登录且拥有 media:platform:list 权限（书记/院长/辅导员/admin）。
    /**
     * 分页查平台
     *
     * @param query 查询条件：name 名称模糊（可空）、status 状态 1启用 0停用（可空）、
     *              pageNum/pageSize 分页（可空默认 1/10，上限 100）
     * @return 统一返回体，data 为分页结果（sort_order 升序）
     */
    @SaCheckPermission("media:platform:list")
    @OperationLog(module = "媒体宣传", action = "分页查平台")
    @GetMapping("/page")
    public Result<PageResult<MediaPlatform>> page(@ModelAttribute MediaPlatformQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[平台分页], IP地址为 {}", StpUtil.getLoginIdAsLong(), IPUtils.getClientIp(request));
        return Result.success(mediaPlatformService.page(query));
    }

    // 权限：需登录且拥有 media:platform:add 权限（书记/院长/admin）。
    /**
     * 新增平台
     *
     * @param dto 入参：name 平台名称（必填 ≤50，全局唯一）、sortOrder 排序号（可空默认 0）
     * @return 统一返回体，data 为新平台 ID；重名 code=400
     */
    @SaCheckPermission("media:platform:add")
    @OperationLog(module = "媒体宣传", action = "新增平台")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid MediaPlatformCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新增平台], IP地址为 {}", StpUtil.getLoginIdAsLong(), IPUtils.getClientIp(request));
        return Result.success(mediaPlatformService.create(dto));
    }

    // 权限：需登录且拥有 media:platform:edit 权限（书记/院长/admin）。
    /**
     * 编辑平台
     *
     * @param id  平台 ID（路径参数，必填，≥1）
     * @param dto 入参：name（必填）、sortOrder（可空默认 0）、status 启停（必填 0/1）
     * @return 统一返回体（data 恒为 null）；重名 code=400；不存在 code=404
     */
    @SaCheckPermission("media:platform:edit")
    @OperationLog(module = "媒体宣传", action = "编辑平台")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id,
                               @RequestBody @Valid MediaPlatformUpdate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑平台 id={}], IP地址为 {}", StpUtil.getLoginIdAsLong(), id, IPUtils.getClientIp(request));
        mediaPlatformService.update(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 media:platform:delete 权限（书记/院长/admin）。
    /**
     * 删除平台
     *
     * @param id 平台 ID（路径参数，必填，≥1）
     * @return 统一返回体（data 恒为 null）；平台下仍有作品 code=400（请改停用）
     */
    @SaCheckPermission("media:platform:delete")
    @OperationLog(module = "媒体宣传", action = "删除平台")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除平台 id={}], IP地址为 {}", StpUtil.getLoginIdAsLong(), id, IPUtils.getClientIp(request));
        mediaPlatformService.delete(id);
        return Result.success();
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 媒体平台字典回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/recycle/page")
    public Result<PageResult<MediaPlatform>> recycleMediaPlatformPage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[媒体平台字典回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(mediaPlatformService.recycleMediaPlatformPage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 媒体平台字典回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "媒体平台字典", action = "回收站恢复")
    @PutMapping("/recycle/{id}/restore")
    public Result<Void> restoreMediaPlatform(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[媒体平台字典回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        mediaPlatformService.restoreMediaPlatform(id);
        return Result.success();
    }

}