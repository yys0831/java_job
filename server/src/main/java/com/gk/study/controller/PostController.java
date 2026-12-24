package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.Message;
import com.gk.study.entity.Post;
import com.gk.study.entity.Resume;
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


}
