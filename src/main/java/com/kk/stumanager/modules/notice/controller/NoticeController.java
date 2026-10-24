package com.kk.stumanager.modules.notice.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.kk.stumanager.common.annotation.OperationLog;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.modules.notice.dto.NoticeCreate;
import com.kk.stumanager.modules.notice.dto.NoticeQuery;
import com.kk.stumanager.modules.notice.service.NoticeService;
import com.kk.stumanager.modules.notice.vo.NoticeVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckRole;
import com.kk.stumanager.modules.notice.entity.Notice;
import org.springframework.web.bind.annotation.RequestParam;
import cn.dev33.satoken.stp.StpUtil;

/** 公告通知 */
// 书记/院长发布本院公告，admin 可发全校公告；全员可读（学生只见已发布）。
@Slf4j
@Validated
@RestController
@RequestMapping("/notice")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    // 权限：需登录且拥有 notice:list 权限（全院角色+学生均已授权，学生端只见"已发布"）。
    /**
     * 分页查公告
     *
     * @param query 查询条件：keyword 标题模糊（可空）、noticeType 类型 1公告 2通知 3紧急（可空）、
     *              status 状态 0草稿 1已发布（可空，学生端后端强制 1）、pageNum/pageSize 分页（可空默认 1/10，上限 100）
     * @return 统一返回体，data 为分页结果（发布时间倒序，草稿排最后）
     */
    @SaCheckPermission("notice:list")
    @GetMapping("/page")
    public Result<PageResult<NoticeVO>> page(@ModelAttribute NoticeQuery query, HttpServletRequest request) {
        log.info("用户[{}] 请求[公告分页], IP地址为 {}", currentId(), IPUtils.getClientIp(request));
        return Result.success(noticeService.page(query));
    }

    // 权限：需登录且拥有 notice:list 权限；跨院/草稿越权访问统一 404 防探测。
    /**
     * 查公告详情
     *
     * @param id 公告 ID（路径参数，必填，取值 ≥1）
     * @return 统一返回体，data 为公告详情（含正文/发布人/学院）；不可见 code=404
     */
    @SaCheckPermission("notice:list")
    @GetMapping("/{id}")
    public Result<NoticeVO> detail(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[公告详情 id={}], IP地址为 {}", currentId(), id, IPUtils.getClientIp(request));
        return Result.success(noticeService.detail(id));
    }

    // 权限：需登录且拥有 notice:manage 权限（院长/书记/admin）。
    /**
     * 发布公告
     *
     * @param dto 入参：title 标题（必填 ≤100）、content 正文（必填 ≤5000）、
     *            noticeType 类型 1公告 2通知 3紧急（必填）、publishNow 是否立即发布（可空，默认存草稿）
     * @return 统一返回体，data 为新公告 ID
     */
    @SaCheckPermission("notice:manage")
    @OperationLog(module = "公告通知", action = "新建公告")
    @PostMapping
    public Result<Long> create(@RequestBody @Valid NoticeCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[新建公告], IP地址为 {}", currentId(), IPUtils.getClientIp(request));
        return Result.success(noticeService.create(dto));
    }

    // 权限：需登录且拥有 notice:manage 权限；仅草稿可编辑（已发布先撤回）。
    /**
     * 编辑公告
     *
     * @param id  公告 ID（路径参数，必填，取值 ≥1）
     * @param dto 入参（字段同新建）
     * @return 统一返回体（data 恒为 null）；非草稿 code=400；不存在/跨院 code=404
     */
    @SaCheckPermission("notice:manage")
    @OperationLog(module = "公告通知", action = "编辑公告")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable @Min(1) Long id,
                               @RequestBody @Valid NoticeCreate dto, HttpServletRequest request) {
        log.info("用户[{}] 请求[编辑公告 id={}], IP地址为 {}", currentId(), id, IPUtils.getClientIp(request));
        noticeService.update(id, dto);
        return Result.success();
    }

    // 权限：需登录且拥有 notice:manage 权限；本院/全校公告各管各的。
    /**
     * 上线公告
     *
     * @param id 公告 ID（路径参数，必填，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；已发布或并发处理 code=400
     */
    @SaCheckPermission("notice:manage")
    @OperationLog(module = "公告通知", action = "发布公告")
    @PutMapping("/{id}/publish")
    public Result<Void> publish(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[发布公告 id={}], IP地址为 {}", currentId(), id, IPUtils.getClientIp(request));
        noticeService.publish(id);
        return Result.success();
    }

    // 权限：需登录且拥有 notice:manage 权限。
    /**
     * 下线公告
     *
     * @param id 公告 ID（路径参数，必填，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；未发布或并发处理 code=400
     */
    @SaCheckPermission("notice:manage")
    @OperationLog(module = "公告通知", action = "撤回公告")
    @PutMapping("/{id}/revoke")
    public Result<Void> revoke(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[撤回公告 id={}], IP地址为 {}", currentId(), id, IPUtils.getClientIp(request));
        noticeService.revoke(id);
        return Result.success();
    }

    // 权限：需登录且拥有 notice:manage 权限；已发布须先撤回才能删。
    /**
     * 删除公告
     *
     * @param id 公告 ID（路径参数，必填，取值 ≥1）
     * @return 统一返回体（data 恒为 null）；已发布 code=400；不存在/跨院 code=404
     */
    @SaCheckPermission("notice:manage")
    @OperationLog(module = "公告通知", action = "删除公告")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[删除公告 id={}], IP地址为 {}", currentId(), id, IPUtils.getClientIp(request));
        noticeService.delete(id);
        return Result.success();
    }

    private long currentId() {
        return cn.dev33.satoken.stp.StpUtil.getLoginIdAsLong();
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 公告通知回收站分页
     *
     * 查询该业务已软删（deleted=1）的数据，供管理员在回收站中查看与恢复。仅 admin 角色可访问。
     *
     * @param pageNum  页码（查询参数，可空，默认 1；小于 1 按 1 处理）
     * @param pageSize 每页条数（查询参数，可空，默认 10；上限 100）
     * @return 统一返回体；成功时 code=200 且 data 为 {total, records}，records 为已软删记录列表
     */
    @SaCheckRole("admin")
    @GetMapping("/recycle/page")
    public Result<PageResult<Notice>> recycleNoticePage(@RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize,
                                                   HttpServletRequest request) {
        log.info("用户[{}] 请求[公告通知回收站分页], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(noticeService.recycleNoticePage(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize));
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 公告通知回收站恢复
     *
     * 把已软删（deleted=1）的记录恢复为正常（deleted=0）；恢复后立即回到正常列表。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "公告通知", action = "回收站恢复")
    @PutMapping("/recycle/{id}/restore")
    public Result<Void> restoreNotice(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[公告通知回收站恢复 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        noticeService.restoreNotice(id);
        return Result.success();
    }

    // 权限：仅超级管理员（admin 角色）可访问。
    /**
     * 公告通知回收站彻底删除
     *
     * 永久删除已软删（deleted=1）的公告记录，删除后不可恢复。仅 admin 角色可访问。
     *
     * @param id 记录 ID（路径参数，必填，须为已软删记录）
     * @return 统一返回体；成功时 code=200 且 data 恒为 null；记录不存在或未被删除时 code=404
     */
    @SaCheckRole("admin")
    @OperationLog(module = "公告通知", action = "回收站彻底删除")
    @DeleteMapping("/{id}/recycle/hard")
    public Result<Void> hardDeleteNotice(@PathVariable Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[公告通知回收站彻底删除 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        noticeService.hardDeleteNotice(id);
        return Result.success();
    }

}