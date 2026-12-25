package com.gk.study.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gk.study.entity.Message;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 消息 Mapper。
 */
@Mapper
public interface MessageMapper extends BaseMapper<Message> {

    /**
     * 拉取某个会话的消息，按时间正序（即聊天窗口从上到下的顺序）。
     *
     * <p>{@code order by create_time asc, id asc}：create_time 是毫秒时间戳字符串，
     * 同一毫秒内连发两条时靠 id 兜底，保证顺序稳定。</p>
     *
     * <p>{@code limit} 由 Service 传入（取最近 N 条）。这里刻意不做"分页加载历史"：
     * 毕设演示数据量小，一次性取若干条足够；数据量上来了再改成游标分页即可。</p>
     */
    @Select("select t.id, t.conversation_id, t.from_user_id, t.to_user_id, t.content, "
            + "       t.message_type, t.post_id, t.resume_id, t.attachment_id, t.attachment_name, "
            + "       t.attachment_stored_name, t.is_read, t.create_time, t.from_name, t.from_avatar "
            + "from ("
            + "  select m.id, m.conversation_id, m.from_user_id, m.to_user_id, m.content, "
            + "         m.message_type, m.post_id, m.resume_id, m.attachment_id, m.attachment_name, "
            + "         m.attachment_stored_name, m.is_read, m.create_time, "
            + "         coalesce(nullif(u.nickname, ''), u.username) as from_name, u.avatar as from_avatar "
            + "  from b_message m "
            + "  left join b_user u on u.id = cast(m.from_user_id as signed) "
            + "  where m.conversation_id = #{conversationId} "
            + "  order by cast(ifnull(m.create_time, '0') as signed) desc, m.id desc "
            + "  limit #{limit}"
            + ") t "
            + "order by cast(ifnull(t.create_time, '0') as signed) asc, t.id asc")
    List<Message> selectByConversation(@Param("conversationId") String conversationId,
                                       @Param("limit") int limit);

    /**
     * 把会话里"发给我的"未读消息一次性标记为已读。
     *
     * <p>条件里带 {@code to_user_id = #{uid}} 是关键：只标记收件人是自己的消息，
     * 否则会把对方还没看到的也标成已读，未读数就永远对不上了。</p>
     *
     * @return 实际被标记的条数
     */
    @Update("update b_message set is_read = '1' "
            + "where conversation_id = #{conversationId} "
            + "  and to_user_id = #{uid} "
            + "  and ifnull(is_read, '0') <> '1'")
    int markRead(@Param("conversationId") String conversationId, @Param("uid") String uid);

    /**
     * 统计某会话的消息条数。
     *
     * <p>用于「进入空会话时自动补一句开场白」的幂等判断：<b>以"会话里是否已有消息"
     * 作为唯一条件</b>，而不是在调用方记标志位。这样重复进入、双方先后进入、
     * 甚至并发进入，都只会产生一条开场白。</p>
     *
     * <p>用 {@code count(*)} 而不是取列表，是为了只做一次索引扫描、不把正文拉回来。</p>
     */
    @Select("select count(*) from b_message where conversation_id = #{conversationId}")
    int countByConversation(@Param("conversationId") String conversationId);

    /** Find the exact attachment snapshot shared by its owner with this HR in this conversation. */
    @Select("select m.id, m.conversation_id, m.from_user_id, m.to_user_id, m.content, "
            + "m.message_type, m.resume_id, m.attachment_id, m.attachment_name, "
            + "m.attachment_stored_name, m.is_read, m.create_time "
            + "from b_message m join b_conversation c on c.id = m.conversation_id "
            + "where m.message_type = 'resume_attachment' "
            + "and m.from_user_id = c.user_id "
            + "and m.conversation_id = #{conversationId} and m.resume_id = #{resumeId} "
            + "and m.attachment_id = #{attachmentId} and m.to_user_id = #{recipientId} "
            + "and c.user_id = m.from_user_id and c.hr_id = m.to_user_id "
            + "order by m.id desc limit 1")
    Message findSharedResumeAttachment(@Param("conversationId") String conversationId,
                                       @Param("resumeId") String resumeId,
                                       @Param("attachmentId") String attachmentId,
                                       @Param("recipientId") String recipientId);
}
