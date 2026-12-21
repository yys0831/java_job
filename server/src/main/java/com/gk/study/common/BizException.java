package com.gk.study.common;

/**
 * 业务异常。
 *
 * <p>用于表达"能预料到的、需要直接告诉用户的"失败场景，例如：
 * 用户名已存在、原密码错误、账号被锁定、无权操作该资源等。</p>
 *
 * <p>与普通 {@link RuntimeException} 的区别在于：全局异常处理器会
 * <b>原样把它携带的提示语返回给前端</b>，而其他未预期异常一律被兜底成
 * "服务器内部错误"，只把 traceId 返回给用户、把堆栈写进日志 ——
 * 避免把 SQL 语句、类名、文件路径这类内部信息泄露出去。</p>
 *
 * <p>用法：{@code throw new BizException("用户名已存在");}</p>
 */
public class BizException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int code;

    public BizException(String message) {
        this(ResponeCode.FAIL.getCode(), message);
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BizException(ResponeCode responeCode, String message) {
        this(responeCode.getCode(), message);
    }

    /**
     * 业务异常不需要堆栈：它表达的是预期内的分支，
     * 填充堆栈反而会让"构造异常"变慢（在循环里尤其明显）。
     */
    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }

    public int getCode() {
        return code;
    }
}
