package com.gk.study.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gk.study.entity.Comment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface CommentMapper extends BaseMapper<Comment> {

    List<Comment> getList();

    List<Comment> selectThingCommentList(String thingId, String order);

    List<Comment> selectUserCommentList(String userId);

    /**
     * 点赞数原子 +1。
     *
     * <p>原实现是"读出来 → parseInt+1 → 整行写回"：并发点赞会互相覆盖丢计数，
     * 且 like_count 为 NULL 时 {@code Integer.parseInt(null)} 直接让接口 500。
     * 改成一条 UPDATE 后两个问题都消失。</p>
     *
     * @return 受影响行数，0 表示该评论不存在
     */
    @Update("update b_comment set like_count = ifnull(cast(like_count as signed), 0) + 1 where id = #{id}")
    int increaseLikeCount(@Param("id") Long id);
}
