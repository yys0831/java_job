package com.gk.study.interceptor;

import com.google.gson.Gson;
import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.OpLog;
import com.gk.study.entity.User;
import com.gk.study.filter.TraceIdFilter;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.service.OpLogService;
import com.gk.study.utils.IpUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.handler.HandlerInterceptorAdapter;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 接口鉴权 + 操作日志拦截器。
 *
 * <p><b>职责边界：</b>身份识别（解析 token、查出用户）已经在
 * {@code JwtAuthFilter} 里做完了，结果放在 {@link AuthContext}。
 * 本拦截器只负责回答一个问题：<i>「这个接口需要什么权限？当前身份够不够？」</i>
 * 因此它<b>不再查库</b>，比原实现每请求少一次数据库往返。</p>
 *
 * <p><b>本类修掉的几个原有问题：</b></p>
 * <ol>
 *   <li>原 {@code afterCompletion} 对<b>所有</b>请求都写一条 op_log，
 *       包括静态图片、接口文档。首页加载 18 张封面图就会产生 18 条 INSERT，
 *       既污染审计日志又白白拖慢响应。现在只对真正的接口调用（HandlerMethod）记录，
 *       且可用 {@code app.log.op-log-enabled=false} 整体关闭。</li>
 *   <li>原代码把 {@code User-Agent} 直接写库，而 {@code b_op_log.re_ua} 只有
 *       varchar(512)；遇到超长 UA（常见于爬虫）会抛
 *       {@code Data too long for column}，把一次正常请求变成 500。这里做了截断。</li>
 *   <li>{@code AccessLevel.SUPER} 在原来会落到方法末尾的 {@code return true} 上，
 *       等于不校验。现在明确按"平台管理员"处理。</li>
 *   <li>写日志动作本身包了 try-catch：日志失败绝不能让业务请求失败。</li>
 * </ol>
 */
@Component
public class AccessInterceptor extends HandlerInterceptorAdapter {

    private static final Logger logger = LoggerFactory.getLogger(AccessInterceptor.class);

    /** 是否记录操作日志的 request 属性名 */
    private static final String ATTR_RECORD_OP_LOG = "_recordOpLog";

    /** 是否打印接口访问日志的 request 属性名（与 op_log 落库解耦） */
    private static final String ATTR_LOG_REQUEST = "_logRequest";

    private static final String ATTR_START_TIME = "_startTime";

    /** 与 b_op_log.re_ua 的列长度保持一致 */
    private static final int UA_MAX_LENGTH = 512;
    private static final int URL_MAX_LENGTH = 512;

    /** 慢请求阈值（毫秒）：超过就以 WARN 级别打出来，便于定位性能问题 */
    private static final long SLOW_REQUEST_MS = 1000;

    private static OpLogService opLogService;

    /**
     * 鉴权总开关。默认开启；答辩现场若出现意外，可在 application.yml 里把
     * app.auth.enabled 改成 false 立即关掉全部鉴权，无需改代码重新打包。
     */
    @Value("${app.auth.enabled:true}")
    private boolean authEnabled;

    /** 操作日志开关。高并发场景可关闭以减少数据库写入 */
    @Value("${app.log.op-log-enabled:true}")
    private boolean opLogEnabled;

    /**
     * 接口访问日志开关（默认开启）。
     *
     * <p>它与 {@code op-log-enabled} 是<b>两件事</b>：op_log 是"落库的业务审计记录"，
     * 关掉它是为了省数据库写入；而访问日志是"打到日志文件里的排查线索"，
     * 一旦连它都关了，出问题时连"哪个接口被调过、耗时多少"都无从查起。
     * 因此两者各有开关，默认都开。</p>
     */
    @Value("${app.log.access-log-enabled:true}")
    private boolean accessLogEnabled;

