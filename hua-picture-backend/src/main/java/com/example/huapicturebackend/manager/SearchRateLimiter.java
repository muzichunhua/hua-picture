package com.example.huapicturebackend.manager;

import cn.hutool.core.util.StrUtil;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 搜索接口限流器(按 IP 的固定窗口计数)
 * <p>
 * 为什么需要它:图片搜索是 {@code LIKE '%词%'} 的全表扫描,无法走索引。
 * 若不加限制,单个客户端写个循环就能占满数据库连接池,把整站拖垮
 * (HikariCP 默认只有 10 个连接,上传/详情/首页共用同一个池)。
 * <p>
 * 实现:Redis 计数器 + 窗口过期。多实例部署时天然共享计数。
 * Redis 不可用时限流器放行(fail-open),避免缓存故障连带搜索完全不可用。
 */
@Component
@Slf4j
public class SearchRateLimiter {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /** 窗口内允许的最大搜索次数,配置项 search-guard.max-requests */
    @Value("${search-guard.max-requests:10}")
    private int maxRequests;

    /** 计数窗口长度(秒),配置项 search-guard.window-seconds */
    @Value("${search-guard.window-seconds:10}")
    private long windowSeconds;

    /** 限流总开关,配置项 search-guard.enabled */
    @Value("${search-guard.enabled:true}")
    private boolean enabled;

    /**
     * 尝试放行一次搜索请求
     *
     * @param request 当前请求,用于解析客户端 IP
     * @return true-放行;false-超限,应拒绝
     */
    public boolean tryAcquire(HttpServletRequest request) {
        if (!enabled) {
            return true;
        }
        String clientIp = resolveClientIp(request);
        String counterKey = "searchRate:" + clientIp;
        try {
            Long count = stringRedisTemplate.opsForValue().increment(counterKey);
            // 首次计数时设置窗口过期,窗口结束后计数自动清零
            if (count != null && count == 1L) {
                stringRedisTemplate.expire(counterKey, Duration.ofSeconds(windowSeconds));
            }
            return count == null || count <= maxRequests;
        } catch (Exception e) {
            // Redis 故障时放行:限流是保护手段,不该成为搜索可用性的单点
            log.warn("搜索限流器不可用,本次请求放行: {}", e.getMessage());
            return true;
        }
    }

    /**
     * 解析客户端真实 IP
     * <p>
     * 生产环境若位于反向代理之后,{@link HttpServletRequest#getRemoteAddr()} 拿到的是
     * 代理的地址,所有用户会共用一个限流额度,因此优先读取 X-Forwarded-For 的第一段。
     */
    private static String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StrUtil.isNotBlank(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (StrUtil.isNotBlank(realIp)) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }
}
