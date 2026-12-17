package com.gaoshang.travelling_assistant.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口滑动窗口限流注解
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {
    /**
     * 滑动时间窗口大小（秒），默认 60 秒
     */
    int windowSeconds() default 60;

    /**
     * 窗口期内允许的最大请求次数，默认 10 次
     */
    int maxCount() default 10;
}
