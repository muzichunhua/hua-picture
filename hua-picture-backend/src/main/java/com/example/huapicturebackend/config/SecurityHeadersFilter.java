package com.example.huapicturebackend.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 安全响应头过滤器
 * <p>
 * 为所有响应(包括异常/401 响应)统一补充浏览器安全相关响应头,
 * 防止点击劫持、MIME 嗅探、Referer 泄露等问题。
 * 其中 CSP 只允许同源资源,前端为 Vite 打包产物,无需内联脚本。
 */
@Component
@Order(0)
public class SecurityHeadersFilter extends OncePerRequestFilter {

    /**
     * 是否启用 CSP(开发环境热更新使用内联脚本,可关闭)
     */
    @Value("${security.headers.csp-enabled:true}")
    private boolean cspEnabled;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        if (cspEnabled && !isApiDocRequest(request)) {
            response.setHeader("Content-Security-Policy",
                    "default-src 'self'; img-src 'self' data: blob: https:; style-src 'self' 'unsafe-inline'; " +
                            "script-src 'self'; connect-src 'self'; frame-ancestors 'none'; base-uri 'self'");
        }
        // 仅在 HTTPS 请求时下发 HSTS,避免本地 HTTP 开发被浏览器强制升级
        if (request.isSecure()) {
            response.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        }
        filterChain.doFilter(request, response);
    }

    /**
     * 接口文档页面(knife4j/springdoc)使用内联脚本与外部资源,不套用严格 CSP
     */
    private boolean isApiDocRequest(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri == null) {
            return false;
        }
        return uri.contains("/doc.html")
                || uri.contains("/v3/api-docs")
                || uri.contains("/swagger-resources")
                || uri.contains("/webjars/");
    }
}
