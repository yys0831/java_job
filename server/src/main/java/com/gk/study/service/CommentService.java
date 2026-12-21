package com.gk.study.service;


import com.gk.study.entity.Comment;

import java.util.List;

public interface CommentService {
    List<Comment> getCommentList();
    void createComment(Comment comment);
    void deleteComment(String id);
    void updateComment(Comment comment);
    Comment getCommentDetail(String id);

    List<Comment> getThingCommentList(String thingId, String order);

    List<Comment> getUserCommentList(String userId);

    /**
     * 点赞数原子 +1。
     *
     * @return 受影响行数；0 表示评论不存在
     */
    int increaseLikeCount(Long id);
}