    @Autowired
    public void setOpLogService(OpLogService service) {
        // 为解决先@Component 后@Autowired失效的方案
        AccessInterceptor.opLogService = service;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {

        request.setAttribute(ATTR_START_TIME, System.currentTimeMillis());

        // 静态资源（图片、接口文档等）不是接口调用，既不鉴权也不记日志
        if (!(handler instanceof HandlerMethod)) {
            request.setAttribute(ATTR_RECORD_OP_LOG, Boolean.FALSE);
            request.setAttribute(ATTR_LOG_REQUEST, Boolean.FALSE);
            return true;
        }
        request.setAttribute(ATTR_RECORD_OP_LOG, Boolean.valueOf(opLogEnabled));
        request.setAttribute(ATTR_LOG_REQUEST, Boolean.valueOf(accessLogEnabled));

        // CORS 预检请求不带自定义头，必须直接放行，否则跨域会失败
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        Method method = ((HandlerMethod) handler).getMethod();
        Access access = method.getAnnotation(Access.class);
        if (access == null) {
            // 没有 @Access 注解 = 公开接口
            return true;
        }
        if (!authEnabled) {
            return true;
        }

        // ---------------- 管理级：平台管理员(3) 与 企业HR(2) ----------------
        if (access.level() == AccessLevel.ADMIN || access.level() == AccessLevel.SUPER) {
            User current = AuthContext.get();
            boolean isSuper = access.level() == AccessLevel.SUPER;
            boolean pass = current != null && (isSuper
                    ? AuthContext.isPlatformAdmin()
                    : AuthContext.isAdminLevel());
            if (pass) {
                return true;
            }
            logger.warn("管理级鉴权失败 uri={} userId={} need={}",
                    request.getRequestURI(), AuthContext.userId(), access.level());
            writeResponse(response, new APIResponse(ResponeCode.FAIL,
                    isSuper ? "需要超级管理员权限" : "无操作权限，请先以管理员或企业账号登录"));
            return false;
        }

        // ---------------- 登录用户级：求职者 / 企业HR / 管理员均可 ----------------
        if (access.level() == AccessLevel.LOGIN || access.level() == AccessLevel.DEMO) {
            if (AuthContext.isLogin()) {
                return true;
            }
            logger.warn("登录鉴权失败 uri={}", request.getRequestURI());
            writeResponse(response, new APIResponse(ResponeCode.UNAUTHORIZED, "未登录或登录已过期，请重新登录"));
            return false;
        }

        return true;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
                           ModelAndView modelAndView) throws Exception {
        // 无后置处理逻辑
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception ex) throws Exception {
        Object start = request.getAttribute(ATTR_START_TIME);
        if (start == null) {
            return;
        }
        long diff = System.currentTimeMillis() - (Long) start;

        // ---------------- 统一接口访问日志 ----------------
        // 刻意与 op_log 落库解耦：op_log 可以关（省数据库写入），但访问日志要留着 ——
        // 否则一旦关掉 op-log，连"这个接口到底被调过没有"都查不到。
        // 这里能取到 userId，是因为本方法运行在 DispatcherServlet 内部，
        // 此时 JwtAuthFilter 的 finally（AuthContext.clear()）还没有执行。
        if (Boolean.TRUE.equals(request.getAttribute(ATTR_LOG_REQUEST))) {
            String userId = AuthContext.userId();
            int status = response.getStatus();
            String uri = safeUri(request);
            if (ex != null) {
                logger.error("接口异常 {} {} userId={} status={} 耗时={}ms",
                        request.getMethod(), uri, userId, status, diff, ex);
            } else if (status >= 500) {
                logger.error("接口服务端错误 {} {} userId={} status={} 耗时={}ms",
                        request.getMethod(), uri, userId, status, diff);
            } else if (status >= 400) {
                logger.warn("接口请求异常 {} {} userId={} status={} 耗时={}ms",
                        request.getMethod(), uri, userId, status, diff);
            } else {
                logger.info("接口 {} {} userId={} status={} 耗时={}ms",
                        request.getMethod(), uri, userId, status, diff);
            }

            // 慢接口告警：超过阈值的请求单独再打一条 WARN，便于直接 grep 定位性能问题
            if (diff > SLOW_REQUEST_MS) {
                logger.warn("慢请求 {} {} 耗时 {}ms（阈值 {}ms）",
                        request.getMethod(), uri, diff, SLOW_REQUEST_MS);
            }
        }

        // ---------------- 操作日志落库（可整体关闭） ----------------
        if (!Boolean.TRUE.equals(request.getAttribute(ATTR_RECORD_OP_LOG))) {
            return;
        }
        try {
            OpLog opLog = new OpLog();
            opLog.setReIp(IpUtils.getIpAddr(request));
            opLog.setReMethod(request.getMethod());
            opLog.setReUrl(truncate(request.getRequestURI(), URL_MAX_LENGTH));
            opLog.setReUa(truncate(request.getHeader(HttpHeaders.USER_AGENT), UA_MAX_LENGTH));
            opLog.setReTime(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(new Date()));
            opLog.setAccessTime(String.valueOf(diff));
            // 记录操作人、角色、响应状态和链路号，便于后台审计与排查问题。
            String actor = AuthContext.userId() == null
                    ? "anonymous"
                    : "userId=" + AuthContext.userId() + ", role=" + AuthContext.role();
            String traceId = TraceIdFilter.currentTraceId();
            opLog.setReContent(actor + ", status=" + response.getStatus()
                    + (traceId == null ? "" : ", trace=" + traceId));
            opLogService.createOpLog(opLog);
        } catch (Exception e) {
            // 日志表写入失败不能影响业务；只记 warning
            logger.warn("操作日志写入失败：{}", e.getMessage());
        }
    }

    /**
     * 生成可安全写入日志的 URI。
     *
     * <p>把 token、password 这类查询串参数打码：聊天长连接的 token 就挂在
     * {@code ?token=} 上，原样落进日志文件等于把凭据写进了磁盘。</p>
     */
    private String safeUri(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String query = request.getQueryString();
        if (query != null && !query.isEmpty()) {
            query = query.replaceAll("(?i)(token|password|pwd|secret)=[^&]*", "$1=***");
            uri = uri + "?" + query;
        }
        return truncate(uri, URL_MAX_LENGTH);
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    /**
     * 鉴权失败时的统一响应。
     *
     * <p>HTTP 状态码刻意保持 200，业务码放在响应体里：前端 axios 统一拦截器
     * 是按 {@code response.data.code} 判断成功与否的，改成 401/403 反而会让
     * 前端拿不到提示语、只能弹一个笼统的"请求失败"。这一取舍在论文里可作为
     * "接口错误码规范"的讨论点。</p>
     */
    public void writeResponse(HttpServletResponse response, APIResponse apiResponse) throws IOException {
        response.setStatus(200);
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Cache-Control", "no-cache");
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader(TraceIdFilter.TRACE_ID_HEADER, TraceIdFilter.currentTraceId());
        response.getWriter().println(new Gson().toJson(apiResponse));
        response.getWriter().flush();
    }
}
