package com.yourname.mall.config;

import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.guard.service.RequestLimits;
import com.yourname.mall.module.guard.service.RequestLimits.Rule;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class GuardConfig implements WebMvcConfigurer, HandlerInterceptor {
    private final RequestLimits limits;

    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/**");
    }

    @Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler) {
        if (request.getDispatcherType()!=DispatcherType.REQUEST || "OPTIONS".equals(request.getMethod())) return true;
        // 使用 MVC 匹配后的模板，不能通过改变 ID 或查询参数创建新桶。异步二次派发不计数。
        String path=String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        Rule rule=rule(request.getMethod(),path);
        Long uid=UserContext.getUserId();
        boolean byIp=uid==null || rule==Rule.LOGIN || rule==Rule.REGISTER || rule==Rule.CALLBACK;
        limits.check(rule,byIp ? "ip:"+request.getRemoteAddr() : "u:"+uid);
        return true;
    }

    private Rule rule(String method,String path) {
        if ("GET".equals(method) || "HEAD".equals(method)) return Rule.READ;
        if ("POST".equals(method)) {
            if (path.equals("/api/auth/login")) return Rule.LOGIN;
            if (path.equals("/api/auth/register") || path.equals("/api/demo/guest")) return Rule.REGISTER;
            if (path.equals("/api/pay/callback")) return Rule.CALLBACK;
            if (path.equals("/api/orders")) return Rule.ORDER;
            if (path.equals("/api/flash-sales/{id}/join")) return Rule.FLASH;
            if (path.startsWith("/api/admin/ai-settings/") && path.endsWith("/test")) return Rule.PROBE;
        }
        return Rule.WRITE;
    }
}
