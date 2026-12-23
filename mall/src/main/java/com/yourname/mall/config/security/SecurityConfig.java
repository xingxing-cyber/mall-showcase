package com.yourname.mall.config.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yourname.mall.common.result.Result;
import com.yourname.mall.common.result.ResultCode;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Spring Security 配置。
 *
 * 核心思路：
 * - 无状态（STATELESS），不用 Session，全靠 JWT
 * - 用户端 /api/** 需登录；后台按岗位授权，未显式分配的接口仅超级管理员可用
 * - 商品浏览、文档、健康检查放行
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectMapper objectMapper;
    @org.springframework.beans.factory.annotation.Value("${mall.demo.enabled:false}")
    private boolean demo;

    /** 白名单：不需要登录即可访问 */
    private static final String[] PUBLIC_URLS = {
            "/api/auth/**",              // 登录注册
            "/api/categories/**",        // 分类
            "/api/products/**",          // 商品浏览（含详情、评价列表）
            "/api/pay/callback",         // 支付回调（第三方来调，靠验签）
            "/doc.html",
            "/webjars/**",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/actuator/health",
            "/error",
            "/upload/**"
    };

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(HttpMethod.GET,"/api/demo/status").permitAll();
                    if (demo) {
                        // 访客模式单独列出可用的请求方法和路径，不继承正常站的登录、回调和后台权限。
                        auth.dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ASYNC).permitAll()
                            .requestMatchers(HttpMethod.OPTIONS,"/**").permitAll()
                            .requestMatchers(HttpMethod.GET,"/actuator/health","/api/store",
                                    "/api/products","/api/products/*","/api/products/*/reviews","/api/categories",
                                    "/api/media/*","/api/flash-sales").permitAll()
                            .requestMatchers(HttpMethod.POST,"/api/demo/guest").permitAll()
                            // 后台仅开放逐项审核过的查询；仅本人及明确标记的公共样例。
                            .requestMatchers(HttpMethod.GET,"/api/admin/statistics","/api/admin/statistics/period",
                                    "/api/admin/products","/api/admin/products/{id:[0-9]+}","/api/admin/inventory",
                                    "/api/admin/flash-sales","/api/admin/banners","/api/admin/announcements",
                                    "/api/admin/orders","/api/admin/orders/shipments","/api/admin/orders/refunds",
                                    "/api/admin/users","/api/admin/coupons","/api/admin/product-cache",
                                    "/api/admin/protection","/api/demo/tools",
                                    "/api/demo/orders/*","/api/demo/users/*/orders","/api/demo/benefits/*","/api/demo/example-run").hasRole("DEMO")
                            .requestMatchers(HttpMethod.GET,"/api/user/info","/api/user/summary","/api/user/favorites",
                                    "/api/user/favorites/*","/api/user/history","/api/cart","/api/orders","/api/orders/*",
                                    "/api/addresses","/api/coupons","/api/benefits","/api/messages","/api/messages/unread",
                                    "/api/ai/quota","/api/ai/sessions","/api/ai/sessions/*/messages","/api/ai/guides").hasRole("DEMO")
                            .requestMatchers(HttpMethod.POST,"/api/demo/replay","/api/demo/tools/test","/api/cart","/api/orders/quote",
                                    "/api/ai/chat","/api/ai/chat/stream","/api/orders").hasRole("DEMO")
                            .requestMatchers(HttpMethod.PUT,"/api/cart/*","/api/cart/*/checked","/api/user/favorites/*",
                                    "/api/user/history/*").hasRole("DEMO")
                            .requestMatchers(HttpMethod.DELETE,"/api/cart/*","/api/user/favorites/*","/api/user/history/*",
                                    "/api/user/history").hasRole("DEMO")
                            .anyRequest().denyAll();
                        return;
                    }
                    auth
                        .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ASYNC).permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/media/*").permitAll()
                        .requestMatchers("/api/demo/**").denyAll()
                        .requestMatchers(PUBLIC_URLS).permitAll()
                        .requestMatchers(HttpMethod.GET,"/api/store","/api/flash-sales").permitAll()
                        // 所有未列出的后台操作（包括分配角色、改配置、看日志）均仅限超级管理员。
                        .requestMatchers("/api/admin/inventory").hasAnyRole("ADMIN","OPS","WAREHOUSE")
                        .requestMatchers("/api/admin/reviews/**").hasAnyRole("ADMIN","OPS","SUPPORT")
                        .requestMatchers("/api/admin/products/**","/api/admin/categories/**","/api/admin/statistics/**",
                                "/api/admin/flash-sales/**","/api/admin/coupons/**","/api/admin/banners/**","/api/admin/announcements/**",
                                "/api/admin/users/**","/api/admin/benefits/**").hasAnyRole("ADMIN","OPS")
                        .requestMatchers(HttpMethod.GET,"/api/admin/orders/pending-counts","/api/admin/orders/*/items",
                                "/api/admin/orders/*/fulfillment").hasAnyRole("ADMIN","WAREHOUSE","SUPPORT")
                        .requestMatchers("/api/admin/orders/shipments","/api/admin/orders/*/ship").hasAnyRole("ADMIN","WAREHOUSE")
                        .requestMatchers("/api/admin/orders","/api/admin/orders/refunds","/api/admin/orders/*/refund/*").hasAnyRole("ADMIN","SUPPORT")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // 其余 /api 下的全部需要登录
                        .anyRequest().authenticated();
                })
                // 未登录：返回 401 + JSON，别返回默认的登录页
                .exceptionHandling(eh -> eh
                        .authenticationEntryPoint((req, res, e) ->
                                writeJson(res, HttpServletResponse.SC_UNAUTHORIZED,
                                        Result.fail(ResultCode.UNAUTHORIZED, "未登录或登录已过期")))
                        .accessDeniedHandler((req, res, e) ->
                                writeJson(res, HttpServletResponse.SC_FORBIDDEN,
                                        Result.fail(ResultCode.FORBIDDEN, "无权限访问")))
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // BCrypt：自带盐，同一密码每次加密结果不同
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cfg = new CorsConfiguration();
        // 开发期允许本地前端；生产环境改成你的域名
        cfg.setAllowedOriginPatterns(List.of("http://localhost:*", "http://127.0.0.1:*",
                "https://www.xinnanz.top", "https://xinnanz.top"));
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(List.of("*"));
        cfg.setAllowCredentials(true);
        cfg.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cfg);
        return source;
    }

    private void writeJson(HttpServletResponse res, int status, Result<?> body) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        res.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
