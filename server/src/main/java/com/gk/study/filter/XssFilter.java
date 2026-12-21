package com.gk.study.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * XSS 输入清洗过滤器。
 *
 * <p>把请求参数里的高危片段摘掉，作为<b>纵深防御</b>的一层：</p>
 * <ol>
 *   <li>整段 {@code <script>…</script>}；</li>
 *   <li>{@code <iframe>/<object>/<embed>/<meta>/<link>/<base>/<form>} 等可承载脚本的标签；</li>
 *   <li>事件属性（{@code onerror=}、{@code onclick=}、{@code onload=} …）；</li>
 *   <li>{@code javascript:} / {@code vbscript:} / {@code data:text/html} 协议；</li>
 *   <li>HTML 注释（常用于绕过标签匹配）。</li>
 * </ol>
 *
 * <p><b>为什么用"删除"而不是"转义全部尖括号"？</b>本项目里岗位描述、企业简介等
 * 是自由文本，正常内容可能包含 {@code C++ > Java}、{@code a<b} 这类字符，
 * 无差别转义会破坏真实数据；删除高危片段对正常文本几乎无损。</p>
 *
 * <p><b>已知局限（论文里应当如实写明）：</b></p>
 * <ul>
 *   <li>只处理 {@code getParameter*} 能取到的参数，也就是查询串与
 *       {@code application/x-www-form-urlencoded} 表单；</li>
 *   <li><b>跳过 multipart/form-data</b> —— 直接包装 multipart 请求会提前触发容器解析、
 *       把请求体消耗掉，导致文件上传（岗位封面、简历、头像）全部失败，所以这里选择跳过；
 *       该通道的数据由前端表单校验 + 数据库持久化 + 输出编码共同防护；</li>
 *   <li>不做 HTML 实体解码，所以 {@code javascript&#58;} 这类编码变形能穿透本过滤器 ——
 *       这也正说明<b>输入过滤只是辅助手段，根治要靠输出编码</b>。
 *       本系统前端为 Vue3，模板插值默认做 HTML 转义，且全项目 0 处使用 {@code v-html}，
 *       因此反射型 XSS 的实际风险很低，本过滤器用于覆盖历史页面与接口直连场景。</li>
 * </ul>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class XssFilter extends OncePerRequestFilter {

    private static final Logger logger = LoggerFactory.getLogger(XssFilter.class);

    private static final Pattern[] DANGEROUS_PATTERNS = new Pattern[]{
            // 整段 script 标签（含内容）
            Pattern.compile("<script[^>]*>[\\s\\S]*?</script\\s*>", Pattern.CASE_INSENSITIVE),
            // 单个开标签
            Pattern.compile("<\\s*/?\\s*(script|iframe|object|embed|applet|meta|link|base|form|style|svg|math)[^>]*>",
                    Pattern.CASE_INSENSITIVE),
            // 事件属性：onclick= / onerror= / onmouseover= ...
            Pattern.compile("(\\s|['\"])on[a-zA-Z]{3,}\\s*=", Pattern.CASE_INSENSITIVE),
            // 危险协议
            Pattern.compile("(javascript|vbscript|livescript)\\s*:", Pattern.CASE_INSENSITIVE),
            Pattern.compile("data\\s*:\\s*text/html", Pattern.CASE_INSENSITIVE),
            // HTML 注释
            Pattern.compile("<!--[\\s\\S]*?-->"),
    };

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (needWrap(request)) {
            filterChain.doFilter(new XssRequestWrapper(request), response);
        } else {
            filterChain.doFilter(request, response);
        }
    }

    private boolean needWrap(HttpServletRequest request) {
        String contentType = request.getContentType();
        if (contentType != null && contentType.toLowerCase().contains("multipart/form-data")) {
            // 见类注释"已知局限"：包装 multipart 会破坏文件上传
            return false;
        }
        String uri = request.getRequestURI();
        return !(uri.contains("/staticfiles/") || uri.contains("/doc.html") || uri.contains("/webjars/"));
    }

    /**
     * 清洗单个值。
     *
     * @return 清洗后的值；入参为 null 时返回 null
     */
    public static String clean(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        String result = value;
        for (Pattern pattern : DANGEROUS_PATTERNS) {
            result = pattern.matcher(result).replaceAll("");
        }
        if (!result.equals(value)) {
            logger.warn("检测到可疑入参并已清洗，原始长度={}，清洗后长度={}", value.length(), result.length());
        }
        return result;
    }

    /** 只读的请求包装器：改写取值入口，其余行为全部委托给原始请求 */
    private static class XssRequestWrapper extends HttpServletRequestWrapper {

        XssRequestWrapper(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String getParameter(String name) {
            return clean(super.getParameter(name));
        }

        @Override
        public String[] getParameterValues(String name) {
            String[] values = super.getParameterValues(name);
            if (values == null) {
                return null;
            }
            String[] cleaned = new String[values.length];
            for (int i = 0; i < values.length; i++) {
                cleaned[i] = clean(values[i]);
            }
            return cleaned;
        }

        @Override
        public Map<String, String[]> getParameterMap() {
            Map<String, String[]> source = super.getParameterMap();
            Map<String, String[]> target = new LinkedHashMap<>(Math.max(16, source.size() * 2));
            for (Map.Entry<String, String[]> entry : source.entrySet()) {
                // 参数名本身也可能被利用，一并清洗
                target.put(clean(entry.getKey()), getParameterValues(entry.getKey()));
            }
            return new HashMap<>(target);
        }
    }
}
