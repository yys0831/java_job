package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.Conversation;
import com.gk.study.entity.Message;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.service.ChatService;
import com.gk.study.websocket.ChatPusher;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 站内聊天（REST 部分）。
 *
 * <p><b>职责划分：</b>本 Controller 只负责"HTTP 进、HTTP 出"的读写接口 ——
 * 会话列表、历史消息、发消息、标记已读、未读总数。业务逻辑与实时推送分别复用
 * {@link ChatService} 与 {@code ChatPusher}，后者也服务于 {@code ChatWebSocketHandler}。
 * 因此"通过 REST 发消息"和"通过 WebSocket 发消息"在落库、未读自增、越权校验、
 * 实时通知上的行为完全一致，不会出现两条通道规则分叉的问题。</p>
 *
 * <p><b>安全约定（与项目既有的越权清剿一致）：</b></p>
 * <ul>
 *   <li>每个接口都标了 {@code @Access(level = LOGIN)}，未登录直接被拦截器挡掉；</li>
 *   <li><b>身份一律从 {@link AuthContext} 取，绝不接受前端传 userId</b>
 *       —— 伪造请求体也改不了"我是谁"；</li>
 *   <li>凡是"针对某个会话"的操作，服务层都会先校验当前用户是该会话的参与者，
 *       拿到别人的 conversationId 也读不到、发不了。</li>
 * </ul>
 */
@RestController
@RequestMapping("/chat")
public class ChatController {

    private final ChatService chatService;
    private final ChatPusher chatPusher;

    public ChatController(ChatService chatService, ChatPusher chatPusher) {
        this.chatService = chatService;
        this.chatPusher = chatPusher;
    }

    /**
     * 我的会话列表。
     * <p>每条会话都已按"我的视角"换算好对方昵称、头像、未读数与我的身份，
     * 前端拿到即可直接渲染左侧会话列表。</p>
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/conversations", method = RequestMethod.GET)
    public APIResponse conversations() {
        List<Conversation> list = chatService.myConversations(AuthContext.userId());
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    /**
     * 打开（不存在则创建）与某人的会话。
     *
     * <p><b>顺带自动开场白</b>：如果打开的是一个还没有任何消息的会话，
     * 就替发起方补一句问候（求职者是"我对这个岗位很感兴趣"，招聘方是
     * "看到您的投递，方便沟通一下吗"）。判断条件放在服务层的
     * "会话是否为空"上，因此重复打开、刷新页面都不会重复发 ——
     * 这样就不会出现"点进某个岗位沟通，对面却只看到一个空白会话"的体验。</p>
     *
     * @param peerId  对方用户ID。求职者点「立即沟通」时传岗位发布者(HR)的ID；
     *                HR 在投递管理里点「联系求职者」时传投递人的ID
     * @param thingId 关联岗位ID，可不传
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/open", method = RequestMethod.POST)
    public APIResponse open(String peerId, String thingId) {
        String myId = AuthContext.userId();
        Conversation conv = chatService.openConversation(myId, AuthContext.role(), peerId, thingId);

        // 开场白与 open 分两步：推送必须放在 service 的事务之外（见 ChatPusher 的类注释）
        Message greeting = chatService.greetIfEmpty(myId, AuthContext.role(), String.valueOf(conv.getId()));
        if (greeting != null) {
            chatPusher.broadcastMessage(greeting);
        }
        return new APIResponse(ResponeCode.SUCCESS, "会话已就绪", conv);
    }

    /**
     * 拉取某会话的消息 + 会话本身（一次请求同时满足"渲染标题"和"渲染消息列表"，
     * 省掉一次往返）。
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/messages", method = RequestMethod.GET)
    public APIResponse messages(String conversationId) {
        String myId = AuthContext.userId();
        Conversation conv = chatService.requireParticipant(myId, conversationId);
        List<Message> list = chatService.messages(myId, conversationId);

        Map<String, Object> data = new HashMap<>(4);
        data.put("conversation", conv);
        data.put("messages", list);
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", data);
    }

    /**
     * 发消息（HTTP 通道）。
     *
     * <p>前端优先走 WebSocket 长连接；本接口作为<b>长连接不可用时的降级通道</b>
     * （例如浏览器禁用 WebSocket、企业代理不支持 Upgrade 头）。两条通道写的是同一张表，
     * 因此降级后消息不会丢，只是没有实时推送而已。</p>
     *
     * <p>推送放在 service 方法返回<b>之后</b>：service 里是事务，若在事务内推送，
     * 对方可能先收到推送、回头查接口却查不到这条消息（事务尚未提交）。</p>
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/send", method = RequestMethod.POST)
    public APIResponse send(String conversationId, String content) {
        Message msg = chatService.send(AuthContext.userId(), conversationId, content);
        chatPusher.broadcastMessage(msg);
        return new APIResponse(ResponeCode.SUCCESS, "发送成功", msg);
    }

    /** Send one selected resume attachment as a protected chat attachment card. */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/share-resume", method = RequestMethod.POST)
    public APIResponse shareResumeAttachment(String conversationId, String resumeId, String attachmentId) {
        Message msg = chatService.shareResumeAttachment(
                AuthContext.userId(), conversationId, resumeId, attachmentId);
        chatPusher.broadcastMessage(msg);
        return new APIResponse(ResponeCode.SUCCESS, "简历附件已发送", msg);
    }

    /**
     * 把该会话里发给我、且还未读的消息标记为已读，并实时通知对方与自己的其它标签页。
     *
     * <p>这条接口同样是"降级通道"：WebSocket 可用时前端直接发 {@code read} 帧。</p>
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/read", method = RequestMethod.POST)
    public APIResponse read(String conversationId) {
        String myId = AuthContext.userId();
        Conversation conv = chatService.requireParticipant(myId, conversationId);
        int changed = chatService.markRead(myId, conversationId);
        chatPusher.notifyUnread(myId);
        chatPusher.notifyRead(myId, conv.getPeerId(), conversationId);
        return new APIResponse(ResponeCode.SUCCESS, "已读", changed);
    }

    /** 我的未读消息总数，顶栏红色角标用 */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/unread", method = RequestMethod.GET)
    public APIResponse unread() {
        int total = chatService.unreadTotal(AuthContext.userId());
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", total);
    }
}
