package com.gk.study.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gk.study.entity.QuickReply;
import com.gk.study.mapper.QuickReplyMapper;
import com.gk.study.service.QuickReplyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class QuickReplyServiceImpl extends ServiceImpl<QuickReplyMapper, QuickReply> implements QuickReplyService {

    @Autowired
    QuickReplyMapper mapper;

    @Override
    public List<QuickReply> listByUser(String userId) {
        return mapper.selectByUser(userId);
    }

    @Override
    public int countByUser(String userId) {
        return mapper.countByUser(userId);
    }

    @Override
    public boolean removeByIdAndUser(String id, String userId) {
        QueryWrapper<QuickReply> wrapper = new QueryWrapper<>();
        wrapper.eq("id", id).eq("user_id", userId);
        return mapper.delete(wrapper) > 0;
    }
}
