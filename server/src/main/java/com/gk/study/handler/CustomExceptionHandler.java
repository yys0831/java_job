package com.gk.study.handler;

import com.gk.study.common.APIResponse;
import com.gk.study.common.BizException;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.ErrorLog;
import com.gk.study.filter.TraceIdFilter;
import com.gk.study.security.AuthContext;
import com.gk.study.service.ErrorLogService;
import com.gk.study.utils.IpUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import javax.servlet.http.HttpServletRequest;

/**
 * 全局异常处理。
 *
 * <p><b>改造前的问题：</b>原来的实现只有一个 {@code @ExceptionHandler(Exception.class)}，
 * 并且把 {@code ex.getMessage()} 原样返回给前端。这等于把 SQL 语法错误、表名、字段名、
 * 文件绝对路径这些内部信息直接暴露给调用方，是典型的<b>信息泄露</b>漏洞，
 * 攻击者可以据此摸清数据库结构。</p>
 *
 * <p><b>改造后的分层策略：</b></p>
 * <table border="1">
 *   <tr><th>异常类型</th><th>返回给前端</th><th>是否写 error_log 表</th></tr>
 *   <tr><td>{@link BizException} 业务异常</td>
 *       <td>原样返回业务提示（"原密码错误"）</td><td>否，属于正常业务分支</td></tr>
 *   <tr><td>参数类异常（缺参、类型不符、上传超限）</td>
 *       <td>指出哪个参数有问题</td><td>否，客户端问题</td></tr>
 *   <tr><td>请求方式不支持</td><td>提示请求方法不对</td><td>否</td></tr>
 *   <tr><td>其它未预期异常</td>
 *       <td><b>只有一句"服务器内部错误"+ traceId</b></td><td>是，完整堆栈落库</td></tr>
 * </table>
 *
 * <p>用户拿到 traceId 后告诉开发者，开发者用 traceId 在日志表里精确定位这一次异常，
 * 既保住了排查能力，又不泄露实现细节。</p>
 */
@RestControllerAdvice
public class CustomExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(CustomExceptionHandler.class);

    /** 落库堆栈最多保留的栈帧数，避免 text 列被撑爆 */
    private static final int MAX_STACK_FRAMES = 25;

    @Autowired
    private ErrorLogService errorLogService;

    // ================================================================ 业务异常

    /**
     * 可预期的业务失败。直接把提示语给用户，不记录错误日志（否则日志表会被
     * "密码错误"这类正常操作刷满）。
     */
    @ExceptionHandler(BizException.class)
    public APIResponse handleBizException(BizException ex) {
        // 业务失败不写 error_log 表（否则会被"密码错误"刷满），但日志里必须留痕：
        // 前端只看到一句提示语，排查时得靠这里把"谁、调了哪个接口、为什么失败"串起来。
        logger.info("业务失败 uri={} userId={} msg={}", currentUri(), AuthContext.userId(), ex.getMessage());
        APIResponse response = new APIResponse(ResponeCode.FAIL, ex.getMessage());
        response.setCode(ex.getCode());
        response.setTrace(TraceIdFilter.currentTraceId());
        return response;
    }

    // ================================================================ 参数类异常

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public APIResponse handleMissingParam(MissingServletRequestParameterException ex) {
        return clientError("缺少必要参数：" + ex.getParameterName());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public APIResponse handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return clientError("参数格式不正确：" + ex.getName());
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public APIResponse handleMissingPart(MissingServletRequestPartException ex) {
        return clientError("缺少上传文件：" + ex.getRequestPartName());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public APIResponse handleUploadTooLarge(MaxUploadSizeExceededException ex) {
        logger.warn("上传文件超过大小限制：{}", ex.getMessage());
        return clientError("上传文件过大，请压缩后重试（单文件上限见 application.yml 的 multipart 配置）");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public APIResponse handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return clientError("请求方式不支持：" + ex.getMethod());
    }

    // ================================================================ 兜底

    /**
     * 兜底处理。对外只说"服务器内部错误"，对内把完整堆栈写进 error_log。
     */
    @ExceptionHandler(Exception.class)
    public APIResponse handleException(Exception ex, HttpServletRequest request) {
        String traceId = TraceIdFilter.currentTraceId();
        logger.error("系统异常 traceId={} uri={} : {}", traceId, request.getRequestURI(), ex.getMessage(), ex);

        saveErrorLog(ex, request, traceId);

        APIResponse response = new APIResponse(ResponeCode.INTERNAL_SERVER_ERROR,
                "服务器内部错误，请稍后重试");
        response.setTrace(traceId);
        return response;
    }

    private APIResponse clientError(String message) {
        // 缺参、类型不符这类"客户端问题"虽然不落库，但同样要有日志 ——
        // 前端拿到的是"缺少必要参数：xx"，后端需要能对应上是哪次请求。
        logger.warn("参数/请求格式错误 uri={} userId={} msg={}", currentUri(), AuthContext.userId(), message);
        APIResponse response = new APIResponse(ResponeCode.FAIL, message);
        response.setTrace(TraceIdFilter.currentTraceId());
        return response;
    }

    /**
     * 取当前请求的 URI。
     *
     * <p>异常处理方法签名各式各样（有的有 {@code HttpServletRequest} 参数、有的没有），
     * 用 {@link RequestContextHolder} 统一拿，避免为了记一行日志去改所有方法签名。</p>
     */
    private String currentUri() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attributes == null ? "-" : attributes.getRequest().getRequestURI();
    }

    /**
     * 异常落库。
     *
     * <p>两个关键点：①整体 try-catch —— 如果连日志都写不进去（比如数据库挂了），
     * 绝不能再抛一个新异常把原始错误盖掉；②堆栈做长度截断 ——
     * 原来直接 {@code Arrays.toString(ex.getStackTrace())} 会产生几 KB 的字符串。</p>
     */
    private void saveErrorLog(Exception ex, HttpServletRequest request, String traceId) {
        try {
            ErrorLog errorLog = new ErrorLog();
            errorLog.setIp(IpUtils.getIpAddr(request));
            errorLog.setUrl(request.getRequestURI());
            errorLog.setMethod(request.getMethod());
            errorLog.setContent(buildCompactStackTrace(ex, traceId));
            errorLog.setLogTime(String.valueOf(System.currentTimeMillis()));
            errorLogService.createErrorLog(errorLog);
        } catch (Exception e) {
            logger.warn("异常日志落库失败（不影响本次响应）：{}", e.getMessage());
        }
    }

    /** 生成"异常类 + 消息 + 有限栈帧 + 根因"的紧凑字符串 */
    private String buildCompactStackTrace(Exception ex, String traceId) {
        StringBuilder sb = new StringBuilder(1024);
        sb.append("traceId=").append(traceId).append('\n');
        appendThrowable(sb, ex, true);

        Throwable cause = ex.getCause();
        while (cause != null) {
            sb.append("caused by: ");
            appendThrowable(sb, cause, false);
            cause = cause.getCause();
        }
        return sb.toString();
    }

    private void appendThrowable(StringBuilder sb, Throwable t, boolean withFrames) {
        sb.append(t.getClass().getName()).append(": ").append(t.getMessage()).append('\n');
        if (!withFrames) {
            return;
        }
        StackTraceElement[] frames = t.getStackTrace();
        int limit = Math.min(frames.length, MAX_STACK_FRAMES);
        for (int i = 0; i < limit; i++) {
            sb.append("\tat ").append(frames[i]).append('\n');
        }
        if (frames.length > limit) {
            sb.append("\t... 省略 ").append(frames.length - limit).append(" 个栈帧\n");
        }
    }
}
