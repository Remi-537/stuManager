package com.kk.stumanager.module.system.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.PageResult;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.common.utils.IPUtils;
import com.kk.stumanager.module.system.entity.SysMessage;
import com.kk.stumanager.module.system.service.SysMessageService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统维护/站内消息
 *
 * @module 学工管理系统
 *
 * <p>我的消息分页、未读数、单条/全部已读。权限要求：登录即可（@SaCheckLogin），数据恒为本人。</p>
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/system/message")
public class SysMessageController {

    private final SysMessageService sysMessageService;

    public SysMessageController(SysMessageService sysMessageService) {
        this.sysMessageService = sysMessageService;
    }

    /**
     * 分页查询我的消息
     *
     * 权限要求：登录即可；数据恒为本人（Service 从登录态推导）。
     *
     * @param pageNum  页码（可选，≥1，默认 1）
     * @param pageSize 每页条数（可选，≥1，默认 10，上限 100）
     * @param read     已读筛选（可选，0 未读 / 1 已读；不传 = 全部）
     * @return 统一返回体，data 为分页结果：total=本人消息总数，records=当前页 {@code SysMessage} 列表
     *         （id/userId/title/content/isRead/createTime；isRead=0 未读 / 1 已读，按 id 倒序）
     * @apiNote GET /system/message/my/page?pageNum=1&pageSize=10&read=0
     */
    @SaCheckLogin
    @GetMapping("/my/page")
    public Result<PageResult<SysMessage>> myPage(@RequestParam(defaultValue = "1") @Min(1) int pageNum,
                                                 @RequestParam(defaultValue = "10") @Min(1) int pageSize,
                                                 @RequestParam(required = false) Integer read,
                                                 HttpServletRequest request) {
        log.info("用户[{}] 请求[查询我的消息 pageNum={} pageSize={} read={}], IP地址为 {}",
                StpUtil.getLoginIdAsString(), pageNum, pageSize, read, IPUtils.getClientIp(request));
        return Result.success(sysMessageService.myPage(pageNum, pageSize, read));
    }

    /**
     * 查询我的未读消息数
     *
     * 权限要求：登录即可。
     *
     * @return 统一返回体，data 为本人未读消息数（Long，顶栏铃铛角标用）
     * @apiNote GET /system/message/unread-count
     */
    @SaCheckLogin
    @GetMapping("/unread-count")
    public Result<Long> unreadCount(HttpServletRequest request) {
        log.info("用户[{}] 请求[查询未读消息数], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        return Result.success(sysMessageService.unreadCount());
    }

    /**
     * 标记单条消息为已读
     *
     * 权限要求：登录即可；只能标自己的消息（Service 归属校验，越权 403）。
     *
     * @param id 消息 ID（路径参数，最小 1）
     * @return 统一返回体（data 恒为 null）；消息不存在时 code=404，非本人消息时 code=403
     * @apiNote PUT /system/message/{id}/read
     */
    @SaCheckLogin
    @PutMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable @Min(1) Long id, HttpServletRequest request) {
        log.info("用户[{}] 请求[标为已读 id={}], IP地址为 {}", StpUtil.getLoginIdAsString(), id, IPUtils.getClientIp(request));
        sysMessageService.markRead(id);
        return Result.success();
    }

    /**
     * 标记全部消息为已读
     *
     * 权限要求：登录即可。
     *
     * @return 统一返回体（data 恒为 null）；仅把本人未读消息置为已读，无未读消息时也返回成功
     * @apiNote PUT /system/message/read-all
     */
    @SaCheckLogin
    @PutMapping("/read-all")
    public Result<Void> markAllRead(HttpServletRequest request) {
        log.info("用户[{}] 请求[全部标为已读], IP地址为 {}", StpUtil.getLoginIdAsString(), IPUtils.getClientIp(request));
        sysMessageService.markAllRead();
        return Result.success();
    }
}
