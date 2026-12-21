package com.gk.study.websocket;

import com.gk.study.entity.User;
import com.gk.study.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

/**
 * WebSocket 握手鉴权拦截器。
 *
 * <p><b>这类为什么必须存在？</b>项目原有的鉴权链路是
 * {@code JwtAuthFilter}（Servlet 过滤器，识别身份）+ {@code AccessInterceptor}
 * （Spring MVC 拦截器，读 {@code @Access} 注解鉴权）。WebSocket 的握手虽然是
 * 一个 HTTP 请求、会经过 Filter，但：</p>
 * <ol>
 *   <li><b>握手之后的每一帧消息都不再经过 Filter 和 Interceptor</b>
 *       —— 它们是长连接上的独立帧，没有 HTTP 请求行、没有 URI、没有注解可读。
 *       所以"连上来之后"的身份必须在握手这一刻就确定并保存下来；</li>
 *   <li>{@code AuthContext} 是 {@link ThreadLocal}，只在处理该次 HTTP 请求的线程上有效，
 *       WebSocket 的消息在另一条线程上被派发，读不到那个值。</li>
 * </ol>
 *
 * <p><b>处理方式：</b>把解析出的用户身份放进 {@code attributes}，
 * 它们会随之绑定到 {@link org.springframework.web.socket.WebSocketSession} 上，
 * 供后续每条消息读取（见 {@link ChatWebSocketHandler}）。</p>
 *
 * <p><b>鉴权失败（返回 false）时</b>握手直接以 4xx 结束，连接建立不起来 ——
 * 这就是"匿名用户连不上聊天"的实现位置。</p>
 */
@Component
public class ChatHandshakeInterceptor implements HandshakeInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(ChatHandshakeInterceptor.class);

    /** 存入 WebSocketSession 属性的键：当前用户ID */
    public static final String ATTR_USER_ID = "chatUserId";

    /** 存入 WebSocketSession 属性的键：当前用户昵称 */
    public static final String ATTR_USER_NAME = "chatUserName";

    private final UserService userService;

    public ChatHandshakeInterceptor(UserService userService) {
        this.userService = userService;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String token = extractToken(request);
        if (token == null) {
            logger.warn("WebSocket 握手被拒：未携带 token，uri={}", request.getURI());
            return false;
        }
        try {
            // 复用 HTTP 侧那套"JWT 优先、旧库内 token 兜底"的解析逻辑，
            // 保证 REST 与 WebSocket 对"谁在登录"的判断完全一致
            User user = userService.resolveByToken(token);
            if (user == null || user.getId() == null) {
                logger.warn("WebSocket 握手被拒：token 无效或已过期");
                return false;
            }
            attributes.put(ATTR_USER_ID, user.getId());
            // 昵称可能为空（历史账号未填昵称）。WebSocketSession 内部用
            // ConcurrentHashMap 存 attributes，放 null 值会在握手时直接抛 NPE ——
            // 表现为"这个账号永远连不上聊天、一直降级走 HTTP"。这里统一做空值兜底。
            String nickname = user.getNickname();
            if (nickname == null || nickname.trim().isEmpty()) {
                nickname = isUsable(user.getUsername()) ? user.getUsername().trim() : "用户";
            }
            attributes.put(ATTR_USER_NAME, nickname);
            logger.debug("WebSocket 握手通过：userId={}", user.getId());
            return true;
        } catch (Exception e) {
            // 解析异常按"认不出身份"处理：拒绝连接，但不要把堆栈细节暴露给客户端
            logger.warn("WebSocket 握手鉴权异常：{}", e.getMessage());
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // 握手后无需额外动作
    }

    /**
     * 依次尝试查询串、请求头两种位置取 token。
     *
     * <p>查询串是浏览器的唯一可行位置（原生 WebSocket 不允许自定义头）；
     * 请求头这一路留给非浏览器客户端（如后端压测脚本、服务端之间的调用）。</p>
     */
    private String extractToken(ServerHttpRequest request) {
        String fromQuery = UriComponentsBuilder.fromUri(request.getURI())
                .build().getQueryParams().getFirst("token");
        if (isUsable(fromQuery)) {
            return fromQuery.trim();
        }
        String fromHeader = request.getHeaders().getFirst("TOKEN");
        if (isUsable(fromHeader)) {
            return fromHeader.trim();
        }
        return null;
    }

    private boolean isUsable(String value) {
        if (value == null) {
            return false;
        }
        String v = value.trim();
        return !v.isEmpty() && !"null".equalsIgnoreCase(v) && !"undefined".equalsIgnoreCase(v);
    }
}
