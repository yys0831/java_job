package com.gk.study.websocket;

import com.gk.study.common.BizException;
import com.gk.study.entity.Conversation;
import com.gk.study.entity.Message;
import com.gk.study.service.ChatService;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.HashMap;
import java.util.Map;

/**
 * 聊天 WebSocket 处理器（原生 WebSocket 方案）。
 *
 * <p><b>协议（自定义 JSON 文本帧）</b></p>
 * <pre>
 *   客户端 -> 服务端
 *     {"type":"ping"}                                        心跳，服务端回 pong
 *     {"type":"send","conversationId":"1","content":"你好"}   发消息
 *     {"type":"read","conversationId":"1"}                    标记该会话已读
 *
 *   服务端 -> 客户端
 *     {"type":"ready","userId":"2","unread":3}                     连接就绪 + 当前未读总数
 *     {"type":"pong"}                                             心跳应答
 *     {"type":"message","conversationId":"1","data":{...}}         新消息（收发双方都会收到）
 *     {"type":"unread","total":2}                                  我的未读总数变化
 *     {"type":"read","conversationId":"1","readerId":"4"}          对方已读了该会话
 *     {"type":"error","msg":"消息内容不能为空"}                     业务失败提示
 * </pre>
 *
 * <p><b>本类只做三件事</b>：连接的注册/注销、协议帧的分发、错误回执。
 * 业务逻辑在 {@link ChatService}，推送在 {@link ChatPusher} ——
 * 这样 REST 接口和 WebSocket 走的是同一份业务与同一套推送，行为不会分叉。</p>
 *
 * <p><b>身份来自会话属性、不来自消息体</b>：发送者是谁由
 * {@link ChatHandshakeInterceptor} 在握手时确定并写进 session 属性，
 * 客户端在帧里伪造 userId 没有任何作用。这是长连接场景最容易漏掉的越权口子。</p>
 */
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private static final Logger logger = LoggerFactory.getLogger(ChatWebSocketHandler.class);

    private static final Gson GSON = new Gson();

    private final ChatService chatService;
    private final ChatSessionRegistry registry;
    private final ChatPusher pusher;

    public ChatWebSocketHandler(ChatService chatService,
                                ChatSessionRegistry registry,
                                ChatPusher pusher) {
        this.chatService = chatService;
        this.registry = registry;
        this.pusher = pusher;
    }

    // ------------------------------------------------------------------
    // 连接生命周期
    // ------------------------------------------------------------------

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String userId = userIdOf(session);
        if (userId == null) {
            // 正常情况握手拦截器已挡掉匿名连接，这里是兜底
            registry.closeQuietly(session, CloseStatus.NOT_ACCEPTABLE);
            return;
        }
        registry.register(userId, session);

        Map<String, Object> ready = new HashMap<>(4);
        ready.put("type", "ready");
        ready.put("userId", userId);
        ready.put("unread", chatService.unreadTotal(userId));
        registry.send(session, GSON.toJson(ready));

        logger.info("WebSocket 已连接 userId={} session={} 当前在线用户数={}",
                userId, session.getId(), registry.onlineCount());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        registry.unregister(userIdOf(session), session);
        logger.debug("WebSocket 已断开 userId={} session={} status={}",
                userIdOf(session), session.getId(), status);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        logger.warn("WebSocket 传输异常 session={}：{}", session.getId(), exception.getMessage());
        registry.closeQuietly(session, CloseStatus.SERVER_ERROR);
    }

    // ------------------------------------------------------------------
    // 消息处理
    // ------------------------------------------------------------------

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        String userId = userIdOf(session);
        if (userId == null) {
            registry.closeQuietly(session, CloseStatus.NOT_ACCEPTABLE);
            return;
        }

        String type = null;
        try {
            JsonObject json;
            try {
                json = GSON.fromJson(message.getPayload(), JsonObject.class);
            } catch (RuntimeException e) {
                // 客户端发来的不是合法 JSON 对象（Gson 解析非对象时可能抛
                // JsonParseException 或 IllegalStateException，统一兜住）：
                // 按格式错误回执，连接保持
                sendError(session, "无法识别的消息格式");
                return;
            }
            if (json == null || !json.has("type")) {
                sendError(session, "无法识别的消息格式");
                return;
            }
            type = json.get("type").getAsString();

            if ("ping".equals(type)) {
                registry.send(session, "{\"type\":\"pong\"}");
                return;
            }
            if ("send".equals(type)) {
                handleSend(session, userId, json);
                return;
            }
            if ("read".equals(type)) {
                handleRead(session, userId, json);
                return;
            }
            sendError(session, "不支持的消息类型：" + type);
        } catch (BizException e) {
            // 业务异常（内容为空、越权、会话不存在）回给发起端；连接保持
            sendError(session, e.getMessage());
        } catch (Exception e) {
            logger.warn("处理 WebSocket 消息失败 type={} userId={}：{}", type, userId, e.getMessage());
            sendError(session, "消息处理失败，请重试");
        }
    }

    /**
     * 发消息：落库（service 内部完成未读自增）→ 推送。
     * 注意 — 推送刻意放在 service 方法<b>返回之后</b>，见 {@link ChatPusher} 的说明。
     */
    private void handleSend(WebSocketSession session, String userId, JsonObject json) {
        String conversationId = str(json, "conversationId");
        String content = str(json, "content");
        // 用会话属性里的 userId，而不是 json 里的任何字段
        Message msg = chatService.send(userId, conversationId, content);
        pusher.broadcastMessage(msg);
        logger.debug("聊天消息已投递 conversationId={} from={} to={}",
                conversationId, userId, msg.getToUserId());
    }

    /** 标记已读：清未读 → 刷新自己的角标 → 通知对方"已读" */
    private void handleRead(WebSocketSession session, String userId, JsonObject json) {
        String conversationId = str(json, "conversationId");
        Conversation conv = chatService.requireParticipant(userId, conversationId);
        chatService.markRead(userId, conversationId);
        pusher.notifyUnread(userId);
        pusher.notifyRead(userId, conv.getPeerId(), conversationId);
    }

    // ------------------------------------------------------------------
    // 工具
    // ------------------------------------------------------------------

    private void sendError(WebSocketSession session, String message) {
        Map<String, Object> err = new HashMap<>(2);
        err.put("type", "error");
        err.put("msg", message == null ? "操作失败" : message);
        registry.send(session, GSON.toJson(err));
    }

    private String userIdOf(WebSocketSession session) {
        Object v = session.getAttributes().get(ChatHandshakeInterceptor.ATTR_USER_ID);
        return v == null ? null : String.valueOf(v);
    }

    private String str(JsonObject json, String key) {
        return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsString() : null;
    }
}
