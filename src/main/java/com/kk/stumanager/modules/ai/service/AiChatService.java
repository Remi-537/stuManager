package com.kk.stumanager.modules.ai.service;

import com.kk.stumanager.modules.ai.dto.AiChatDTO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 对话业务接口：返回 SseEmitter，由容器负责把事件流写回浏览器。
 */
public interface AiChatService {

    /**
     * 发起一次流式对话。
     *
     * @param dto    问题 / 模型 / 思考等级 / 历史
     * @param userId 登录用户 id（权限与审计用）
     * @param loginToken 在请求线程捕获，异步执行时显式核验；不记录或发送给模型
     */
    SseEmitter stream(AiChatDTO dto, Long userId, String loginToken);
}
