package com.kk.stumanager.modules.ai.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.modules.ai.service.AiChatAttachmentService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** 聊天附件独立于知识库，登录用户仅能使用和移除自己的临时附件。 */
@RestController
@SaCheckLogin
@RequestMapping("/ai/chat/attachments")
public class AiChatAttachmentController {
    private final AiChatAttachmentService attachments;

    public AiChatAttachmentController(AiChatAttachmentService attachments) {
        this.attachments = attachments;
    }

    @PostMapping
    public Result<AiChatAttachmentService.Uploaded> upload(
            @RequestParam(required = false) Long providerId, @RequestParam MultipartFile file) {
        return Result.success(attachments.upload(StpUtil.getLoginIdAsLong(), providerId, file));
    }

    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable String id) {
        attachments.remove(StpUtil.getLoginIdAsLong(), id);
        return Result.success();
    }
}
