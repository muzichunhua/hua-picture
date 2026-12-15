package com.example.huapicturebackend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * AI 模型接入配置
 * <p>
 * 设计要点:
 * 1. 走 OpenAI 兼容协议 —— 通义千问(DashScope 兼容模式)、智谱、DeepSeek、Ollama 都支持,
 *    换供应商只需改 baseUrl / model,无需改代码。
 * 2. 密钥不写死,通过环境变量注入(${AI_API_KEY:} 表示缺省为空,方便本地不带 key 也能启动)。
 * 3. enabled=false 时整个 AI 链路降级为「什么都不做」,上传流程完全不受影响。
 */
@Configuration
@ConfigurationProperties(prefix = "ai")
@Data
public class AiConfig {

    /**
     * 总开关:关闭后不发起任何模型调用
     */
    private boolean enabled = false;

    /**
     * OpenAI 兼容的接口根地址,例如
     * 通义千问: https://dashscope.aliyuncs.com/compatible-mode/v1
     */
    private String baseUrl = "";

    /**
     * API Key
     */
    private String apiKey = "";

    /**
     * 视觉模型名,例如 qwen-vl-plus / qwen2.5-vl-72b-instruct
     */
    private String visionModel = "qwen-vl-plus";

    /**
     * 单次调用超时(秒)
     */
    private int timeoutSeconds = 60;

    /**
     * 最多重试次数(不含首次)
     */
    private int maxRetry = 2;

    /**
     * 并发上限:同时进行的模型调用数,防止批量导入时打爆额度
     */
    private int maxConcurrency = 4;

    /**
     * 是否启用 AI 打标(上传后自动生成名称/分类/标签/简介)
     */
    private boolean taggingEnabled = true;
}
