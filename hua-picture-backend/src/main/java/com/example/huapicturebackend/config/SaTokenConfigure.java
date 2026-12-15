package com.example.huapicturebackend.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.strategy.SaAnnotationStrategy;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.annotation.PostConstruct;

/**
 * Sa-Token 开启注解和配置
 */
@Configuration
public class SaTokenConfigure implements WebMvcConfigurer {

    // 注册 Sa-Token 拦截器,打开注解式鉴权功能
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor()).addPathPatterns("/**");
    }

    @PostConstruct
    public void rewriteSaStrategy() {
        // 重写 Sa-Token 的注解处理器,增加注解合并功能
        // (自定义 @SaSpaceCheckPermission 通过 @AliasFor 组合 @SaCheckPermission,需要合并注解才能解析)
        SaAnnotationStrategy.instance.getAnnotation = (element, annotationClass) ->
                AnnotatedElementUtils.getMergedAnnotation(element, annotationClass);
    }
}
