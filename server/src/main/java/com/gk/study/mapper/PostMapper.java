package com.gk.study.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gk.study.entity.Post;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PostMapper extends BaseMapper<Post> {

    List<Post> getCompanyPostList(String companyId);

    /** 求职者的投递列表（带岗位名称） */
    List<Post> getUserPostList(String userId);

    /**
     * 统计「这份简历被投递到我名下岗位」的次数，用于在线简历的越权校验。
     *
     * <p>HR 只能看投到自己发布岗位上的简历，不能拿 resumeId 遍历全站简历
     * —— 否则等于把所有人的手机号、邮箱敞开。</p>
     *
     * <p>join 条件里对 {@code t.id} 做了 cast：{@code b_post.thing_id} 是 varchar，
     * 而 {@code b_thing.id} 是 int，不显式转换时 MySQL 会按数字隐式比较，
     * 既用不上索引，遇到非数字内容还会被当成 0。</p>
     */
    @Select("select count(*) from b_post p join b_thing t on p.thing_id = cast(t.id as char) "
            + "where p.resume_id = #{resumeId} and t.user_id = #{hrId}")
    int countResumeDeliveredToHr(@Param("resumeId") String resumeId, @Param("hrId") String hrId);
}
