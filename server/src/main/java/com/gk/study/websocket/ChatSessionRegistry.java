package com.gk.study.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * 在线连接注册表：{@code userId -> 该用户的全部 WebSocket 连接}。
 *
 * <p><b>为什么把它单独抽出来？</b>推送能力有两个入口 ——
 * WebSocket 帧（{@link ChatWebSocketHandler}）和 REST 降级通道
 * （{@code ChatController}）。如果注册表藏在 Handler 里，
 * Controller 就没法推送，会出现"用 REST 发出去的消息对方收不到实时提醒"
 * 这种通道不一致的问题（本项目实测遇到过）。抽成独立 Bean 后，
 * 两条通道共用同一个注册表和同一套写出逻辑。</p>
 *
 * <p>一个用户可能存在多条连接（多标签页），所以值类型是 Set 而不是单个 Session。</p>
 */
@Component
public class ChatSessionRegistry {

    private static final Logger logger = LoggerFactory.getLogger(ChatSessionRegistry.class);

    private final Map<String, Set<WebSocketSession>> sessions = new ConcurrentHashMap<>();

    public void register(String userId, WebSocketSession session) {
        sessions.computeIfAbsent(userId, k -> new CopyOnWriteArraySet<>()).add(session);
    }

    /** 注销连接；该用户最后一条连接断开时把整个条目移除，避免 Map 随用户数无限增长 */
    public void unregister(String userId, WebSocketSession session) {
        if (userId == null) {
            return;
        }
        Set<WebSocketSession> set = sessions.get(userId);
        if (set == null) {
            return;
        }
        set.remove(session);
        if (set.isEmpty()) {
            sessions.remove(userId, set);
        }
    }

    /** 推给某个用户的全部连接；对方不在线时静默返回（消息已落库，不算丢失） */
    public void sendToUser(String userId, String payload) {
        Set<WebSocketSession> set = sessions.get(userId);
        if (set == null || set.isEmpty()) {
            return;
        }
        for (WebSocketSession s : set) {
            send(s, payload);
        }
    }

    /**
     * 线程安全地写出一帧。
     *
     * <p><b>必须加锁</b>：Tomcat 的 WebSocket 实现不允许对同一 session 并发写，
     * 否则抛 {@code IllegalStateException: The remote endpoint was in state
     * [TEXT_PARTIAL_WRITING]}，并把连接打成异常状态 —— 本项目实测碰到过。</p>
     */
    public void send(WebSocketSession session, String payload) {
        if (session == null || !session.isOpen()) {
            return;
        }
        synchronized (session) {
            try {
                session.sendMessage(new TextMessage(payload));
            } catch (IOException e) {
                logger.warn("WebSocket 写出失败 session={}：{}", session.getId(), e.getMessage());
                closeQuietly(session, CloseStatus.SERVER_ERROR);
            }
        }
    }

    public void closeQuietly(WebSocketSession session, CloseStatus status) {
        try {
            if (session != null && session.isOpen()) {
                session.close(status);
            }
        } catch (IOException e) {
            logger.debug("关闭 WebSocket 连接失败：{}", e.getMessage());
        }
    }

    /** 当前在线用户ID集合（后台"系统信息"页展示、测试断言用） */
    public Collection<String> onlineUsers() {
        return Collections.unmodifiableCollection(sessions.keySet());
    }

    public int onlineCount() {
        return sessions.size();
    }
}
