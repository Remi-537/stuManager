package com.kk.stumanager.modules.ai.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.common.result.Result;
import com.kk.stumanager.modules.ai.conversation.AiChatArchive;
import com.kk.stumanager.modules.ai.security.AiAccessContext;
import com.kk.stumanager.modules.ai.security.AiAccessContextResolver;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@SaCheckLogin
@RequestMapping("/ai/chat/history")
public class AiChatHistoryController {
    private final AiChatArchive archive;
    private final AiAccessContextResolver access;

    public AiChatHistoryController(AiChatArchive archive, AiAccessContextResolver access) {
        this.archive = archive;
        this.access = access;
    }

    @GetMapping
    public Result<List<AiChatArchive.Summary>> list() {
        return Result.success(archive.list(actor()));
    }

    @GetMapping("/{id}")
    public Result<AiChatArchive.Detail> detail(@PathVariable UUID id) {
        return Result.success(archive.detail(actor(), id.toString()));
    }

    @PutMapping("/{id}/display")
    public Result<Void> display(@PathVariable UUID id, @RequestBody Map<String, Object> display) {
        archive.saveDisplay(actor(), id.toString(), display);
        return Result.success();
    }

    @PutMapping("/{id}/title")
    public Result<Void> rename(@PathVariable UUID id, @RequestBody Map<String, String> request) {
        archive.rename(actor(), id.toString(), request.get("title"));
        return Result.success();
    }

    private AiAccessContext actor() {
        return access.resolve(StpUtil.getLoginIdAsLong());
    }
}
