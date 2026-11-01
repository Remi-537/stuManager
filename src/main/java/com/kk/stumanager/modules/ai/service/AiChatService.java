package com.kk.stumanager.modules.ai.service;

import com.kk.stumanager.modules.ai.dto.AiChatDTO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 对话业务接口：返回 SseEmitter，由容器负责把事件流写回浏览器。
 */
public interface AiChatService {

    /**
     * 发起一次流式对话。
     *
     * @param dto    问题 / 模型 / 思考等级 / 历史
     * @param userId 登录用户 id（数据范围与审计用）
     * @param roles  登录用户角色码（在请求线程解析，工具执行线程不能访问 Sa-Token 上下文）
     */
    SseEmitter stream(AiChatDTO dto, Long userId, List<String> roles);
}
