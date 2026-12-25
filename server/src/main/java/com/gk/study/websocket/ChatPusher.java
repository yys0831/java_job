package com.gk.study.websocket;

import com.gk.study.entity.Message;
import com.gk.study.mapper.ConversationMapper;
import com.google.gson.Gson;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 聊天消息推送器。
 *
 * <p><b>存在的意义：让"实时推送"与"走哪条通道发消息"解耦。</b>
 * 发消息有两条通道 —— WebSocket 帧和 REST 接口；如果推送逻辑只写在
 * WebSocket 处理器里，那么用 REST 发出去的消息对方就收不到实时提醒，
 * 两条通道的行为会不一致（这是本项目实测暴露出来的问题）。</p>
 *
 * <p>所以推送被抽到这里，由<b>两个入口共同调用</b>：
 * {@code ChatWebSocketHandler} 与 {@code ChatController}。</p>
 *
 * <p><b>调用时机放在事务之外</b>：服务层的 {@code send()} 是
 * {@code @Transactional} 的（写消息 + 未读自增必须原子），而推送若放在事务里，
 * 对方可能先收到推送、去查数据库却查不到这条消息（此时事务尚未提交）。
 * 因此调用方约定为"<b>等 service 方法返回后再推送</b>"。</p>
 */
@Component
public class ChatPusher {

    private static final Gson GSON = new Gson();

    private final ChatSessionRegistry registry;
    private final ConversationMapper conversationMapper;

    public ChatPusher(ChatSessionRegistry registry, ConversationMapper conversationMapper) {
        this.registry = registry;
        this.conversationMapper = conversationMapper;
    }

    /**
     * 一条消息落库后：推给收发双方（含发送者的其它标签页），并给接收方推最新未读总数。
     *
     * <p>发送者也推是刻意的：多标签页场景下，另一个标签页也要能看到这条消息；
     * 前端按消息 id 去重，所以不会出现重复气泡。</p>
     */
    public void broadcastMessage(Message msg) {
        if (msg == null) {
            return;
        }
        Map<String, Object> payload = new HashMap<>(4);
        payload.put("type", "message");
        payload.put("conversationId", msg.getConversationId());
        // Broadcast only client-facing fields. In particular, never send the private
        // copied filename used by the protected resume download endpoint.
        Map<String, Object> data = new HashMap<>(16);
        data.put("id", msg.getId());
        data.put("conversationId", msg.getConversationId());
        data.put("fromUserId", msg.getFromUserId());
        data.put("toUserId", msg.getToUserId());
        data.put("content", msg.getContent());
        data.put("messageType", msg.getMessageType());
        data.put("postId", msg.getPostId());
        data.put("resumeId", msg.getResumeId());
        data.put("attachmentId", msg.getAttachmentId());
        data.put("attachmentName", msg.getAttachmentName());
        data.put("isRead", msg.getIsRead());
        data.put("createTime", msg.getCreateTime());
        data.put("fromName", msg.getFromName());
        data.put("fromAvatar", msg.getFromAvatar());
        payload.put("data", data);
        String text = GSON.toJson(payload);

        registry.sendToUser(msg.getFromUserId(), text);
        if (msg.getToUserId() != null && !msg.getToUserId().equals(msg.getFromUserId())) {
            registry.sendToUser(msg.getToUserId(), text);
            notifyUnread(msg.getToUserId());
        }
    }

    /** 告诉某个用户"你的未读总数变成 N 了"，用于刷新顶栏红色角标 */
    public void notifyUnread(String userId) {
        if (userId == null) {
            return;
        }
        Map<String, Object> payload = new HashMap<>(2);
        payload.put("type", "unread");
        payload.put("total", conversationMapper.sumUnread(userId));
        registry.sendToUser(userId, GSON.toJson(payload));
    }

    /** 告诉对方"我已经读了这条会话"，对方可据此刷新会话列表的已读/未读状态 */
    public void notifyRead(String readerId, String peerId, String conversationId) {
        if (peerId == null || peerId.equals(readerId)) {
            return;
        }
        Map<String, Object> payload = new HashMap<>(3);
        payload.put("type", "read");
        payload.put("conversationId", conversationId);
        payload.put("readerId", readerId);
        registry.sendToUser(peerId, GSON.toJson(payload));
    }

    /** 直接推一帧（协议应答类，如 pong） */
    public void pushRaw(String userId, Object payload) {
        registry.sendToUser(userId, GSON.toJson(payload));
    }
}
