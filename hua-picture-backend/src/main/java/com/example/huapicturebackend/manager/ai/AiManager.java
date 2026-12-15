package com.example.huapicturebackend.manager.ai;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.example.huapicturebackend.config.AiConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * AI 模型调用统一入口
 * <p>
 * 职责边界:
 * 1. 只负责「发请求 + 解析结构化结果 + 重试」,不关心业务语义;
 * 2. 走 OpenAI 兼容协议,换供应商改配置即可;
 * 3. 任何异常都向上抛,由调用方决定降级策略(打标失败绝不能影响上传)。
 */
@Component
@Slf4j
public class AiManager {

    @Resource
    private AiConfig aiConfig;

    /**
     * 并发闸门:限制同时进行的模型调用数,防止批量导入时把额度打爆
     * (延迟到首次使用时初始化,避免配置变更后失效)
     */
    private volatile Semaphore limiter;

    private Semaphore getLimiter() {
        if (limiter == null) {
            synchronized (this) {
                if (limiter == null) {
                    limiter = new Semaphore(Math.max(1, aiConfig.getMaxConcurrency()), true);
                }
            }
        }
        return limiter;
    }

    /**
     * 图片打标:给定图片地址,返回建议的名称/分类/标签/简介
     *
     * @param pictureUrl      可公网访问的图片地址
     * @param candidateCategories 候选分类(约束模型只能在其中选,避免分类爆炸)
     * @param candidateTags       候选标签(供模型参考,允许创造新标签)
     * @return 打标结果,失败抛异常
     */
    public PictureTagResult tagPicture(String pictureUrl, List<String> candidateCategories, List<String> candidateTags) {
        if (!aiConfig.isEnabled()) {
            throw new IllegalStateException("AI 未启用(ai.enabled=false)");
        }
        if (StrUtil.isBlank(pictureUrl)) {
            throw new IllegalArgumentException("图片地址为空");
        }
        String prompt = buildTagPrompt(candidateCategories, candidateTags);
        String content = chatWithImage(pictureUrl, prompt);
        return parseTagResult(content);
    }

    /**
     * 构造打标提示词
     * <p>
     * 提示词设计要点(这些细节直接决定产出质量):
     * 1. 明确「只输出 JSON」,否则模型会加一段 "好的,以下是..." 导致解析失败;
     * 2. 分类给定候选范围,否则模型会造出几十个近义分类;
     * 3. 名称要求具体,不要「一张图片」这种废话;
     * 4. 标签给数量上限,避免刷出 20 个无用标签。
     */
    private String buildTagPrompt(List<String> candidateCategories, List<String> candidateTags) {
        String categories = candidateCategories == null || candidateCategories.isEmpty()
                ? "(无,请自行判断)"
                : String.join("、", candidateCategories);
        String tags = candidateTags == null || candidateTags.isEmpty()
                ? "(无)"
                : String.join("、", candidateTags);
        return "你是图库管理助手。请观察这张图片,输出它的元信息。\n"
                + "要求:\n"
                + "1. name: 不超过 12 个字的名称,要具体描述画面内容,不要写\"一张图片\"这类废话;\n"
                + "2. category: 必须从以下候选中选一个,无法判断则留空: " + categories + ";\n"
                + "3. tags: 3 到 5 个中文标签,描述画面主体、场景、风格;" 
                + "可参考已有标签但不强制: " + tags + ";\n"
                + "4. introduction: 一句话描述画面(不超过 50 字),不要评价好坏。\n"
                + "只输出一个 JSON 对象,不要任何解释文字、不要 markdown 代码块。格式:\n"
                + "{\"name\":\"...\",\"category\":\"...\",\"tags\":[\"...\"],\"introduction\":\"...\"}";
    }

    /**
     * 带图片的多模态对话调用
     *
     * @return 模型的文本输出
     */
    private String chatWithImage(String imageUrl, String prompt) {
        JSONObject userContent = new JSONObject();
        JSONArray parts = new JSONArray();
        // 文本部分
        parts.add(new JSONObject().set("type", "text").set("text", prompt));
        // 图片部分(OpenAI 兼容的 image_url 结构)
        parts.add(new JSONObject()
                .set("type", "image_url")
                .set("image_url", new JSONObject().set("url", imageUrl)));
        userContent.set("role", "user");
        userContent.set("content", parts);

        JSONArray messages = new JSONArray();
        messages.add(userContent);

        JSONObject body = new JSONObject();
        body.set("model", aiConfig.getVisionModel());
        body.set("messages", messages);
        body.set("temperature", 0.2);

        return doRequest(JSONUtil.toJsonStr(body));
    }

    /**
     * 发起请求,带并发限制与重试
     */
    private String doRequest(String requestBody) {
        int maxAttempt = Math.max(0, aiConfig.getMaxRetry()) + 1;
        Exception lastError = null;
        for (int attempt = 1; attempt <= maxAttempt; attempt++) {
            Semaphore semaphore = getLimiter();
            boolean acquired = false;
            try {
                acquired = semaphore.tryAcquire(aiConfig.getTimeoutSeconds(), TimeUnit.SECONDS);
                if (!acquired) {
                    throw new IllegalStateException("等待 AI 调用配额超时");
                }
                return sendOnce(requestBody);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("AI 调用被中断", e);
            } catch (Exception e) {
                lastError = e;
                log.warn("AI 调用失败,第 {} 次尝试,原因: {}", attempt, e.getMessage());
                // 最后一次失败就没必要再等
                if (attempt < maxAttempt) {
                    backoff(attempt);
                }
            } finally {
                if (acquired) {
                    semaphore.release();
                }
            }
        }
        throw new IllegalStateException("AI 调用失败(已重试 " + aiConfig.getMaxRetry() + " 次): "
                + (lastError == null ? "unknown" : lastError.getMessage()), lastError);
    }

