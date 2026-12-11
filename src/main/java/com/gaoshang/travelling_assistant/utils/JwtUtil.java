package com.gaoshang.travelling_assistant.utils;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.Map;
@Component //只有 Spring 容器创建并管理的对象，@Value 才会生效
public class JwtUtil {
    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expire-seconds}")
    private long expireSeconds;

	
	//接收业务数据,生成token并返回
    public  String genToken(Map<String, Object> claims) {
        Date now = new Date();
        Date expireAt = new Date(now.getTime() + expireSeconds * 1000);
        return JWT.create()
                .withClaim("claims", claims)
                .withExpiresAt(expireAt)
                .sign(Algorithm.HMAC256(secret));
    }

	//接收token,验证token,并返回业务数据
    public  Map<String, Object> parseToken(String token) {
        return JWT.require(Algorithm.HMAC256(secret))
                .build()
                .verify(token)
                .getClaim("claims")
                .asMap();
    }

}
