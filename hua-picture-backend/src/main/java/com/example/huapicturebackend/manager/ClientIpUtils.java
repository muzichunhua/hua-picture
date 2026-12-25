package com.example.huapicturebackend.manager;

import cn.hutool.core.util.StrUtil;
import jakarta.servlet.http.HttpServletRequest;

/**
 * 客户端真实 IP 解析工具
 * <p>
 * 统一全项目的 IP 获取逻辑,避免各处口径不一致被伪造请求头绕过限流:
 * 1. 仅当请求来自本机反向代理(Nginx)时才信任 X-Real-IP / X-Forwarded-For;
 * 2. X-Real-IP 由 Nginx 直接写入 $remote_addr,不可被客户端伪造,优先使用;
 * 3. X-Forwarded-For 形如 "客户端伪造值, 真实客户端, 代理",取最右侧一段才是可信的客户端地址。
 */
public final class ClientIpUtils {

    private ClientIpUtils() {
    }

    /**
     * 解析客户端真实 IP
     *
     * @param request 当前请求
     * @return 客户端 IP,解析失败时返回 "unknown"
     */
    public static String resolveClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        boolean fromTrustedProxy = "127.0.0.1".equals(remoteAddr) || "0:0:0:0:0:0:0:1".equals(remoteAddr)
                || "::1".equals(remoteAddr);
        if (fromTrustedProxy) {
            // Nginx 的 proxy_set_header X-Real-IP $remote_addr 直接写入真实客户端地址,不可被客户端伪造
            String realIp = request.getHeader("X-Real-IP");
            if (StrUtil.isNotBlank(realIp)) {
                return realIp.trim();
            }
            // X-Forwarded-For 取最右侧一段(代理追加的真实客户端地址)
            String forwarded = request.getHeader("X-Forwarded-For");
            if (StrUtil.isNotBlank(forwarded)) {
                String[] parts = forwarded.split(",");
                return parts[parts.length - 1].trim();
            }
        }
        return StrUtil.isBlank(remoteAddr) ? "unknown" : remoteAddr;
    }
}
