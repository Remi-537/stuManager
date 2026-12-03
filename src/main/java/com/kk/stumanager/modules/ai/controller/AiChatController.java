package com.kk.stumanager.modules.ai.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.stp.StpUtil;
import com.kk.stumanager.modules.ai.dto.AiChatDTO;
import com.kk.stumanager.modules.ai.security.AiAccessContextResolver;
import com.kk.stumanager.modules.ai.conversation.AiConversationStore;
import com.kk.stumanager.common.result.Result;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import com.kk.stumanager.modules.ai.service.AiChatService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 智能对话（悬浮入口调用）。
 *
 * 【为什么用 POST + SSE 而不是 EventSource】
 * EventSource 只支持 GET 且不能带请求体；对话需要把问题、历史、思考等级一起提交，
 * 因此用 POST + SseEmitter 返回 text/event-stream，前端用 fetch + ReadableStream 读取。
 * 登录态仍走 Sa-Token 的 HttpOnly Cookie（fetch 带 credentials: include）。
 */
@RestController
@RequestMapping("/ai/chat")
public class AiChatController {

    private final AiChatService chatService;
    private final AiConversationStore conversations;
    private final AiAccessContextResolver access;

    public AiChatController(AiChatService chatService, AiConversationStore conversations, AiAccessContextResolver access) {
        this.chatService = chatService;
        this.conversations = conversations;
        this.access = access;
    }

    /** 附件提问前先取得会话编号，避免首次流式响应被取消后无法继续追问。 */
    @SaCheckLogin
    @PostMapping("/conversations")
    public Result<String> createConversation() {
        var lease = conversations.open(null, access.resolve(StpUtil.getLoginIdAsLong()));
        conversations.release(lease);
        return Result.success(lease.state().id());
    }

    @SaCheckLogin
    @DeleteMapping("/conversations/{id}")
    public Result<Void> deleteConversation(@PathVariable String id) {
        conversations.delete(StpUtil.getLoginIdAsLong(), id);
        return Result.success();
    }

    @SaCheckLogin
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody AiChatDTO dto) {
        // 登录身份必须在请求线程取好：SSE 转发在异步线程执行，拿不到 Sa-Token 的 ThreadLocal
        return chatService.stream(dto, StpUtil.getLoginIdAsLong(), StpUtil.getTokenValue());
    }
}
