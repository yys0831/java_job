package com.gk.study.filter;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;

/**
 * 链路追踪过滤器。
 *
 * <p>为每个进入系统的请求生成一个 traceId，做三件事：</p>
 * <ol>
 *   <li>放进 {@link MDC}，于是这一条请求打出的<b>所有日志</b>都会自动带上它（见 logback 的 pattern）；</li>
 *   <li>塞进响应头 {@code X-Trace-Id}，前端报错时把这一串复制给后端就能精确定位；</li>
 *   <li>发生异常时随统一响应体的 {@code trace} 字段一起返回。</li>
 * </ol>
 *
 * <p>前置过滤器，{@link Ordered#HIGHEST_PRECEDENCE} 保证它最先执行、最后收尾，
 * 这样后续所有过滤器与拦截器的日志都在追踪范围内。</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    /** MDC 中的键名，需与 logback-spring.xml 里的 %X{traceId} 对应 */
    public static final String TRACE_ID_KEY = "traceId";

    /** 对外暴露的响应头 */
    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    /** 只接受这种形态的外部 traceId，防止被注入奇怪内容 */
    private static final String SAFE_PATTERN = "^[0-9a-zA-Z_-]{4,64}$";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        // 上游网关若已生成 traceId 就复用，便于跨系统串联链路
        String traceId = request.getHeader(TRACE_ID_HEADER);
        if (traceId == null || !traceId.matches(SAFE_PATTERN)) {
            traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }

        MDC.put(TRACE_ID_KEY, traceId);
        response.setHeader(TRACE_ID_HEADER, traceId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            // 必须清理：线程来自池，不清理会污染下一个请求的日志
            MDC.remove(TRACE_ID_KEY);
        }
    }

    /** 读取当前线程的 traceId，供异常处理器使用 */
    public static String currentTraceId() {
        String id = MDC.get(TRACE_ID_KEY);
        return id == null ? "-" : id;
    }
}
