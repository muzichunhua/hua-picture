package com.example.huapicturebackend.service.impl;

import com.example.huapicturebackend.config.AsyncConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

/**
 * AI 打标异步边界
 * <p>
 * 单独成一个 Bean 的原因:
 * Spring 的 @Async 依赖代理生效,类内 this.xxx() 调用会绕过代理变成同步执行。
 * 把它作为独立 Bean 注入,调用必然经过代理,异步才真正生效。
 * <p>
 * 依赖方向是单向的:ServiceImpl → Executor → Runner,不存在循环。
 */
@Component
@Slf4j
public class PictureAiTaskExecutor {

    @Resource
    private PictureAiTaskRunner pictureAiTaskRunner;

    /**
     * 异步执行打标
     */
    @Async(AsyncConfig.AI_EXECUTOR)
    public void executeTagTask(Long pictureId) {
        try {
            pictureAiTaskRunner.run(pictureId);
        } catch (Exception e) {
            // 异步线程抛出的异常会静默丢失,必须在这里兜住
            log.error("AI 打标异步执行异常 pictureId={}", pictureId, e);
        }
    }
}
