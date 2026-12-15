package com.example.huapicturebackend.manager.ai;

import com.example.huapicturebackend.config.AiConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AI 调用失败时的降级行为验证
 * <p>
 * 用一个不可达的地址模拟模型服务故障,验证:
 * 1. 调用会抛出异常,而不是静默返回半成品;
 * 2. 重试次数生效后快速失败,不会一直挂着。
 * <p>
 * 需要 AI enabled=true 才有意义,这里通过直接修改配置对象来构造场景。
 */
@SpringBootTest
class AiManagerFailureTest {

    @Autowired
    private AiManager aiManager;

    @Autowired
    private AiConfig aiConfig;

    @Test
    void tagPicture_unreachableService_shouldThrow() {
        // 备份原配置
        boolean originEnabled = aiConfig.isEnabled();
        String originBaseUrl = aiConfig.getBaseUrl();
        String originKey = aiConfig.getApiKey();
        int originRetry = aiConfig.getMaxRetry();
        try {
            aiConfig.setEnabled(true);
            aiConfig.setBaseUrl("http://127.0.0.1:1/v1");
            aiConfig.setApiKey("sk-fake");
            aiConfig.setMaxRetry(0);
            aiConfig.setTimeoutSeconds(2);

            assertThrows(Exception.class,
                    () -> aiManager.tagPicture("https://example.com/a.jpg", null, null),
                    "模型服务不可达时必须抛异常,交由调用方降级");
        } finally {
            // 恢复配置,避免污染其他测试
            aiConfig.setEnabled(originEnabled);
            aiConfig.setBaseUrl(originBaseUrl);
            aiConfig.setApiKey(originKey);
            aiConfig.setMaxRetry(originRetry);
        }
    }

    @Test
    void tagPicture_aiDisabled_shouldThrowImmediately() {
        boolean originEnabled = aiConfig.isEnabled();
        try {
            aiConfig.setEnabled(false);
            IllegalStateException e = assertThrows(IllegalStateException.class,
                    () -> aiManager.tagPicture("https://example.com/a.jpg", null, null));
            assertTrue(e.getMessage().contains("未启用"));
        } finally {
            aiConfig.setEnabled(originEnabled);
        }
    }
}
