package com.example.campuserrand.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/**
 * JWT 生成与解析服务。
 *
 * 课设采用轻量 token 认证：登录后把用户 id 写入 token subject，
 * 后续请求通过签名校验还原当前用户，不引入 OAuth 等复杂体系。
 */
@Component
public class JwtTokenService {
    private final SecretKey secretKey;
    private final long expireSeconds;

    public JwtTokenService(@Value("${campus-errand.auth.jwt-secret}") String secret,
                           @Value("${campus-errand.auth.expire-seconds:86400}") long expireSeconds) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireSeconds = expireSeconds;
    }

    public String generateToken(Long userId) {
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(expireSeconds);
        return Jwts.builder()
                .setSubject(String.valueOf(userId))
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(expiry))
                .signWith(secretKey, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * 校验 token 签名和过期时间，并从 subject 中取回用户 id。
     */
    public Long parseUserId(String token) {
        Claims claims = Jwts.parserBuilder().setSigningKey(secretKey).build()
                .parseClaimsJws(token)
                .getBody();
        return Long.parseLong(claims.getSubject());
    }
}
