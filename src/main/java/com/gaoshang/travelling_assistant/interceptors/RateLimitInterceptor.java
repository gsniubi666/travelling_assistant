package com.gaoshang.travelling_assistant.interceptors;


import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaoshang.travelling_assistant.annotation.RateLimit;
import com.gaoshang.travelling_assistant.utils.ThreadLocalUtil;
import com.gaoshang.travelling_assistant.vo.Result;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;

/**
 * 基于 Redis ZSET + Lua 脚本的滑动窗口限流拦截器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Lua 滑动窗口脚本（保证清理过期记录、统计次数、写入本次记录的原子性）
     * 返回值：1 = 放行，0 = 触发限流
     * 用来封装一条 Redis Lua 脚本、返回值类型，配合 `RedisTemplate.execute` 执行原子脚本
     */
    private static final DefaultRedisScript<Long> SLIDING_WINDOW_SCRIPT;

    static {
        SLIDING_WINDOW_SCRIPT = new DefaultRedisScript<>();
        SLIDING_WINDOW_SCRIPT.setResultType(Long.class);
        /**
         *  1. 把传进来的字符串参数转成数字（ARGV 里的东西默认都是字符串）
         * local key = KEYS[1]
         * local now = tonumber(ARGV[1] )
         * local windowMs = tonumber(ARGV[2])
         * local maxCount = tonumber(ARGV[3])
         * local member = ARGV[4]
         *
         * 2. ZREMRANGEBYSCORE：按分数区间删除元素
         * 删除 score 在 [0, now - windowMs] 之间的所有旧请求（也就是滑出窗口的过期记录）
         * redis.call('ZREMRANGEBYSCORE', key, 0, now - windowMs)
         * 3. ZCARD：统计当前 ZSET 里还剩多少个元素（即窗口期内的有效请求数）
         * local current = redis.call('ZCARD', key)
         *
         * 4. 如果已经达到或超过上限，直接返回 0（触发限流，不再写入本次请求）
         * if current >= maxCount then
         *     return 0
         * end
         *
         * 5. ZADD：没超限，把本次请求加入 ZSET，score=当前时间戳，member=唯一串
         * redis.call('ZADD', key, now, member)

         *  6. PEXPIRE：给这个 Key 设置毫秒级过期时间（等于窗口大小）
         *  作用：如果用户之后不聊了，60秒后 Redis 自动回收这个 Key，不浪费内存
         * redis.call('PEXPIRE', key, windowMs)

         * 7. 返回 1（放行）
         * return 1
         */
        SLIDING_WINDOW_SCRIPT.setScriptText(
                "local key = KEYS[1]\n" +
                        "local now = tonumber(ARGV[1])\n" +
                        "local windowMs = tonumber(ARGV[2])\n" +
                        "local maxCount = tonumber(ARGV[3])\n" +
                        "local member = ARGV[4]\n" +
                        "redis.call('ZREMRANGEBYSCORE', key, 0, now - windowMs)\n" +
                        "local current = redis.call('ZCARD', key)\n" +
                        "if current >= maxCount then\n" +
                        "    return 0\n" +
                        "end\n" +
                        "redis.call('ZADD', key, now, member)\n" +
                        "redis.call('PEXPIRE', key, windowMs)\n" +
                        "return 1"
        );
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 0. 忽略 SseEmitter 异步完成时的 ASYNC 二次调度，只对真实初始请求限流计数
        if (!DispatcherType.REQUEST.equals(request.getDispatcherType())) {
            return true;
        }

        // 1. 只拦截方法处理器，且方法上必须标注了 @RateLimit
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        RateLimit rateLimit = handlerMethod.getMethodAnnotation(RateLimit.class);
        if (rateLimit == null) {
            return true;
        }

        // 2. 确定限流主体：直接使用已登录用户的 userId
        Map<String, Object> claims = ThreadLocalUtil.get();
        if (claims == null || claims.get("id") == null) {
            return true;
        }
        String identity = "user:" + claims.get("id");
        String key = "travel:rate_limit:" + request.getRequestURI() + ":" + identity;

        long now = System.currentTimeMillis();
        long windowMs = rateLimit.windowSeconds() * 1000L;
        String member = now + "-" + UUID.randomUUID().toString().substring(0, 8);

        Long allowed;
        try {
            allowed = stringRedisTemplate.execute(
                    SLIDING_WINDOW_SCRIPT,
                    Collections.singletonList(key),
                    String.valueOf(now),
                    String.valueOf(windowMs),
                    String.valueOf(rateLimit.maxCount()),
                    member
            );
        } catch (Exception e) {
            // Redis 异常时降级放行，避免限流组件故障影响正常业务
            log.error("滑动窗口限流执行异常，降级放行, key={}, err={}", key, e.getMessage());
            return true;
        }

        if (allowed != null && allowed == 0L) {
            log.warn("触发接口限流, uri={}, identity={}, limit={}/{}s",
                    request.getRequestURI(), identity, rateLimit.maxCount(), rateLimit.windowSeconds());
            response.setStatus(429);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(objectMapper.writeValueAsString(
                    Result.fail(429, "请求过于频繁，请稍后再试")
            ));
            return false;
        }

        return true;
    }
}
