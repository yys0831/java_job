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
        QueryWrapper<Post> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("user_id", userId);
        return mapper.selectList(queryWrapper);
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
}