    /**
     * 单次 HTTP 请求
     */
    private String sendOnce(String requestBody) {
        String url = StrUtil.removeSuffix(aiConfig.getBaseUrl(), "/") + "/chat/completions";
        try (HttpResponse response = HttpRequest.post(url)
                .header("Authorization", "Bearer " + aiConfig.getApiKey())
                .header("Content-Type", "application/json")
                .body(requestBody)
                .timeout(aiConfig.getTimeoutSeconds() * 1000)
                .execute()) {
            String responseBody = response.body();
            if (!response.isOk()) {
                throw new IllegalStateException("HTTP " + response.getStatus() + ": " + StrUtil.sub(responseBody, 0, 300));
            }
            JSONObject json = JSONUtil.parseObj(responseBody);
            // 标准 OpenAI 兼容结构: choices[0].message.content
            JSONArray choices = json.getJSONArray("choices");
            if (choices == null || choices.isEmpty()) {
                throw new IllegalStateException("模型返回为空: " + StrUtil.sub(responseBody, 0, 300));
            }
            String content = choices.getJSONObject(0).getJSONObject("message").getStr("content");
            if (StrUtil.isBlank(content)) {
                throw new IllegalStateException("模型返回内容为空");
            }
            return content;
        }
    }

    /**
     * 指数退避:失败越快重试,遇到限流(429)时给足缓冲
     */
    private void backoff(int attempt) {
        long millis = (long) Math.pow(2, attempt) * 500L;
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 解析模型返回的 JSON
     * <p>
     * 模型的输出并不可靠:可能包 markdown 代码块、可能多一段寒暄、
     * 可能给出非法 JSON。这里做防御式解析,解析不出来就抛异常让上层重试或降级。
     */
    PictureTagResult parseTagResult(String content) {
        String jsonText = extractJson(content);
        if (StrUtil.isBlank(jsonText)) {
            throw new IllegalStateException("模型输出中未找到 JSON: " + StrUtil.sub(content, 0, 300));
        }
        JSONObject json;
        try {
            json = JSONUtil.parseObj(jsonText);
        } catch (Exception e) {
            throw new IllegalStateException("模型输出不是合法 JSON: " + StrUtil.sub(jsonText, 0, 300), e);
        }
        // Hutool 对残缺 JSON 可能不抛异常而是返回空对象,这里补一道校验:
        // 四个字段全空说明解析结果无效,当作失败处理(交由上层重试或降级)
        if (json.isEmpty()
                || (StrUtil.isBlank(json.getStr("name"))
                && StrUtil.isBlank(json.getStr("category"))
                && StrUtil.isBlank(json.getStr("introduction"))
                && json.get("tags") == null)) {
            throw new IllegalStateException("模型输出未包含有效字段: " + StrUtil.sub(jsonText, 0, 300));
        }
        PictureTagResult result = new PictureTagResult();
        result.setName(clean(json.getStr("name")));
        result.setCategory(clean(json.getStr("category")));
        result.setIntroduction(clean(json.getStr("introduction")));
        if (aiConfig != null) {
            result.setModel(aiConfig.getVisionModel());
        }
        // tags 可能是数组也可能是逗号分隔字符串,两种都兼容
        Object rawTags = json.get("tags");
        List<String> tags = new ArrayList<>();
        if (rawTags instanceof JSONArray) {
            JSONArray arr = (JSONArray) rawTags;
            for (Object t : arr) {
                String tag = clean(String.valueOf(t));
                if (StrUtil.isNotBlank(tag) && !tags.contains(tag)) {
                    tags.add(tag);
                }
                if (tags.size() >= 5) {
                    break;
                }
            }
        } else if (rawTags instanceof CharSequence) {
            for (String t : StrUtil.split(String.valueOf(rawTags), ',')) {
                String tag = clean(t);
                if (StrUtil.isNotBlank(tag)) {
                    tags.add(tag);
                }
            }
        }
        result.setTags(tags);
        return result;
    }

    /**
     * 从模型输出中提取 JSON 片段
     * 兼容三种常见形态:纯 JSON / ```json 包裹 / 前后有寒暄文字
     */
    private String extractJson(String content) {
        if (StrUtil.isBlank(content)) {
            return null;
        }
        String text = content.trim();
        // 去掉 markdown 代码块包裹
        if (text.contains("```")) {
            int start = text.indexOf("```");
            int firstNewline = text.indexOf('\n', start);
            int end = text.indexOf("```", firstNewline > 0 ? firstNewline : start);
            if (firstNewline > 0 && end > firstNewline) {
                text = text.substring(firstNewline + 1, end).trim();
            }
        }
        // 截取第一个 { 到最后一个 } 之间的内容
        int left = text.indexOf('{');
        int right = text.lastIndexOf('}');
        if (left >= 0 && right > left) {
            return text.substring(left, right + 1);
        }
        return null;
    }

    /**
     * 清理模型返回的字符串:去空白、去首尾引号、限制长度
     */
    private String clean(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        String v = value.trim();
        if (v.length() >= 2 && (v.startsWith("\"") && v.endsWith("\""))) {
            v = v.substring(1, v.length() - 1);
        }
        return StrUtil.isBlank(v) ? null : StrUtil.sub(v, 0, 200);
    }
}
