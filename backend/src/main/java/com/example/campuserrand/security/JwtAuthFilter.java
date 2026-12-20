package com.example.campuserrand.security;

import com.example.campuserrand.common.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;

/**
 * JWT 认证过滤器。
 *
 * 所有 /api/** 业务接口都会经过这里校验 token。
 * 过滤器解析用户 id 后，同时写入 request attribute 和兼容性请求头 X-User-Id，
 * 这样既能升级真实认证，又能尽量少改原有控制器签名。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtTokenService jwtTokenService;
    private final ObjectMapper objectMapper;

    public JwtAuthFilter(JwtTokenService jwtTokenService, ObjectMapper objectMapper) {
        this.jwtTokenService = jwtTokenService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/")
                || path.startsWith("/api/auth/")
                || path.startsWith("/api/map/")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs");
    }

    /**
     * 校验 Authorization 头并包装请求。
     * 注意：后续业务操作真正可信的是 token 中的用户 id，而不是前端请求体里的用户 id。
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            writeUnauthorized(response, "请先登录");
            return;
        }

        String token = auth.substring("Bearer ".length()).trim();
        try {
            Long userId = jwtTokenService.parseUserId(token);
            request.setAttribute(CurrentUserContext.ATTR_USER_ID, userId);
            // 兼容旧控制器：让 @RequestHeader("X-User-Id") 读到 token 解析出的用户 id。
            HttpServletRequestWrapper wrapped = new HttpServletRequestWrapper(request) {
                @Override
                public String getHeader(String name) {
                    if ("X-User-Id".equalsIgnoreCase(name)) {
                        return String.valueOf(userId);
                    }
                    return super.getHeader(name);
                }

                @Override
                public Enumeration<String> getHeaders(String name) {
                    if ("X-User-Id".equalsIgnoreCase(name)) {
                        return Collections.enumeration(Collections.singletonList(String.valueOf(userId)));
                    }
                    return super.getHeaders(name);
                }
            };
            filterChain.doFilter(wrapped, response);
        } catch (Exception ex) {
            writeUnauthorized(response, "登录已过期，请重新登录");
        }
    }

    /**
     * 未登录或 token 失效时直接返回统一 JSON，而不是让浏览器收到默认 401 页面。
     */
    private void writeUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.fail(message)));
    }
}
