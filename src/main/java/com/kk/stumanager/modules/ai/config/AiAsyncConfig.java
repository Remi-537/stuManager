package com.kk.stumanager.modules.ai.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * AI 后台任务线程池（知识库解析/向量化、流式对话转发）。
 *
 * 【为什么单独一个池】解析与向量化是"慢且吃网络"的任务，
 * 不能和普通 Web 请求线程或定时任务共用，否则一次大文件上传就能把日志/统计线程饿死。
 *
 * 【拒绝策略】CallerRunsPolicy：队列满时由调用线程执行，
 * 宁可让上传接口稍慢，也不丢任务（丢任务 = 文档永远卡在"解析中"）。
 */
@Configuration
public class AiAsyncConfig {

    /** 独立对话池：有界队列、满载直接拒绝，不阻塞Servlet请求线程。 */
    @Bean("aiChatExecutor")
    public ThreadPoolTaskExecutor aiChatExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(16);
        executor.setThreadNamePrefix("ai-chat-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setAwaitTerminationSeconds(5);
        executor.initialize();
        return executor;
    }

    @Bean("aiTaskExecutor")
    public ThreadPoolTaskExecutor aiTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(80);
        executor.setThreadNamePrefix("ai-task-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        executor.initialize();
        return executor;
    }
}
