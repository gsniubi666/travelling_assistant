package com.gaoshang.travelling_assistant.config;

import com.gaoshang.travelling_assistant.interceptors.LoginInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {
    private final LoginInterceptor loginInterceptor;
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/api/user/**", "/api/file/**","/api/travel/**","/api/chat/**") // 目前只拦截用户与文件接口，旅游/对话接口先放行方便联调
                .excludePathPatterns("/api/user/login", "/api/user/register");
    }
}
