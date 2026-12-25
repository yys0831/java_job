package com.gk.study.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.gk.study.common.BizException;
import com.gk.study.entity.Conversation;
import com.gk.study.entity.Message;
import com.gk.study.entity.Resume;
import com.gk.study.entity.ResumeAttachment;
import com.gk.study.entity.Thing;
import com.gk.study.entity.User;
import com.gk.study.mapper.ConversationMapper;
import com.gk.study.mapper.MessageMapper;
import com.gk.study.mapper.ThingMapper;
import com.gk.study.mapper.UserMapper;
import com.gk.study.security.AuthContext;
import com.gk.study.service.ChatService;
import com.gk.study.service.ResumeService;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.List;

/**
 * 聊天服务实现。
 *
 * <p>三条贯穿实现的原则：</p>
 * <ol>
 *   <li><b>身份只认参数，不认请求体</b> —— 发送者、读取者一律由调用方从登录态取；
 *       服务层还额外做一次"我是不是这个会话的参与者"的校验，
 *       保证即使有人拿到别人的 conversationId 也读不到、发不了。</li>
 *   <li><b>计数字段用 SQL 原子自增</b> —— 未读数、消息摘要用一条 UPDATE 完成，
 *       与项目里 pv / 点赞数 / 收藏数的改造思路一致，避免"读改写"造成的并发丢更新。</li>
 *   <li><b>不读 {@code AuthContext}</b> —— 它是 ThreadLocal，WebSocket 消息在另一条线程
 *       上处理时读不到；把身份做成参数后，REST 与 WebSocket 可以共用这一份业务逻辑。</li>
 * </ol>
 */
@Service
public class ChatServiceImpl implements ChatService {

    private static final Logger logger = LoggerFactory.getLogger(ChatServiceImpl.class);

    /** 单条消息最大长度，防止把 TEXT 列和前端渲染撑坏 */
    private static final int CONTENT_MAX_LENGTH = 1000;

    /** 单次拉取的消息条数上限（取最近这些条） */
    private static final int MESSAGE_PAGE_SIZE = 200;

    /** 不关联具体岗位时的哨兵值，与 sql/05_chat.sql 中 thing_id 的默认值保持一致 */
    private static final String NO_THING = "0";

    /** 开场白与投递通知里引用岗位名时用的兜底文案（岗位被删或 thing_id 为 '0' 时） */
    private static final String GENERIC_THING = "该岗位";

    private final ConversationMapper conversationMapper;
    private final MessageMapper messageMapper;
    private final ThingMapper thingMapper;
    private final ResumeService resumeService;
    private final UserMapper userMapper;

    @Value("${File.uploadPath}")
    private String uploadPath;

