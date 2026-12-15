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
                .addPathPatterns("/api/user/**",
                        "/api/file/**",
                        "/api/travel/chat",
                        "/api/chat/**")
                .excludePathPatterns("/api/user/login", "/api/user/register");
    }
}
