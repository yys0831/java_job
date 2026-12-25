package com.gk.study.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gk.study.entity.Post;
import com.gk.study.mapper.PostMapper;
import com.gk.study.service.PostService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PostServiceImpl extends ServiceImpl<PostMapper, Post> implements PostService {
    @Autowired
    PostMapper mapper;

    @Override
    public List<Post> getPostList() {
        return mapper.selectList(new QueryWrapper<>());
    }

    @Override
    public void createPost(Post post) {
        post.setCreateTime(String.valueOf(System.currentTimeMillis()));
        mapper.insert(post);
    }

    @Override
    public void deletePost(String id) {
        mapper.deleteById(id);
    }

    @Override
    public void updatePost(Post post) {
        mapper.updateById(post);
    }

    @Override
    public List<Post> getUserPost(String userId) {
        return mapper.getUserPostList(userId);
    }

    @Override
    public List<Post> getCompanyPost(String companyId) {
//        QueryWrapper<Post> queryWrapper = new QueryWrapper<>();
//        queryWrapper.eq("company_id", companyId);
//        return mapper.selectList(queryWrapper);
        return mapper.getCompanyPostList(companyId);
    }

    @Override
    public boolean hasPosted(String userId, String thingId) {
        QueryWrapper<Post> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("user_id", userId).eq("thing_id", thingId);
        // selectCount 走 count(*) 不取全表，比 selectList().isEmpty() 省资源
        return mapper.selectCount(queryWrapper) > 0;
    }

    @Override
    public Post getPostById(String postId) {
        if (postId == null || !postId.trim().matches("\\d+")) {
            return null;
        }
        return mapper.selectById(postId.trim());
    }

    @Override
    public Post getPostByUserAndThing(String userId, String thingId) {
        if (userId == null || userId.trim().isEmpty() || thingId == null || thingId.trim().isEmpty()) {
            return null;
        }
        QueryWrapper<Post> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("user_id", userId.trim())
                .eq("thing_id", thingId.trim())
                .orderByDesc("id")
                .last("limit 1");
        return mapper.selectOne(queryWrapper);
    }
}
