package com.gk.study.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gk.study.entity.Conversation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 会话 Mapper。
 *
 * <p><b>为什么这里用注解写 SQL，而不是像 PostMapper 那样放 XML？</b>
 * 会话列表这一条 SQL 是"以登录者为视角"的自连接（同一个字段既可能是求职者
 * 也可能是招聘方，要用 CASE WHEN 换算），条件全部集中在这一段里，
 * 写成注解比拆到 XML 更容易和调用方对着看。</p>
 *
 * <p><b>关于 {@code cast(xxx as signed)}：</b>项目里 b_user.id 是 INT、
 * b_conversation.user_id/hr_id 是 VARCHAR（跟随项目"实体字段几乎全是 String"的
 * 历史设计）。联表时显式 cast 有两点好处：一是避免隐式转换产生的告警，
 * 二是让"这里确实存在类型不一致"这件事在代码里可见 —— 属于可以写进论文
 * "遗留系统改造"一节的取舍说明。</p>
 */
@Mapper
public interface ConversationMapper extends BaseMapper<Conversation> {

    /**
     * 查询"我"参与的全部会话，并顺带带出对方昵称、头像、关联岗位名称。
     *
     * <p>未读数与身份都用 CASE WHEN 换算成"以当前登录者为视角"的值，
     * 这样前端拿到的 Conversation 可以直接渲染，不需要再做判断。</p>
     *
     * <p><b>注意 CASE 的方向</b>：我若是求职者（{@code c.user_id = uid}），
     * 我的未读数是 {@code user_unread}；否则我是招聘方，看 {@code hr_unread}。
     * 这两个分支写反的话，列表上的角标会显示"对方的未读数" ——
     * 而顶栏角标走的是另一条 SQL（{@code sumUnread}），
     * 结果就是同一屏里两个未读数互相矛盾。本项目实测踩过这个坑。</p>
     */
    @Select("select c.id, c.user_id, c.hr_id, c.thing_id, c.last_content, c.last_time, "
            + "       c.user_unread, c.hr_unread, c.create_time, "
            + "       case when c.user_id = #{uid} then c.hr_id else c.user_id end as peer_id, "
            + "       case when c.user_id = #{uid} then ifnull(c.user_unread, 0) else ifnull(c.hr_unread, 0) end as unread, "
            + "       case when c.user_id = #{uid} then 'user' else 'hr' end as my_role, "
            + "       coalesce(nullif(u.nickname, ''), u.username) as peer_name, u.avatar as peer_avatar, t.title as thing_title "
            + "from b_conversation c "
            + "left join b_user u on u.id = cast(case when c.user_id = #{uid} then c.hr_id else c.user_id end as signed) "
            + "left join b_thing t on t.id = cast(c.thing_id as signed) "
            + "where c.user_id = #{uid} or c.hr_id = #{uid} "
            + "order by cast(ifnull(c.last_time, '0') as signed) desc, c.id desc")
    List<Conversation> selectMyConversations(@Param("uid") String uid);

    /**
     * 发消息时的会话更新：刷新摘要 + 给"接收方那一侧"的未读数 +1。
     *
     * <p>做成一条 UPDATE 而不是"读出来改完写回"，是为了避免并发丢更新
     * （两个请求同时读到未读=3，各自写回 4，少算一次）。</p>
     *
     * @param userDelta 求职者侧未读增量（给求职者发消息时传 1，否则 0）
     * @param hrDelta   招聘方侧未读增量（给 HR 发消息时传 1，否则 0）
     */
    @Update("update b_conversation "
            + "set last_content = #{content}, last_time = #{time}, "
            + "    user_unread = ifnull(user_unread, 0) + #{userDelta}, "
            + "    hr_unread   = ifnull(hr_unread, 0) + #{hrDelta} "
            + "where id = #{id}")
    int touchOnSend(@Param("id") Long id,
                    @Param("content") String content,
                    @Param("time") String time,
                    @Param("userDelta") int userDelta,
                    @Param("hrDelta") int hrDelta);

    /** 求职者一侧未读清零 */
    @Update("update b_conversation set user_unread = 0 where id = #{id}")
    int clearUserUnread(@Param("id") String id);

    /** 招聘方一侧未读清零 */
    @Update("update b_conversation set hr_unread = 0 where id = #{id}")
    int clearHrUnread(@Param("id") String id);

    /** 我的未读消息总数（顶栏红色角标用），一次聚合查询拿结果 */
    @Select("select ifnull(sum(case when c.user_id = #{uid} then ifnull(c.user_unread, 0) "
            + "                          else ifnull(c.hr_unread, 0) end), 0) "
            + "from b_conversation c "
            + "where c.user_id = #{uid} or c.hr_id = #{uid}")
    int sumUnread(@Param("uid") String uid);
}
