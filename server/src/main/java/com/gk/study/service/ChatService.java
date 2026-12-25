package com.gk.study.service;

import com.gk.study.entity.Conversation;
import com.gk.study.entity.Message;

import java.util.List;

/**
 * 站内聊天服务。
 *
 * <p><b>贯穿本服务的一条安全约定：所有方法的第一个参数都是"当前登录者的用户ID"，
 * 由调用方（Controller / WebSocket Handler）从登录态里取，绝不接受前端传值。</b>
 * 这与项目既有的"越权清剿"约定一致（评论、收藏、心愿、投递的 userId 一律取登录态），
 * 目的是让攻击者即使伪造请求体也无法操作别人的会话。</p>
 *
 * <p>服务层<b>不读取 {@code AuthContext}</b>（那是 ThreadLocal，只在 HTTP 请求线程里有效；
 * WebSocket 消息是在另一条线程上处理的，读不到），因此身份一律由参数显式传入，
 * 这样同一套业务逻辑能同时服务于 REST 接口和 WebSocket 长连接。</p>
 */
public interface ChatService {

    /**
     * 打开（不存在则创建）我与 {@code peerId} 之间关于某岗位的会话。
     *
     * <p>由服务端根据 {@code myRole} 决定谁是求职者、谁是招聘方，
     * 因此求职者和 HR 可以调用同一个接口，不必各写一套。</p>
     *
     * @param myId    当前登录者用户ID
     * @param myRole  当前登录者角色码（见 {@code AuthContext}：1 求职者 / 2 HR / 3 管理员）
     * @param peerId  对方用户ID
     * @param thingId 关联岗位ID，可为空（空表示不关联具体岗位）
     * @return 已带好"以我为视角"的对方昵称、未读数等展示字段的会话
     */
    Conversation openConversation(String myId, int myRole, String peerId, String thingId);

    /** 我参与的全部会话（按最后消息时间倒序） */
    List<Conversation> myConversations(String myId);

    /** 拉取某会话的消息（正序）。非参与者调用会抛业务异常 */
    List<Message> messages(String myId, String conversationId);

    /**
     * 发送消息。
     *
     * @param fromUserId     发送者用户ID（必须取登录态）
     * @param conversationId 会话ID
     * @param content        消息正文
     * @return 落库后的消息（含 id、时间戳、发送者昵称），供 WebSocket 直接广播
     */
    Message send(String fromUserId, String conversationId, String content);

    /** Send a private snapshot of one attachment from the current job seeker's resume. */
    Message shareResumeAttachment(String fromUserId, String conversationId, String resumeId, String attachmentId);

    /**
     * 把会话里"发给我"的消息标记为已读，并把我在该会话的未读数清零。
     *
     * @return 实际被标记为已读的条数
     */
    int markRead(String myId, String conversationId);

    /** 我的未读消息总数（顶栏角标） */
    int unreadTotal(String myId);

    /**
     * 取会话，并校验 {@code myId} 确实是参与者之一。
     *
     * @throws com.gk.study.common.BizException 会话不存在或我不是参与者
     */
    Conversation requireParticipant(String myId, String conversationId);

    /**
     * 「进入会话时自动开场白」：若该会话<b>还一条消息都没有</b>，就替发起方补一句问候。
     *
     * <p><b>为什么把幂等条件定在"会话是否为空"上？</b>
     * 前端点「立即沟通」会先调 {@code open} 建会话、再跳到聊天页；如果由前端在
     * 聊天页里发这句问候，就需要自己记"这个会话我打过招呼了"的标志位，
     * 刷新页面、换个标签页进来都会重发。把判断交给服务端的
     * {@code count(*)} 后，这个动作天然是幂等的 —— 谁先进来、进几次，
     * 都只会看到一句开场白。HR 在投递管理里点「联系求职者」走的是同一段逻辑。</p>
     *
     * @param myId           发起方（必须取登录态）
     * @param myRole         发起方角色码，用于决定问候语口吻
     * @param conversationId 会话ID
     * @return 落库后的问候消息；会话已有消息时返回 {@code null}（表示"不需要补"）
     */
    Message greetIfEmpty(String myId, int myRole, String conversationId);

    /**
     * 「投递简历后同步到聊天」：向岗位发布者发一条"我已投递"的消息，会话不存在则先创建。
     *
     * <p>投递与聊天在数据上是两条独立的链路（{@code b_post} 与
     * {@code b_conversation / b_message}），原本投完简历只能等 HR 去"投递管理"里翻，
     * 聊天列表里什么都看不到。本方法把这两条链路接起来：HR 打开会话就能直接看到
     * "谁投了哪个岗位"，进而回复。</p>
     *
     * <p><b>属于"附带通知"，不是投递的前置条件</b>：调用方必须 try/catch，
     * 让聊天同步的任何异常都不影响投递本身。</p>
     *
     * @param jobSeekerId 投递人（取登录态）
     * @param thingId     被投递的岗位ID
     * @return 落库后的消息；岗位不存在 / 没发布者 / 投自己的岗位时返回 {@code null}
     */
    Message notifyApply(String jobSeekerId, String thingId);

    /**
     * 面试结果通知：招聘方点击「面试通过 / 面试不通过」后，向求职者发送一条站内通知消息。
     *
     * <p>会话不存在时自动创建（复用 {@link #openConversation} 的"同一岗位同一对用户只有一条会话"
     * 规则），消息由招聘方发出，求职者侧未读 +1 并实时推送。</p>
     *
     * @param hrId        招聘方用户ID（取登录态）
     * @param candidateId 求职者用户ID（取投递记录里的投递人）
     * @param thingId     岗位ID
     * @param passed      true 面试通过 / false 面试未通过
     * @param remark      可选的补充说明
     * @return 落库后的通知消息
     */
    Message notifyInterviewResult(String hrId, String candidateId, String thingId, boolean passed, String remark);

    /**
     * 面试邀请通知：招聘方发送面试邀请后，向求职者发送一条带时间/方式/地点的卡片消息。
     *
     * @param hrId          招聘方用户ID（取登录态）
     * @param candidateId   求职者用户ID（取投递记录里的投递人）
     * @param thingId       岗位ID
     * @param postId        投递记录ID
     * @param interviewTime 面试时间
     * @param mode          面试方式：ONLINE / OFFLINE
     * @param place         面试地点或线上会议链接
     * @param remark        补充说明，可空
     * @return 落库后的邀请消息
     */
    Message notifyInterviewInvite(String hrId, String candidateId, String thingId, String postId,
                                  String interviewTime, String mode, String place, String remark);

    /**
     * 求职者回应面试邀请（接受 / 拒绝）后，通知招聘方。
     *
     * @param userId   求职者用户ID（取登录态）
     * @param hrId     招聘方用户ID
     * @param thingId  岗位ID
     * @param postId   投递记录ID
     * @param accepted true 接受 / false 拒绝
     * @return 落库后的消息；参数缺失时返回 {@code null}
     */
    Message notifyInterviewResponse(String userId, String hrId, String thingId, String postId, boolean accepted);
}
