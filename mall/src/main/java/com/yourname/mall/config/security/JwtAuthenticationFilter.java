package com.yourname.mall.config.security;

import com.yourname.mall.common.util.JwtUtil;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.user.service.AccountVersion;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * JWT 认证过滤器。
 *
 * 关键是 finally 里清理 ThreadLocal ——
 * 不清理的话，Tomcat 线程池复用会把这个用户身份带给下一个请求，
 * 这是非常隐蔽且严重的越权 bug。
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @org.springframework.beans.factory.annotation.Value("${mall.demo.enabled:false}")
    private boolean demo;
    private final JwtUtil jwtUtil;
    private final AccountVersion versions;

    private static final String HEADER = "Authorization";
    private static final String PREFIX = "Bearer ";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        try {
            String token = resolveToken(request);
            if (StringUtils.hasText(token)) {
                Claims claims = jwtUtil.parse(token);
                if (claims != null && active(claims)) {
                    Long userId = Long.valueOf(claims.getSubject());
                    String role = claims.get("role", String.class);
                    String username = claims.get("username", String.class);

                    UserContext.set(userId);

                    var auth = new UsernamePasswordAuthenticationToken(
                            username,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + (role == null ? "USER" : role)))
                    );
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
            chain.doFilter(request, response);
        } finally {
            UserContext.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private boolean active(Claims claims) {
        // 正常站和访客站的登录凭证不能混用，即使部署时误用了相同签名密钥。
        String role=claims.get("role",String.class);
        if ("GUEST".equals(role) || demo != "DEMO".equals(role)) return false;
        long id=Long.parseLong(claims.getSubject());
        return demo ? versions.activeGuest(id,claims.get("username",String.class))
                : versions.active(id,(Number)claims.get("ver"));
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HEADER);
        if (StringUtils.hasText(header) && header.startsWith(PREFIX)) {
            return header.substring(PREFIX.length()).trim();
        }
        return null;
    }
}
