package com.kk.stumanager.modules.pu.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * PU 截图识别线程池。
 *
 * 【为什么不用 CallerRunsPolicy】识别一次要调外部视觉模型（秒级到几十秒），
 * 队列满时让上传请求线程自己跑识别，会把 Tomcat 线程一起拖死，比直接拒绝更糟。
 * 这里用 AbortPolicy：队列满立即拒绝，Service 把记录标记为识别失败并提示学生稍后重试，
 * 学生重传不会占用 pending 唯一位（失败状态不占位）。
 *
 * 【容量口径】core 3 / max 6 / queue 300：高峰期先排队，超过 300 个待识别任务
 * 说明外部模型已经扛不住，继续收任务只会让所有学生都等到超时。
 */
@Configuration
public class PuImportExecutorConfig {

    @Bean("puImportExecutor")
    public ThreadPoolTaskExecutor puImportExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(3);
        executor.setMaxPoolSize(6);
        executor.setQueueCapacity(300);
        executor.setThreadNamePrefix("pu-import-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}