    public ChatServiceImpl(ConversationMapper conversationMapper, MessageMapper messageMapper,
                           ThingMapper thingMapper, ResumeService resumeService, UserMapper userMapper) {
        this.conversationMapper = conversationMapper;
        this.messageMapper = messageMapper;
        this.thingMapper = thingMapper;
        this.resumeService = resumeService;
        this.userMapper = userMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Conversation openConversation(String myId, int myRole, String peerId, String thingId) {
        if (isBlank(myId)) {
            throw new BizException("请先登录后再发起沟通");
        }
        if (isBlank(peerId)) {
            throw new BizException("缺少沟通对象");
        }
        if (myId.equals(peerId)) {
            throw new BizException("不能和自己发起沟通");
        }

        // 服务端判定角色分工：HR / 管理员一律作为"招聘方"，其余作为"求职者"。
        // 这样前后端各调用同一个接口即可，不必让前端决定谁是谁。
        boolean meIsHr = (myRole == AuthContext.ROLE_HR || myRole == AuthContext.ROLE_ADMIN);
        String userId = meIsHr ? peerId : myId;
        String hrId = meIsHr ? myId : peerId;
        String thing = isBlank(thingId) ? NO_THING : thingId.trim();

        // 先查后插：唯一键 uk_conv_pair 保证了"同一三元组只有一条会话"，
        // 这里的存在性判断是为了给出友好的返回，而不是依赖唯一键报错。
        QueryWrapper<Conversation> qw = new QueryWrapper<>();
        qw.eq("user_id", userId).eq("hr_id", hrId).eq("thing_id", thing);
        Conversation exist = conversationMapper.selectOne(qw);
        if (exist != null) {
            return decorateForMe(exist, myId);
        }

        String now = String.valueOf(System.currentTimeMillis());
        Conversation conv = new Conversation();
        conv.setUserId(userId);
        conv.setHrId(hrId);
        conv.setThingId(thing);
        conv.setLastContent("");
        conv.setLastTime(now);
        conv.setUserUnread("0");
        conv.setHrUnread("0");
        conv.setCreateTime(now);
        conversationMapper.insert(conv);
        logger.info("新建会话 id={} userId={} hrId={} thingId={}", conv.getId(), userId, hrId, thing);

        // 新会话还没有消息，直接回填展示字段即可（不必再查一次联表）
        conv.setPeerId(peerId);
        conv.setMyRole(meIsHr ? "hr" : "user");
        conv.setUnread("0");
        return conv;
    }

    @Override
    public List<Conversation> myConversations(String myId) {
        if (isBlank(myId)) {
            return Collections.emptyList();
        }
        return conversationMapper.selectMyConversations(myId);
    }

    @Override
    public List<Message> messages(String myId, String conversationId) {
        requireParticipant(myId, conversationId);
        return messageMapper.selectByConversation(conversationId, MESSAGE_PAGE_SIZE);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Message send(String fromUserId, String conversationId, String content) {
        if (isBlank(content)) {
            throw new BizException("消息内容不能为空");
        }
        String text = content.trim();
        if (text.length() > CONTENT_MAX_LENGTH) {
            throw new BizException("单条消息最多 " + CONTENT_MAX_LENGTH + " 字，请精简后重发");
        }

        Conversation conv = requireParticipant(fromUserId, conversationId);

        // 由服务端根据"我在会话里是哪一方"推导收件人，前端传什么都不影响结果
        boolean senderIsUser = fromUserId.equals(conv.getUserId());
        String toUserId = senderIsUser ? conv.getHrId() : conv.getUserId();

        String now = String.valueOf(System.currentTimeMillis());
        Message msg = new Message();
        msg.setConversationId(conversationId);
        msg.setFromUserId(fromUserId);
        msg.setToUserId(toUserId);
        msg.setContent(text);
        msg.setMessageType("text");
        msg.setIsRead("0");
        msg.setCreateTime(now);
        messageMapper.insert(msg);

        // 给"接收方那一侧"的未读 +1，同时刷新会话列表要显示的摘要与时间
        int userDelta = senderIsUser ? 0 : 1;   // 发送者是 HR ⇒ 求职者侧未读 +1
        int hrDelta = senderIsUser ? 1 : 0;     // 发送者是求职者 ⇒ 招聘方侧未读 +1
        conversationMapper.touchOnSend(conv.getId(), text, now, userDelta, hrDelta);

        fillSender(msg, fromUserId);
        return msg;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Message shareResumeAttachment(String fromUserId, String conversationId, String resumeId, String attachmentId) {
        if (isBlank(resumeId) || !resumeId.trim().matches("\\d+")
                || isBlank(attachmentId) || !attachmentId.trim().matches("\\d+")) {
            throw new BizException("简历附件参数不合法");
        }
        Conversation conv = requireParticipant(fromUserId, conversationId);
        if (!fromUserId.equals(conv.getUserId())) {
            throw new BizException("只有求职者可以发送自己的简历附件");
        }
        Resume resume = resumeService.getByIdWithSections(resumeId.trim());
        if (resume == null || !fromUserId.equals(resume.getUserId())) {
            throw new BizException("只能发送自己简历中的附件");
        }
        ResumeAttachment attachment = resumeService.getAttachments(resumeId.trim(), resume.getRaw()).stream()
                .filter(item -> item != null && String.valueOf(item.getId()).equals(attachmentId.trim()))
                .findFirst().orElse(null);
        if (attachment == null || isBlank(attachment.getStoredName())) {
            throw new BizException("这份简历附件不存在，请刷新后重试");
        }

        File sourceDir = new File(uploadPath, "resume");
        File source = new File(sourceDir, attachment.getStoredName());
        File shareDir = new File(uploadPath, "resume-share");
        String copiedName = UUID.randomUUID().toString().replace("-", "") + safeExtension(attachment.getStoredName());
        File copied = new File(shareDir, copiedName);
        try {
            String sourceBase = sourceDir.getCanonicalPath() + File.separator;
            if (!source.getCanonicalPath().startsWith(sourceBase) || !source.isFile()) {
                throw new BizException("简历附件文件不存在");
            }
            Files.createDirectories(shareDir.toPath());
            Files.copy(source.toPath(), copied.toPath(), StandardCopyOption.REPLACE_EXISTING);

            String filename = isBlank(attachment.getOriginalName())
                    ? attachment.getStoredName() : attachment.getOriginalName().trim();
            String now = String.valueOf(System.currentTimeMillis());
            Message msg = new Message();
            msg.setConversationId(conversationId);
            msg.setFromUserId(fromUserId);
            msg.setToUserId(conv.getHrId());
            msg.setContent("发送了简历附件：" + filename);
            msg.setMessageType("resume_attachment");
            msg.setResumeId(resumeId.trim());
            msg.setAttachmentId(attachmentId.trim());
            msg.setAttachmentName(filename);
            msg.setAttachmentStoredName(copiedName);
            msg.setIsRead("0");
            msg.setCreateTime(now);
            messageMapper.insert(msg);
            conversationMapper.touchOnSend(conv.getId(), msg.getContent(), now, 0, 1);
            fillSender(msg, fromUserId);
            logger.info("求职者发送简历附件 conversationId={} resumeId={} attachmentId={} messageId={}",
                    conversationId, resumeId, attachmentId, msg.getId());
            return msg;
        } catch (BizException e) {
            deleteQuietly(copied);
            throw e;
        } catch (IOException | RuntimeException e) {
            deleteQuietly(copied);
            logger.warn("发送简历附件失败 conversationId={} resumeId={} attachmentId={}",
                    conversationId, resumeId, attachmentId, e);
            throw new BizException("发送简历附件失败，请稍后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int markRead(String myId, String conversationId) {
        Conversation conv = requireParticipant(myId, conversationId);

        int changed = messageMapper.markRead(conversationId, myId);
        // 未读计数与消息表是同一次事务里的两个动作，保证"列表上的角标"和"消息里的已读态"一致
        if (myId.equals(conv.getUserId())) {
            conversationMapper.clearUserUnread(conversationId);
        } else {
            conversationMapper.clearHrUnread(conversationId);
        }
        return changed;
    }

    @Override
    public int unreadTotal(String myId) {
        if (isBlank(myId)) {
            return 0;
        }
        return conversationMapper.sumUnread(myId);
    }

    @Override
    public Conversation requireParticipant(String myId, String conversationId) {
        if (isBlank(myId)) {
            throw new BizException("请先登录");
        }
        if (isBlank(conversationId)) {
            throw new BizException("缺少会话ID");
        }
        Conversation conv = conversationMapper.selectById(conversationId);
        if (conv == null) {
            throw new BizException("会话不存在或已被删除");
        }
        boolean isUser = myId.equals(conv.getUserId());
        boolean isHr = myId.equals(conv.getHrId());
        if (!isUser && !isHr) {
            // 越权访问只记日志、不暴露"该会话存在"这一信息
            logger.warn("越权访问会话：uid={} conversationId={}", myId, conversationId);
            throw new BizException("无权访问该会话");
        }
        return decorateForMe(conv, myId);
    }

    // ------------------------------------------------------------------
    // 与其它业务模块的联动
    // ------------------------------------------------------------------

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Message greetIfEmpty(String myId, int myRole, String conversationId) {
        Conversation conv = requireParticipant(myId, conversationId);

        // 幂等的唯一条件：这个会话里还没有任何消息。
        // 用 count(*) 而不是在调用方（前端/Controller）记标志位 —— 前者对
        // "刷新页面再来一次""换个标签页进来""双方先后点进来"都成立。
        if (messageMapper.countByConversation(conversationId) > 0) {
            return null;
        }

        boolean meIsUser = myId != null && myId.equals(conv.getUserId());
        String title = thingTitle(conv.getThingId());
        String text = meIsUser
                ? "您好，我对《" + title + "》这个岗位很感兴趣，方便聊聊吗？"
                : "您好，看到您投递的《" + title + "》，方便沟通一下吗？";
        logger.info("会话 {} 尚无消息，自动补开场白 from={}", conversationId, myId);
        return send(myId, conversationId, text);
    }

    /**
     * {@inheritDoc}
     *
     * <p><b>这里用 {@code REQUIRES_NEW} 是刻意的：</b>调用方（投递接口）自身在事务中，
     * 如果本方法沿用同一个事务，一旦聊天同步抛异常，即使调用方 try/catch 住了，
     * 外层事务也已经被 Spring 标记为 rollback-only，提交时会抛
     * {@code UnexpectedRollbackException} —— 结果就是"聊天没同步成功，投递反而也失败了"。
     * 用 REQUIRES_NEW 把它隔离成一个独立事务后，"投递成功、聊天尽力而为"才真正成立。</p>
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public Message notifyApply(String jobSeekerId, String thingId) {
        if (isBlank(jobSeekerId) || isBlank(thingId)) {
            return null;
        }
        Thing thing = selectThing(thingId);
        if (thing == null) {
            logger.warn("投递消息同步：岗位不存在，thingId={}", thingId);
            return null;
        }
        String hrId = thing.getUserId();
        if (isBlank(hrId)) {
            logger.warn("投递消息同步：岗位 {} 没有发布者，跳过", thingId);
            return null;
        }
        if (hrId.equals(jobSeekerId)) {
            // 自己投自己发布的岗位，没有沟通对象
            return null;
        }

        // 投递人固定作为"求职者一侧"，不依登录角色推导 —— 否则管理员/HR 代投时
        // 会把会话双方身份颠倒，后面推消息就会推给错的人。
        Conversation conv = openConversation(jobSeekerId, AuthContext.ROLE_USER, hrId, thingId);

        String title = isBlank(thing.getTitle()) ? GENERIC_THING : thing.getTitle().trim();
        logger.info("投递消息同步：userId={} thingId={} -> conversationId={}", jobSeekerId, thingId, conv.getId());
        return send(jobSeekerId, String.valueOf(conv.getId()), "我已投递《" + title + "》的简历，请查收。");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Message notifyInterviewResult(String hrId, String candidateId, String thingId,
                                         boolean passed, String remark) {
        if (isBlank(hrId) || isBlank(candidateId)) {
            throw new BizException("缺少通知对象");
        }
        if (hrId.equals(candidateId)) {
            throw new BizException("不能给自己发送面试结果通知");
        }
        Conversation conv = openConversation(hrId, AuthContext.ROLE_HR, candidateId, thingId);
        String title = thingTitle(thingId);
        StringBuilder text = new StringBuilder("【面试结果通知】您好，您应聘的《")
                .append(title)
                .append("》");
        if (passed) {
            text.append("面试已通过，恭喜您！后续录用事宜我们会尽快与您联系。");
        } else {
            text.append("面试未通过，感谢您的关注与参与，祝您求职顺利。");
        }
        if (!isBlank(remark)) {
            String note = remark.trim();
            if (note.length() > 200) {
                note = note.substring(0, 200);
            }
            text.append(" 备注：").append(note);
        }
        logger.info("发送面试结果通知 hrId={} candidateId={} thingId={} passed={}",
                hrId, candidateId, thingId, passed);
        return send(hrId, String.valueOf(conv.getId()), text.toString());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Message notifyInterviewInvite(String hrId, String candidateId, String thingId, String postId,
                                         String interviewTime, String mode, String place, String remark) {
        if (isBlank(hrId) || isBlank(candidateId)) {
            throw new BizException("缺少通知对象");
        }
        if (hrId.equals(candidateId)) {
            throw new BizException("不能给自己发送面试邀请");
        }
        Conversation conv = openConversation(hrId, AuthContext.ROLE_HR, candidateId, thingId);
        boolean online = "ONLINE".equalsIgnoreCase(mode);
        String title = thingTitle(thingId);
        StringBuilder text = new StringBuilder("【面试邀请】您好，您应聘的《")
                .append(title)
                .append("》已通过初筛，诚邀您参加面试。")
                .append("\n面试时间：").append(interviewTime)
                .append("\n面试方式：").append(online ? "线上面试" : "线下面试")
                .append("\n").append(online ? "会议链接：" : "面试地点：").append(place);
        if (!isBlank(remark)) {
            String note = remark.trim();
            if (note.length() > 200) {
                note = note.substring(0, 200);
            }
            text.append("\n备注：").append(note);
        }
        text.append("\n请在聊天卡片或「我的投递」中确认是否参加。");
        logger.info("发送面试邀请 hrId={} candidateId={} thingId={} postId={}",
                hrId, candidateId, thingId, postId);
        return appendMessage(conv, hrId, text.toString(), "interview_invite", postId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Message notifyInterviewResponse(String userId, String hrId, String thingId, String postId, boolean accepted) {
        if (isBlank(userId) || isBlank(hrId) || userId.equals(hrId)) {
            return null;
        }
        Conversation conv = openConversation(userId, AuthContext.ROLE_USER, hrId, thingId);
        String title = thingTitle(thingId);
        String text = accepted
                ? "【面试确认】我已接受《" + title + "》的面试邀请，会准时参加。"
                : "【面试确认】很抱歉，我无法参加《" + title + "》的面试邀请。";
        logger.info("求职者回应面试邀请 userId={} hrId={} thingId={} postId={} accepted={}",
                userId, hrId, thingId, postId, accepted);
        return appendMessage(conv, userId, text, "text", null);
    }

    /** 插入一条消息并刷新会话摘要与对方未读数（供系统通知类消息复用） */
    private Message appendMessage(Conversation conv, String fromUserId, String content,
                                  String messageType, String postId) {
        boolean senderIsUser = fromUserId.equals(conv.getUserId());
        String toUserId = senderIsUser ? conv.getHrId() : conv.getUserId();
        String now = String.valueOf(System.currentTimeMillis());
        Message msg = new Message();
        msg.setConversationId(String.valueOf(conv.getId()));
        msg.setFromUserId(fromUserId);
        msg.setToUserId(toUserId);
        msg.setContent(content);
        msg.setMessageType(messageType);
        msg.setPostId(postId);
        msg.setIsRead("0");
        msg.setCreateTime(now);
        messageMapper.insert(msg);

        // 会话摘要列长度有限，超长时截断，完整内容以消息正文为准
        String summary = content.length() > 120 ? content.substring(0, 120) + "…" : content;
        int userDelta = senderIsUser ? 0 : 1;
        int hrDelta = senderIsUser ? 1 : 0;
        conversationMapper.touchOnSend(conv.getId(), summary, now, userDelta, hrDelta);
        fillSender(msg, fromUserId);
        return msg;
    }

    /** 给实时推送/接口返回的消息补齐发送者昵称与头像（与消息列表查询保持一致） */
    private void fillSender(Message msg, String fromUserId) {
        if (msg == null || isBlank(fromUserId)) {
            return;
        }
        try {
            User user = userMapper.selectById(Long.valueOf(fromUserId.trim()));
            if (user != null) {
                msg.setFromName(isBlank(user.getNickname()) ? user.getUsername() : user.getNickname());
                msg.setFromAvatar(user.getAvatar());
            }
        } catch (NumberFormatException e) {
            logger.warn("发送者ID不是数字，跳过昵称头像填充：fromUserId={}", fromUserId);
        }
    }

    /** 取岗位标题，岗位不存在或无关联岗位时返回兜底文案 */
    private String thingTitle(String thingId) {
        Thing thing = selectThing(thingId);
        return (thing == null || isBlank(thing.getTitle())) ? GENERIC_THING : thing.getTitle().trim();
    }

    /** 宽松地把字符串岗位ID转成主键再查；'0'（无岗位哨兵值）或非法值一律当作"没有岗位" */
    private Thing selectThing(String thingId) {
        if (isBlank(thingId) || NO_THING.equals(thingId.trim())) {
            return null;
        }
        try {
            return thingMapper.selectById(Long.valueOf(thingId.trim()));
        } catch (NumberFormatException e) {
            logger.warn("岗位ID不是数字，按无岗位处理：thingId={}", thingId);
            return null;
        }
    }

    /** 按"当前登录者视角"回填对方信息、未读数与身份 */
    private Conversation decorateForMe(Conversation conv, String myId) {
        boolean isUser = myId != null && myId.equals(conv.getUserId());
        conv.setMyRole(isUser ? "user" : "hr");
        conv.setPeerId(isUser ? conv.getHrId() : conv.getUserId());
        conv.setUnread(isUser ? nullToZero(conv.getUserUnread()) : nullToZero(conv.getHrUnread()));
        return conv;
    }

    private String nullToZero(String v) {
        return isBlank(v) ? "0" : v;
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private String safeExtension(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) return "";
        String extension = filename.substring(dot).toLowerCase();
        return extension.matches("\\.[a-z0-9]{1,8}") ? extension : "";
    }

    private void deleteQuietly(File file) {
        if (file != null && file.exists() && !file.delete()) {
            logger.debug("清理未发送简历附件副本失败 path={}", file.getAbsolutePath());
        }
    }
}
