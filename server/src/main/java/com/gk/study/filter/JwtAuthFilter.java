package com.gk.study.filter;

import com.gk.study.entity.User;
import com.gk.study.security.AuthContext;
import com.gk.study.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 认证过滤器 —— 负责<b>识别"你是谁"</b>。
 *
 * <p><b>过滤器与拦截器的职责划分（本项目采用的方案）：</b></p>
 * <pre>
 *   请求 ──▶ TraceIdFilter       生成链路 ID
 *          ──▶ XssFilter          清洗入参
 *          ──▶ JwtAuthFilter      【认证】解析 token → 放入 AuthContext（不做拦截）
 *          ──▶ DispatcherServlet
 *                 └─▶ AccessInterceptor  【鉴权】读 @Access 注解 + AuthContext → 决定放行/拒绝
 *          ──▶ Controller / Service
 * </pre>
 *
 * <ul>
 *   <li><b>过滤器</b>工作在 Servlet 层，拿不到 Handler 方法，也就看不到 {@code @Access} 注解，
 *       所以它只做"解析身份"这一件与业务无关的事，无论成功失败都放行；</li>
 *   <li><b>拦截器</b>工作在 Spring MVC 层，能拿到 {@link org.springframework.web.method.HandlerMethod}，
 *       因此由它读注解做"这个接口需要什么权限"的判定。</li>
 * </ul>
 *
 * <p>这样拆开的好处：身份解析只做一次（原来拦截器里每请求查一次库），
 * 且 Controller / Service 需要当前用户时直接 {@link AuthContext#get()} 即可，
 * 不用再把 token 一层层往下传。</p>
 *
 * <p><b>兼容性：</b>老版本库里存的是 {@code MD5(用户名+盐)} 这类不透明 token，
 * 无法离线解析，因此 {@link UserService#resolveByToken(String)} 内部做了兜底：
 * 是 JWT 就按 JWT 校验，不是就回落到"拿 token 查库"。用户重新登录后拿到的
 * 就是标准 JWT，自然完成升级。</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(JwtAuthFilter.class);

    /** 放进 request attribute 的键，Controller 可用 {@code HttpServletRequest} 取 */
    public static final String ATTR_CURRENT_USER = "currentUser";

    /** 依次尝试的请求头：前台用 TOKEN，后台管理端用 ADMINTOKEN，另兼容标准 Authorization */
    private static final String[] TOKEN_HEADERS = {"TOKEN", "ADMINTOKEN", "Authorization"};

    private static final String BEARER_PREFIX = "Bearer ";

    private final UserService userService;

    public JwtAuthFilter(UserService userService) {
        this.userService = userService;
    }

    /** 静态资源与接口文档不必解析登录态，省掉无谓的数据库查询 */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri.contains("/staticfiles/")
                || uri.contains("/doc.html")
                || uri.contains("/webjars/")
                || uri.contains("/v3/api-docs");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = extractToken(request);
        if (token != null) {
            try {
                User user = userService.resolveByToken(token);
                if (user != null) {
                    AuthContext.set(user);
                    request.setAttribute(ATTR_CURRENT_USER, user);
                } else {
                    logger.debug("token 无效或已过期，按匿名请求处理：{}", request.getRequestURI());
                }
            } catch (Exception e) {
                // 认不出身份不等于请求非法，交给拦截器按注解决定是否拒绝
                logger.warn("解析登录态失败：{}", e.getMessage());
            }
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            // 关键：线程会被复用，不清理会导致下个请求"继承"上一个用户的身份
            AuthContext.clear();
        }
    }

    /** 从多个候选请求头里取出 token，并剥掉 Bearer 前缀 */
    private String extractToken(HttpServletRequest request) {
        for (String header : TOKEN_HEADERS) {
            String value = request.getHeader(header);
            if (value == null) {
                continue;
            }
            value = value.trim();
            if (value.isEmpty() || "null".equalsIgnoreCase(value) || "undefined".equalsIgnoreCase(value)) {
                continue;
            }
            if (value.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
                value = value.substring(BEARER_PREFIX.length()).trim();
            }
            if (!value.isEmpty()) {
                return value;
            }
        }
        return null;
    }
}
