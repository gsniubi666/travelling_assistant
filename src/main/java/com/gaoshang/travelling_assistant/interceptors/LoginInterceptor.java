package com.gaoshang.travelling_assistant.interceptors;

import com.gaoshang.travelling_assistant.utils.JwtUtil;
import com.gaoshang.travelling_assistant.utils.ThreadLocalUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class LoginInterceptor implements HandlerInterceptor {
    @Autowired
    private JwtUtil jwtUtil;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        //令牌验证
        String token = request.getHeader("Authorization");
        //验证token
        try {
            //从redis中获取相同的token
            ValueOperations<String, String> operations = stringRedisTemplate.opsForValue();
            String redisToken = operations.get(token);
            if (redisToken==null){
                //token已经失效了
                throw new RuntimeException();
            }
            Map<String, Object> claims = jwtUtil.parseToken(token);

            //把业务数据存储到ThreadLocal中
            ThreadLocalUtil.set(claims);
            //只有剩余时间不足20分钟，才刷新token的过期时间,防止用户操作频繁，每次请求都去写一次redis
            Long ttl = stringRedisTemplate.getExpire(token, TimeUnit.MINUTES);
            if (ttl != null && ttl > 0 && ttl < 20) {
                stringRedisTemplate.expire(token, 1, TimeUnit.HOURS);
            }
            //放行
            return true;
        } catch (Exception e) {
            log.warn("请求未授权或Token已失效, uri={}, reason={}", request.getRequestURI(), e.getMessage());
            //http响应状态码为401
            response.setStatus(401);
            //不放行
            return false;
        }
    }

    @Override
    //拦截器链倒序（先进后出）
    /**
     * `postHandle` 异常了，`afterCompletion` 照样执行（只要 `preHandle=true`）
     * preHandle → Controller → postHandle（正常才走）→ 渲染视图/写响应 → afterCompletion（放行过就一定走）
     */
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        //清空ThreadLocal中的数据
        ThreadLocalUtil.remove();
    }
}
