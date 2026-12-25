package com.gk.study.service;


import com.gk.study.entity.Post;

import java.util.List;

public interface PostService {
    List<Post> getPostList();
    void createPost(Post post);
    void deletePost(String id);

    void updatePost(Post post);

    List<Post> getUserPost(String userId);

    List<Post> getCompanyPost(String companyId);

    /** 是否已投递过该岗位（用于阻止重复投递） */
    boolean hasPosted(String userId, String thingId);

    /** 按主键查询投递记录 */
    Post getPostById(String postId);

    /** 按求职者与岗位查询投递记录 */
    Post getPostByUserAndThing(String userId, String thingId);
}
