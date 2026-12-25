package com.gk.study.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gk.study.entity.QuickReply;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface QuickReplyMapper extends BaseMapper<QuickReply> {

    @Select("select id, user_id, content, sort_order, create_time from b_quick_reply "
            + "where user_id = #{userId} order by sort_order asc, id asc")
    List<QuickReply> selectByUser(String userId);

    @Select("select count(1) from b_quick_reply where user_id = #{userId}")
    int countByUser(String userId);
}
