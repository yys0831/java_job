package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.Message;
import com.gk.study.entity.Post;
import com.gk.study.entity.Resume;
import com.gk.study.entity.Thing;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.service.ChatService;
import com.gk.study.service.CompanyService;
import com.gk.study.service.PostService;
import com.gk.study.service.ResumeService;
import com.gk.study.service.ThingService;
import com.gk.study.websocket.ChatPusher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/post")
public class PostController {

    private final static Logger logger = LoggerFactory.getLogger(PostController.class);

    @Autowired
    PostService service;

    @Autowired
    ResumeService resumeService;

    @Autowired
    ThingService thingService;

    @Autowired
    ChatService chatService;

    @Autowired
    CompanyService companyService;

    @Autowired
    ChatPusher chatPusher;


    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/list", method = RequestMethod.GET)
    public APIResponse list(){
        if (!AuthContext.isPlatformAdmin()) {
            return new APIResponse(ResponeCode.FAIL, "只有平台管理员可以查看全部投递记录");
        }
        List<Post> list =  service.getPostList();

        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    /**
     * 投递简历。
     *
     * <p><b>改造前：</b>直接 {@code service.createPost(post)}，而 {@code userId} /
     * {@code resumeId} 全来自表单 —— 登录后可以拿 <b>别人的简历</b>去投递
     * （投出去的记录挂在别人名下，或者冒用他人身份投递），是典型的越权漏洞。</p>
     *
     * <p><b>改造后：</b>①投递人固定取登录态；②只能使用本人简历；
     * ③岗位与简历都必填。同一岗位重复投递由业务层拦（见 hasPosted）。</p>
     *
     * <p><b>关于这里刻意不加 {@code @Transactional}：</b>本方法只有一次写操作
     * （插入一条投递记录），单条 INSERT 本身即原子，不需要事务包裹；
     * 而投递之后要"顺带"往聊天里同步一条消息并实时推送，如果外层挂着事务，
     * 推送时读到的未读总数会取自外层事务的旧快照，对方角标就刷不出这 1 条。
     * 让聊天同步走自己的事务、提交后再推送，两条链路才是干净独立的
     * （详见 {@code ChatServiceImpl#notifyApply}）。</p>
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/create", method = RequestMethod.POST)
    public APIResponse create(Post post) {
        String uid = AuthContext.userId();
        if (post == null) {
            return new APIResponse(ResponeCode.FAIL, "投递参数不能为空");
        }
        // 投递是最核心的业务动作，从"收到请求"到"每一步被拒的原因"都留痕，
        // 否则用户反馈"点了投递没反应"时无从判断卡在哪一步。
        logger.info("收到投递请求 userId={} thingId={} resumeId={}",
                uid, post.getThingId(), post.getResumeId());
        if (StringUtils.isEmpty(uid)) {
            logger.warn("投递被拒：未登录");
            return new APIResponse(ResponeCode.FAIL, "请先登录");
        }
        // 角色边界：投递是求职者的动作，HR 与平台管理员账号不参与投递
        if (AuthContext.role() != AuthContext.ROLE_USER) {
            logger.warn("投递被拒：非求职者账号 role={} userId={}", AuthContext.role(), uid);
            return new APIResponse(ResponeCode.FAIL, "仅求职者账号可以投递岗位");
        }
        if (StringUtils.isEmpty(post.getThingId())) {
            logger.warn("投递被拒：未指定岗位 userId={}", uid);
            return new APIResponse(ResponeCode.FAIL, "请选择要投递的岗位");
        }
        if (!post.getThingId().trim().matches("\\d+")) {
            return new APIResponse(ResponeCode.FAIL, "岗位标识不合法");
        }
        String thingId = post.getThingId().trim();
        post.setThingId(thingId);
        com.gk.study.entity.Thing thing = thingService.getThingById(thingId);
        if (thing == null) {
            logger.warn("投递被拒：岗位不存在 userId={} thingId={}", uid, post.getThingId());
            return new APIResponse(ResponeCode.FAIL, "岗位不存在");
        }
        if (!"1".equals(thing.getStatus())) {
            return new APIResponse(ResponeCode.FAIL, "该岗位已下架，暂时不能投递");
        }
        if (uid.equals(thing.getUserId())) {
            logger.warn("投递被拒：不能投递自己发布的岗位 userId={} thingId={}", uid, thingId);
            return new APIResponse(ResponeCode.FAIL, "不能投递自己发布的岗位");
        }
        if (StringUtils.isEmpty(post.getResumeId())) {
            logger.warn("投递被拒：未指定简历 userId={}", uid);
            return new APIResponse(ResponeCode.FAIL, "请先选择要投递的简历");
        }

        // 只能投递本人的简历：核对 resumeId 是否就是当前登录用户的简历
        Resume mine = resumeService.getDetail(uid);
        if (mine == null) {
            logger.warn("投递被拒：该用户还没有简历 userId={}", uid);
            return new APIResponse(ResponeCode.FAIL, "请先完善个人简历");
        }
        if (!post.getResumeId().trim().equals(String.valueOf(mine.getId()))) {
            logger.warn("投递被拒：尝试用他人简历投递 userId={} 提交resumeId={} 本人resumeId={}",
                    uid, post.getResumeId(), mine.getId());
            return new APIResponse(ResponeCode.FAIL, "只能使用本人的简历投递");
        }

        // 岗位所属企业由岗位数据决定，不能信任前端传来的 companyId，
        // 否则投递记录会被写进别的企业的列表。
        post.setResumeId(String.valueOf(mine.getId()));
        post.setCompanyId(thing.getCompanyId());

        // 同一岗位不允许重复投递（原实现没有任何去重，点几次就是几条记录）
        if (service.hasPosted(uid, thingId)) {
            logger.info("投递被拒：重复投递 userId={} thingId={}", uid, thingId);
            return new APIResponse(ResponeCode.FAIL, "您已投递过该岗位，请勿重复投递");
        }

        // 投递人固定取登录态，忽略表单里的 userId
        post.setUserId(uid);
        service.createPost(post);
        logger.info("投递入库成功 postId={} userId={} thingId={} resumeId={}",
                post.getId(), uid, post.getThingId(), post.getResumeId());

        // 投递成功后把这件事同步到「求职者 ↔ 岗位发布者」的会话里：
        // 会话不存在则先建，HR 打开聊天就能直接看到"谁投了哪个岗位"，
        // 不必再去投递管理里翻记录。
        // 这是附带通知而非投递的前置条件 —— 同步失败只记日志，
        // 绝不能因为聊天写库出错就让一次已经成功的投递报错。
        try {
            Message notice = chatService.notifyApply(uid, post.getThingId());
            if (notice != null) {
                chatPusher.broadcastMessage(notice);
            }
        } catch (Exception e) {
            logger.warn("投递消息同步到聊天失败：userId={} thingId={}", uid, post.getThingId(), e);
        }
        return new APIResponse(ResponeCode.SUCCESS, "投递成功");
    }

    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/delete", method = RequestMethod.POST)
    public APIResponse delete(String ids){
        if (StringUtils.isEmpty(ids)) {
            return new APIResponse(ResponeCode.FAIL, "请选择要删除的投递记录");
        }
        // 批量删除
        String[] arr = ids.split(",");
        for (String id : arr) {
            if (!StringUtils.isEmpty(id)) {
                service.deletePost(id.trim());
            }
        }
        return new APIResponse(ResponeCode.SUCCESS, "删除成功");
    }

    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/update", method = RequestMethod.POST)
    @Transactional
    public APIResponse update(Post post) throws IOException {
        service.updatePost(post);
        return new APIResponse(ResponeCode.SUCCESS, "更新成功");
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/listUserPostApi", method = RequestMethod.GET)
    public APIResponse listUserPostApi(String userId){
        String targetUserId = AuthContext.isPlatformAdmin() && !StringUtils.isEmpty(userId)
                ? userId.trim() : AuthContext.userId();
        if (StringUtils.isEmpty(targetUserId)) {
            return new APIResponse(ResponeCode.FAIL, "缺少用户标识");
        }
        List<Post> list =  service.getUserPost(targetUserId);

        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/listCompanyPostApi", method = RequestMethod.GET)
    public APIResponse listCompanyPostApi(String companyId){
        if (StringUtils.isEmpty(companyId)) {
            return new APIResponse(ResponeCode.FAIL, "缺少企业标识");
        }
        if (!AuthContext.isPlatformAdmin()) {
            boolean ownCompany = companyService.getUserCompanyList(AuthContext.userId()).stream()
                    .anyMatch(company -> company.getId() != null
                            && String.valueOf(company.getId()).equals(companyId.trim()));
            if (!ownCompany) {
                logger.warn("越权查看企业投递记录被拒绝 userId={} companyId={}",
                        AuthContext.userId(), companyId);
                return new APIResponse(ResponeCode.FAIL, "无权查看该企业的投递记录");
            }
        }
        List<Post> list =  service.getCompanyPost(companyId);

        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    /**
     * 查询会话关联的投递记录（含面试状态与面试安排）。
     *
     * <p>HR 传 {@code candidateId + thingId}，求职者只需传 {@code thingId}（后端固定取登录态本人）。
     * 没有投递记录时返回 {@code data = null}。</p>
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/interviewInfo", method = RequestMethod.GET)
    public APIResponse interviewInfo(String postId, String candidateId, String thingId) {
        Post post;
        if (!StringUtils.isEmpty(postId)) {
            post = service.getPostById(postId.trim());
            if (post == null) {
                return new APIResponse(ResponeCode.SUCCESS, "查询成功", null);
            }
            boolean self = AuthContext.userId() != null && AuthContext.userId().equals(post.getUserId());
            if (!self && !ownsPost(post)) {
                return new APIResponse(ResponeCode.FAIL, "无权查看该投递记录");
            }
        } else {
            if (StringUtils.isEmpty(thingId)) {
                return new APIResponse(ResponeCode.SUCCESS, "查询成功", null);
            }
            String targetCandidate = AuthContext.role() == AuthContext.ROLE_USER || StringUtils.isEmpty(candidateId)
                    ? AuthContext.userId() : candidateId.trim();
            if (StringUtils.isEmpty(targetCandidate)) {
                return new APIResponse(ResponeCode.FAIL, "缺少用户标识");
            }
            post = service.getPostByUserAndThing(targetCandidate, thingId.trim());
            if (post == null) {
                return new APIResponse(ResponeCode.SUCCESS, "查询成功", null);
            }
            boolean self = targetCandidate.equals(AuthContext.userId());
            if (!self && !ownsPost(post)) {
                return new APIResponse(ResponeCode.FAIL, "无权查看该投递记录");
            }
        }
        if (StringUtils.isEmpty(post.getThingTitle())) {
            Thing thing = thingService.getThingById(post.getThingId());
            if (thing != null) {
                post.setThingTitle(thing.getTitle());
            }
        }
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", post);
    }

    /**
     * HR 发送面试邀请：填写面试时间、方式、地点/链接与备注，投递状态变为「待确认」。
     * 同时往聊天会话里发一条面试邀请卡片消息并实时推送。
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/inviteInterview", method = RequestMethod.POST)
    public APIResponse inviteInterview(String postId, String interviewTime, String interviewMode,
                                       String interviewPlace, String interviewRemark) {
        if (StringUtils.isEmpty(postId)) {
            return new APIResponse(ResponeCode.FAIL, "缺少投递记录");
        }
        Post post = service.getPostById(postId.trim());
        if (post == null) {
            return new APIResponse(ResponeCode.FAIL, "投递记录不存在");
        }
        if (!ownsPost(post)) {
            logger.warn("越权发送面试邀请被拒绝 userId={} postId={}", AuthContext.userId(), postId);
            return new APIResponse(ResponeCode.FAIL, "无权操作该投递记录");
        }
        if (StringUtils.isEmpty(interviewTime)) {
            return new APIResponse(ResponeCode.FAIL, "请选择面试时间");
        }
        if (!"ONLINE".equals(interviewMode) && !"OFFLINE".equals(interviewMode)) {
            return new APIResponse(ResponeCode.FAIL, "面试方式不合法");
        }
        if (StringUtils.isEmpty(interviewPlace)) {
            return new APIResponse(ResponeCode.FAIL,
                    "ONLINE".equals(interviewMode) ? "请填写会议链接" : "请填写面试地点");
        }
        String status = post.getStatus();
        if ("INTERVIEWING".equals(status) || "HIRED".equals(status) || "REJECTED".equals(status)) {
            return new APIResponse(ResponeCode.FAIL, "当前投递状态不允许发送面试邀请");
        }
        Post update = new Post();
        update.setId(post.getId());
        update.setStatus("INVITED");
        update.setInterviewTime(interviewTime.trim());
        update.setInterviewMode(interviewMode);
        update.setInterviewPlace(interviewPlace.trim());
        update.setInterviewRemark(interviewRemark == null ? "" : interviewRemark.trim());
        service.updatePost(update);
        logger.info("面试邀请已保存 postId={} hrId={} time={} mode={}", post.getId(), AuthContext.userId(),
                interviewTime, interviewMode);

        Message notice = null;
        try {
            notice = chatService.notifyInterviewInvite(AuthContext.userId(), post.getUserId(),
                    post.getThingId(), String.valueOf(post.getId()), interviewTime.trim(),
                    interviewMode, interviewPlace.trim(), interviewRemark);
            if (notice != null) {
                chatPusher.broadcastMessage(notice);
            }
        } catch (Exception e) {
            logger.warn("面试邀请消息发送失败 postId={}", post.getId(), e);
        }
        return new APIResponse(ResponeCode.SUCCESS, "面试邀请已发送", notice);
    }

    /**
     * 求职者回应面试邀请：接受后状态变为「面试中」，HR 才能发送面试结果；
     * 拒绝后状态变为「已拒绝面试」，HR 可重新邀请。
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/respondInterview", method = RequestMethod.POST)
    public APIResponse respondInterview(String postId, String accept) {
        if (AuthContext.role() != AuthContext.ROLE_USER) {
            return new APIResponse(ResponeCode.FAIL, "仅求职者可以回应面试邀请");
        }
        if (StringUtils.isEmpty(postId)) {
            return new APIResponse(ResponeCode.FAIL, "缺少投递记录");
        }
        Post post = service.getPostById(postId.trim());
        if (post == null) {
            return new APIResponse(ResponeCode.FAIL, "投递记录不存在");
        }
        if (!AuthContext.userId().equals(post.getUserId())) {
            logger.warn("越权回应面试邀请被拒绝 userId={} postId={}", AuthContext.userId(), postId);
            return new APIResponse(ResponeCode.FAIL, "无权操作该投递记录");
        }
        if (!"INVITED".equals(post.getStatus())) {
            return new APIResponse(ResponeCode.FAIL, "当前没有待确认的面试邀请");
        }
        boolean accepted = "1".equals(accept) || "true".equalsIgnoreCase(accept);
        Post update = new Post();
        update.setId(post.getId());
        update.setStatus(accepted ? "INTERVIEWING" : "INVITE_REJECTED");
        service.updatePost(update);
        logger.info("求职者回应面试邀请 postId={} userId={} accepted={}", post.getId(), AuthContext.userId(), accepted);

        try {
            Thing thing = thingService.getThingById(post.getThingId());
            String hrId = thing == null ? null : thing.getUserId();
            if (!StringUtils.isEmpty(hrId)) {
                Message notice = chatService.notifyInterviewResponse(AuthContext.userId(), hrId,
                        post.getThingId(), String.valueOf(post.getId()), accepted);
                if (notice != null) {
                    chatPusher.broadcastMessage(notice);
                }
            }
        } catch (Exception e) {
            logger.warn("面试回应消息发送失败 postId={}", post.getId(), e);
        }
        return new APIResponse(ResponeCode.SUCCESS, accepted ? "已接受面试邀请" : "已拒绝面试邀请");
    }

    /**
     * 面试结果通知：HR 在投递管理或聊天界面点击「面试通过 / 面试不通过」，
     * 由系统给求职者发送一条站内通知消息，并把投递状态更新为录用 / 未通过。
     *
     * <p>只有求职者已接受面试邀请（状态为 INTERVIEWING）时才允许发送。</p>
     *
     * @param postId      投递记录ID（投递管理场景）
     * @param result      PASS 面试通过 / FAIL 面试不通过
     * @param remark      可选补充说明
     * @param candidateId 求职者用户ID（聊天场景）
     * @param thingId     岗位ID（聊天场景）
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/notifyInterviewResult", method = RequestMethod.POST)
    public APIResponse notifyInterviewResult(String postId, String result, String remark,
                                             String candidateId, String thingId) {
        if (!"PASS".equals(result) && !"FAIL".equals(result)) {
            return new APIResponse(ResponeCode.FAIL, "面试结果参数不合法");
        }
        String candidate;
        String targetThing;
        Post targetPost;
        if (!StringUtils.isEmpty(postId)) {
            Post post = service.getPostById(postId.trim());
            if (post == null) {
                return new APIResponse(ResponeCode.FAIL, "投递记录不存在");
            }
            if (!ownsPost(post)) {
                logger.warn("越权发送面试结果通知被拒绝 userId={} postId={}",
                        AuthContext.userId(), postId);
                return new APIResponse(ResponeCode.FAIL, "无权操作该投递记录");
            }
            candidate = post.getUserId();
            targetThing = post.getThingId();
            targetPost = post;
        } else {
            if (StringUtils.isEmpty(candidateId) || StringUtils.isEmpty(thingId)) {
                return new APIResponse(ResponeCode.FAIL, "缺少通知对象");
            }
            candidate = candidateId.trim();
            targetThing = thingId.trim();
            if (!AuthContext.isPlatformAdmin()) {
                if (AuthContext.role() != AuthContext.ROLE_HR) {
                    return new APIResponse(ResponeCode.FAIL, "仅招聘方可以通知面试结果");
                }
                Thing thing = thingService.getThingById(targetThing);
                if (thing == null || !AuthContext.userId().equals(thing.getUserId())) {
                    logger.warn("越权在聊天中发送面试结果通知 userId={} candidateId={} thingId={}",
                            AuthContext.userId(), candidate, targetThing);
                    return new APIResponse(ResponeCode.FAIL, "无权在该会话发送面试结果");
                }
            }
            targetPost = service.getPostByUserAndThing(candidate, targetThing);
        }
        if (StringUtils.isEmpty(candidate)) {
            return new APIResponse(ResponeCode.FAIL, "缺少求职者信息");
        }
        if (targetPost == null || !"INTERVIEWING".equals(targetPost.getStatus())) {
            return new APIResponse(ResponeCode.FAIL, "求职者尚未接受面试邀请，暂不能发送面试结果");
        }
        boolean passed = "PASS".equals(result);
        try {
            Message notice = chatService.notifyInterviewResult(AuthContext.userId(), candidate,
                    targetThing, passed, remark);
            if (notice != null) {
                chatPusher.broadcastMessage(notice);
            }
            Post update = new Post();
            update.setId(targetPost.getId());
            update.setStatus(passed ? "HIRED" : "REJECTED");
            service.updatePost(update);
            logger.info("面试结果通知发送成功 candidateId={} thingId={} passed={}",
                    candidate, targetThing, passed);
            return new APIResponse(ResponeCode.SUCCESS,
                    passed ? "已通知求职者面试通过" : "已通知求职者面试未通过", notice);
        } catch (Exception e) {
            logger.warn("面试结果通知发送失败 candidateId={} thingId={}", candidate, targetThing, e);
            return new APIResponse(ResponeCode.FAIL, "通知发送失败，请稍后重试");
        }
    }

    /** 当前登录者是否有权操作该投递记录：平台管理员放行，HR 需为该投递所属企业的成员 */
    private boolean ownsPost(Post post) {
        if (AuthContext.isPlatformAdmin()) {
            return true;
        }
        if (AuthContext.role() != AuthContext.ROLE_HR) {
            return false;
        }
        String companyId = post.getCompanyId() == null ? "" : post.getCompanyId().trim();
        return companyService.getUserCompanyList(AuthContext.userId()).stream()
                .anyMatch(company -> company.getId() != null
                        && String.valueOf(company.getId()).equals(companyId));
    }
}
