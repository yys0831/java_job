package com.gk.study.config;

import com.gk.study.websocket.ChatHandshakeInterceptor;
import com.gk.study.websocket.ChatWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket 配置 —— 开启站内实时聊天。
 *
 * <p><b>为什么用原生 WebSocket（{@code @EnableWebSocket} + {@code TextWebSocketHandler}），
 * 而不是 STOMP？</b></p>
 * <ul>
 *   <li>本项目的实时需求很单一：一对一消息投递 + 已读通知，不需要 STOMP 的
 *       "订阅-目的地"模型，也不需要 <b>sockjs / stompjs 这两个前端 npm 依赖</b>。
 *       浏览器原生的 {@code new WebSocket(url)} 就够了，前端零新增依赖，
 *       构建产物也不变大 —— 这与"前端全部依赖本地化"的既有约定一致。</li>
 *   <li>原生方案的协议由我们自己定（见 {@code ChatWebSocketHandler} 里的 JSON 结构），
 *       实现透明，答辩时能讲清每一条帧的含义；STOMP 则要看框架源码才能解释。</li>
 * </ul>
 *
 * <p><b>连接地址：</b>服务端配置了 {@code server.servlet.context-path=/api}，
 * 因此完整地址是 {@code ws://127.0.0.1:9200/api/ws/chat?token=xxx}。
 * 这个前缀容易漏 —— 漏了会一直 404，前端表现为"连不上、自动重连"。</p>
 *
 * <p><b>为什么 token 放在查询串而不是请求头？</b>
 * 浏览器原生的 WebSocket API <b>不允许自定义请求头</b>（这是规范限制，不是实现问题），
 * 所以 REST 接口那套 {@code TOKEN: xxx} 的头在这里用不了，只能退而求其次放查询串。
 * 安全上做了两点补偿：一是握手阶段校验失败立刻拒绝连接，
 * 二是鉴权后的身份存在会话属性里，后续帧不再依赖 token（也谈不上被篡改）。</p>
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final ChatWebSocketHandler chatWebSocketHandler;
    private final ChatHandshakeInterceptor chatHandshakeInterceptor;

    public WebSocketConfig(ChatWebSocketHandler chatWebSocketHandler,
                           ChatHandshakeInterceptor chatHandshakeInterceptor) {
        this.chatWebSocketHandler = chatWebSocketHandler;
        this.chatHandshakeInterceptor = chatHandshakeInterceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(chatWebSocketHandler, "/ws/chat")
                // 握手拦截器：解析 token、把身份写进 WebSocketSession 属性
                .addInterceptors(chatHandshakeInterceptor)
                // 与 HTTP 的 CORS 保持一致，方便 127.0.0.1 / 局域网 IP / 手机浏览器联调；
                // 生产环境应改成具体域名，避免任意站点都能建立连接
                .setAllowedOriginPatterns("*");
    }
}
