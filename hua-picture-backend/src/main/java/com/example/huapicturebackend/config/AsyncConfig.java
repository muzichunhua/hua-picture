package com.example.huapicturebackend.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步任务线程池
 * <p>
 * 专用池而不是默认池的原因:
 * 1. 隔离:AI 调用慢(数秒级),不能让它们占满 Web 请求线程;
 * 2. 可观测:队列长度暴露出来,能发现积压;
 * 3. 可调:并发数由配置控制,便于控制模型调用成本。
 */
@Configuration
@EnableAsync
@Slf4j
public class AsyncConfig {

    public static final String AI_EXECUTOR = "aiExecutor";

    @Bean(name = AI_EXECUTOR)
    public Executor aiExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        // 有界队列:队列满了走拒绝策略,避免内存被任务撑爆
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("ai-task-");
        // 队列满时由调用线程执行,形成天然背压,而不是静默丢弃
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        log.info("AI 异步线程池已初始化: core=2, max=4, queue=200");
        return executor;
    }
}
