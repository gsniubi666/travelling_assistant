package com.gaoshang.travelling_assistant.config;

import com.gaoshang.travelling_assistant.interceptors.LoginInterceptor;
import com.gaoshang.travelling_assistant.interceptors.RateLimitInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {
    //登录拦截器：负责校验用户登录状态（如 Token 校验) 登录鉴权
    private final LoginInterceptor loginInterceptor;
    private final RateLimitInterceptor rateLimitInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 顺序 1：登录鉴权拦截器（把 /api/travel/recommend 也纳入登录拦截）
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/api/user/**",
                        "/api/file/**",
                        "/api/travel/chat",
                        "/api/travel/recommend",
                        "/api/chat/**")
                .excludePathPatterns("/api/user/login", "/api/user/register")
                .order(1);

        // 顺序 2：滑动窗口限流拦截器（必须在登录拦截器之后，才能从 ThreadLocal 拿到 userId）
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/api/travel/chat", "/api/travel/recommend")
                .order(2);
    }
}
