package com.example.huapicturebackend.config;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 跨域配置(收紧版)
 * <p>
 * 禁止通配 Origin + allowCredentials 的组合(否则任意站点可携带登录态调用接口)。
 * 允许来源通过配置项 {@code cors.allowed-origins} 指定,逗号分隔;
 * 生产环境前后端同域部署时推荐留空(不开启跨域),或只填自己的域名。
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    /**
     * 允许的 Origin 列表,逗号分隔;为空则不注册跨域规则
     */
    @Value("${cors.allowed-origins:}")
    private String allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (allowedOrigins == null || allowedOrigins.isBlank()) {
            // 未配置则不放行任何跨域(同源请求不受影响)
            return;
        }
        String[] origins = allowedOrigins.split(",");
        for (int i = 0; i < origins.length; i++) {
            origins[i] = origins[i].trim();
        }
        registry.addMapping("/**")
                .allowCredentials(true)
                .allowedOrigins(origins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .maxAge(3600);
    }

}
