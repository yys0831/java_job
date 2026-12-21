package com.gk.study.controller;

import com.gk.study.common.APIResponse;
import com.gk.study.common.ResponeCode;
import com.gk.study.entity.Comment;
import com.gk.study.permission.Access;
import com.gk.study.permission.AccessLevel;
import com.gk.study.security.AuthContext;
import com.gk.study.service.CommentService;
import com.gk.study.service.ThingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/comment")
public class CommentController {

    private final static Logger logger = LoggerFactory.getLogger(CommentController.class);

    @Autowired
    CommentService service;

    @Autowired
    ThingService thingService;

    @RequestMapping(value = "/list", method = RequestMethod.GET)
    public APIResponse list(){
        List<Comment> list =  service.getCommentList();
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }


    // 所有评论
    @RequestMapping(value = "/listThingComments", method = RequestMethod.GET)
    public APIResponse listThingComments(String thingId, String order){
        List<Comment> list =  service.getThingCommentList(thingId, order);
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    // 用户的所有评论
    @RequestMapping(value = "/listUserComments", method = RequestMethod.GET)
    public APIResponse listUserComments(String userId){
        List<Comment> list =  service.getUserCommentList(userId);
        return new APIResponse(ResponeCode.SUCCESS, "查询成功", list);
    }

    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/create", method = RequestMethod.POST)
    @Transactional
    public APIResponse create(Comment comment) throws IOException {
        // userId 以登录态为准（原实现直接信任表单里的 userId，可冒名发评论）
        comment.setUserId(AuthContext.userId());
        if (StringUtils.isEmpty(comment.getThingId())) {
            logger.warn("发表评论被拒：缺少岗位标识 userId={}", comment.getUserId());
            return new APIResponse(ResponeCode.FAIL, "缺少岗位标识");
        }
        com.gk.study.entity.Thing thing = thingService.getThingById(comment.getThingId().trim());
        if (thing == null || !"1".equals(thing.getStatus())) {
            return new APIResponse(ResponeCode.FAIL, "岗位不存在或已下架，不能评论");
        }
        comment.setThingId(comment.getThingId().trim());
        if (StringUtils.isEmpty(comment.getContent())) {
            logger.warn("发表评论被拒：内容为空 userId={} thingId={}", comment.getUserId(), comment.getThingId());
            return new APIResponse(ResponeCode.FAIL, "评论内容不能为空");
        }
        // 原实现没写评论时间，列表页的时间列一直是空的
        comment.setCommentTime(String.valueOf(System.currentTimeMillis()));
        comment.setLikeCount("0");
        service.createComment(comment);
        logger.info("发表评论成功 userId={} thingId={} 内容长度={}",
                comment.getUserId(), comment.getThingId(), comment.getContent().length());
        return new APIResponse(ResponeCode.SUCCESS, "创建成功");
    }

    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/delete", method = RequestMethod.POST)
    public APIResponse delete(String ids){
        if (StringUtils.isEmpty(ids)) {
            return new APIResponse(ResponeCode.FAIL, "请选择要删除的评论");
        }
        // 批量删除
        String[] arr = ids.split(",");
        for (String id : arr) {
            service.deleteComment(id.trim());
        }
        return new APIResponse(ResponeCode.SUCCESS, "删除成功");
    }

    @Access(level = AccessLevel.SUPER)
    @RequestMapping(value = "/update", method = RequestMethod.POST)
    @Transactional
    public APIResponse update(Comment comment) throws IOException {
        service.updateComment(comment);
        return new APIResponse(ResponeCode.SUCCESS, "更新成功");
    }

    /**
     * 点赞。
     * <p>原实现有三个问题：{@code getCommentDetail} 查不到时 NPE、like_count 为 NULL 时
     * NumberFormatException、读写非原子导致并发丢赞。现在收口成一条原子 UPDATE。</p>
     * <p>已知限制：没有"一人一赞"的去重表，同一用户可以重复点赞。
     * 若要严格去重，应新增 {@code b_comment_like(comment_id, user_id)} 唯一索引表。</p>
     */
    @Access(level = AccessLevel.LOGIN)
    @RequestMapping(value = "/like", method = RequestMethod.POST)
    @Transactional
    public APIResponse like(String id) throws IOException {
        Long commentId = parseId(id);
        if (commentId == null) {
            return new APIResponse(ResponeCode.FAIL, "缺少评论标识");
        }
        int affected = service.increaseLikeCount(commentId);
        if (affected == 0) {
            logger.warn("点赞失败：评论不存在 commentId={} userId={}", commentId, AuthContext.userId());
            return new APIResponse(ResponeCode.FAIL, "评论不存在或已被删除");
        }
        logger.debug("评论点赞 commentId={} userId={}", commentId, AuthContext.userId());
        return new APIResponse(ResponeCode.SUCCESS, "点赞成功");
    }

    /** 前端传来的 id 是字符串，可能是空值或非法值；解析失败返回 null 而不是抛异常 */
    private Long parseId(String id) {
        if (StringUtils.isEmpty(id)) {
            return null;
        }
        try {
            return Long.parseLong(id.trim());
        } catch (NumberFormatException e) {
            logger.warn("非法的评论 id：{}", id);
            return null;
        }
    }

}
